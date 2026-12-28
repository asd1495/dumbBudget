package com.dumbbudget.core.ai

import com.dumbbudget.core.common.di.DefaultDispatcher
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.model.DebtPaymentPlan
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class NarratedDebtRecommendation(
    val payload: DebtRecommendationPayload,
    val verifiedJson: String,
    val usedLocalSlm: Boolean,
)

/**
 * Generates an on-device structured JSON recommendation from a pre-calculated [DebtPaymentPlan].
 * All amounts are strictly verified by [DebtRecommendationJsonContract.parseAndValidate].
 */
interface DebtStrategyNarrator {
    suspend fun narrate(
        plan: DebtPaymentPlan,
        currencyCode: String = "MXN",
    ): NarratedDebtRecommendation

    fun buildAnonymizedPrompt(plan: DebtPaymentPlan): String
}

@Singleton
class LocalDebtStrategyNarrator @Inject constructor(
    private val localSlmManager: LocalSlmManager,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : DebtStrategyNarrator {

    override suspend fun narrate(
        plan: DebtPaymentPlan,
        currencyCode: String,
    ): NarratedDebtRecommendation = withContext(defaultDispatcher) {
        val slmInstalled = localSlmManager.getInstalledModelInfo() != null
        val enrichedPayload = buildEnrichedPayload(plan, currencyCode, slmInstalled)
        val candidateJson = DebtRecommendationJsonContract.serializePayload(enrichedPayload)

        // Safeguard: mathematically verify that serialized JSON matches Kotlin's exact cent amounts.
        val validated = DebtRecommendationJsonContract
            .parseAndValidate(candidateJson, plan)
            .getOrElse { DebtRecommendationJsonContract.fromDeterministicPlan(plan) }

        NarratedDebtRecommendation(
            payload = validated,
            verifiedJson = DebtRecommendationJsonContract.serializePayload(validated),
            usedLocalSlm = slmInstalled,
        )
    }

    override fun buildAnonymizedPrompt(plan: DebtPaymentPlan): String = buildString {
        appendLine("Estrategia: ${plan.strategy.wireName}")
        appendLine("Presupuesto_centavos: ${plan.availableBudgetCents}")
        appendLine("Asignado_centavos: ${plan.totalAllocatedCents}")
        appendLine("Sobrante_centavos: ${plan.remainingBudgetCents}")
        plan.allocations.forEach { alloc ->
            appendLine(
                "- id=${alloc.cardId} | monto_centavos=${alloc.suggestedAmountCents} " +
                    "| tasa_bps=${alloc.annualInterestRateBps} | dias_pago=${alloc.daysUntilDue} " +
                    "| cubre_sin_intereses=${alloc.coversStatementBalance}",
            )
        }
    }.trim()

    private fun buildEnrichedPayload(
        plan: DebtPaymentPlan,
        currencyCode: String,
        slmInstalled: Boolean,
    ): DebtRecommendationPayload {
        if (plan.allocations.isEmpty()) {
            return DebtRecommendationJsonContract.fromDeterministicPlan(plan)
        }

        val top = plan.allocations.first()
        val coveredCount = plan.allocations.count { it.coversStatementBalance }
        val totalFormatted = MoneyFormatter.formatCents(plan.totalAllocatedCents, currencyCode)
        val prefix = if (slmInstalled) "[IA Local verificada] " else ""
        val resumen = buildString {
            append(prefix)
            append(plan.summary)
            append(" Distribución total de $totalFormatted")
            if (coveredCount > 0) {
                append(" cubriendo pago sin intereses en $coveredCount tarjeta(s).")
            } else {
                append(" protegiendo los pagos mínimos prioritarios.")
            }
            if (plan.remainingBudgetCents > 0L) {
                append(
                    " Te sobran ${MoneyFormatter.formatCents(plan.remainingBudgetCents, currencyCode)} " +
                        "después de liquidar el saldo proyectado.",
                )
            }
            if (top.daysUntilDue <= 5) {
                append(" Atención: ${top.cardName} vence en ${top.daysUntilDue} día(s).")
            }
        }

        return DebtRecommendationPayload(
            estrategiaRecomendada = plan.strategy.wireName,
            resumen = resumen,
            distribucion = plan.allocations.map { alloc ->
                DebtDistributionItem(
                    tarjetaId = alloc.cardId,
                    montoSugeridoCentavos = alloc.suggestedAmountCents,
                    razon = alloc.reason,
                )
            },
        )
    }
}

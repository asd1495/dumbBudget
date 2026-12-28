package com.dumbbudget.core.ai

import com.dumbbudget.core.common.di.DefaultDispatcher
import com.dumbbudget.core.model.DebtPaymentPlan
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class NarratedDebtRecommendation(
    val payload: DebtRecommendationPayload,
    val verifiedJson: String,
    val usedLocalSlm: Boolean,
    val guardrailVerdict: GuardrailVerdict = GuardrailVerdict.APPROVED,
    val guardrailNote: String = "",
    val modelFileName: String? = null,
    val tokensPerSecond: Float? = null,
    val generateTimeMs: Long? = null,
    val rawSlmOutput: String? = null,
)

/**
 * Generates an on-device structured JSON recommendation from a pre-calculated [DebtPaymentPlan].
 * Executes the local GGUF SLM when installed and enforces [LocalAiGuardrails] +
 * [DebtRecommendationJsonContract.parseAndValidate] so Kotlin's exact cent math is inviolable.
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
    private val localSlmEngine: LocalSlmEngine,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : DebtStrategyNarrator {

    override suspend fun narrate(
        plan: DebtPaymentPlan,
        currencyCode: String,
    ): NarratedDebtRecommendation = withContext(defaultDispatcher) {
        val deterministicPayload = DebtRecommendationJsonContract.fromDeterministicPlan(plan)
        val deterministicJson = DebtRecommendationJsonContract.serializePayload(deterministicPayload)

        if (!localSlmEngine.isGgufModelReady() || plan.allocations.isEmpty()) {
            return@withContext NarratedDebtRecommendation(
                payload = deterministicPayload,
                verifiedJson = deterministicJson,
                usedLocalSlm = false,
                guardrailVerdict = GuardrailVerdict.FALLBACK_DETERMINISTIC,
                guardrailNote = "Cálculo exacto determinístico en Kotlin (sin modelo GGUF cargado).",
            )
        }

        val prompt = buildAnonymizedPrompt(plan)
        val inferenceResult = localSlmEngine.generate(
            scope = LocalAiTaskScope.DEBT_PAYMENT_ADVISOR,
            userPrompt = prompt,
            maxTokens = LocalAiGuardrails.DEFAULT_MAX_OUTPUT_TOKENS,
        )

        inferenceResult.fold(
            onSuccess = { output ->
                val guarded = LocalAiGuardrails.validateDebtAdvisorOutput(
                    rawOutput = output.rawText,
                    deterministicPlan = plan,
                )
                NarratedDebtRecommendation(
                    payload = guarded.payload,
                    verifiedJson = DebtRecommendationJsonContract.serializePayload(guarded.payload),
                    usedLocalSlm = true,
                    guardrailVerdict = guarded.verdict,
                    guardrailNote = guarded.note,
                    modelFileName = output.modelFileName,
                    tokensPerSecond = output.tokensPerSecond,
                    generateTimeMs = output.generateTimeMs,
                    rawSlmOutput = LocalAiGuardrails.cleanModelText(output.rawText),
                )
            },
            onFailure = { error ->
                NarratedDebtRecommendation(
                    payload = deterministicPayload,
                    verifiedJson = deterministicJson,
                    usedLocalSlm = false,
                    guardrailVerdict = GuardrailVerdict.FALLBACK_DETERMINISTIC,
                    guardrailNote = "Respaldo determinístico activo (${error.message ?: "error de inferencia"}).",
                )
            },
        )
    }

    override fun buildAnonymizedPrompt(plan: DebtPaymentPlan): String = buildString {
        appendLine("Redacta la explicación en JSON exacto usando estos montos ya calculados (NO cambies ningún número):")
        appendLine("estrategia_recomendada: ${plan.strategy.wireName}")
        appendLine("presupuesto_centavos: ${plan.availableBudgetCents}")
        appendLine("asignado_centavos: ${plan.totalAllocatedCents}")
        appendLine("sobrante_centavos: ${plan.remainingBudgetCents}")
        plan.allocations.forEach { alloc ->
            appendLine(
                "- tarjeta_id=${alloc.cardId}, alias=${alloc.cardName}, " +
                    "monto_sugerido_centavos=${alloc.suggestedAmountCents}, " +
                    "tasa_anual_bps=${alloc.annualInterestRateBps}, " +
                    "dias_para_pago=${alloc.daysUntilDue}, " +
                    "cubre_sin_intereses=${alloc.coversStatementBalance}",
            )
        }
    }.trim()
}

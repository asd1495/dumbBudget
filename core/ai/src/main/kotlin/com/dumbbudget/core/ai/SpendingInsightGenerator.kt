package com.dumbbudget.core.ai

import com.dumbbudget.core.common.di.DefaultDispatcher
import com.dumbbudget.core.common.money.MoneyFormatter
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class SpendingInsightInput(
    val rangeSubtitle: String,
    val currencyCode: String,
    val totalIncomeCents: Long,
    val totalExpenseCents: Long,
    val netFlowCents: Long,
    val topCategoryShares: List<Pair<String, Float>>,
    val overallCreditUtilization: Float,
)

data class SpendingInsightResult(
    val text: String,
    val guardrailVerdict: GuardrailVerdict,
    val guardrailNote: String,
    val usedLocalSlm: Boolean,
    val modelFileName: String? = null,
    val tokensPerSecond: Float? = null,
    val generateTimeMs: Long? = null,
)

/**
 * Generates short, guardrail-verified spending insights from pre-aggregated Kotlin metrics.
 */
interface SpendingInsightGenerator {
    suspend fun generateInsight(input: SpendingInsightInput): SpendingInsightResult
    suspend fun runDiagnosticSelfTest(): SpendingInsightResult
}

@Singleton
class LocalSpendingInsightGenerator @Inject constructor(
    private val localSlmEngine: LocalSlmEngine,
    @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
) : SpendingInsightGenerator {

    override suspend fun generateInsight(input: SpendingInsightInput): SpendingInsightResult =
        withContext(defaultDispatcher) {
            val fallback = buildDeterministicFallback(input)
            if (!localSlmEngine.isGgufModelReady()) {
                return@withContext SpendingInsightResult(
                    text = fallback,
                    guardrailVerdict = GuardrailVerdict.FALLBACK_DETERMINISTIC,
                    guardrailNote = "Resumen determinístico en Kotlin (descarga un modelo .gguf en Ajustes para usar IA local).",
                    usedLocalSlm = false,
                )
            }

            val prompt = buildString {
                appendLine("Periodo: ${input.rangeSubtitle}")
                appendLine("Ingresos: ${MoneyFormatter.formatCents(input.totalIncomeCents, input.currencyCode)}")
                appendLine("Gastos: ${MoneyFormatter.formatCents(input.totalExpenseCents, input.currencyCode)}")
                appendLine("Balance neto: ${MoneyFormatter.formatCents(input.netFlowCents, input.currencyCode)}")
                appendLine("Utilizacion de credito: ${(input.overallCreditUtilization * 100f).roundToInt()}%")
                if (input.topCategoryShares.isNotEmpty()) {
                    appendLine("Principales categorias de gasto:")
                    input.topCategoryShares.take(3).forEach { (name, share) ->
                        appendLine("- $name: ${(share * 100f).roundToInt()}%")
                    }
                }
                append("Redacta un breve diagnostico y 1 consejo practico de ahorro.")
            }

            localSlmEngine.generate(
                scope = LocalAiTaskScope.SPENDING_INSIGHT,
                userPrompt = prompt,
                maxTokens = 160,
            ).fold(
                onSuccess = { output ->
                    val validated = LocalAiGuardrails.validateTextOutput(
                        rawOutput = output.rawText,
                        fallbackText = fallback,
                    )
                    SpendingInsightResult(
                        text = validated.safeText,
                        guardrailVerdict = validated.verdict,
                        guardrailNote = validated.note,
                        usedLocalSlm = true,
                        modelFileName = output.modelFileName,
                        tokensPerSecond = output.tokensPerSecond,
                        generateTimeMs = output.generateTimeMs,
                    )
                },
                onFailure = { error ->
                    SpendingInsightResult(
                        text = fallback,
                        guardrailVerdict = GuardrailVerdict.FALLBACK_DETERMINISTIC,
                        guardrailNote = "Respaldo determinístico (${error.message ?: "error de inferencia"}).",
                        usedLocalSlm = false,
                    )
                },
            )
        }

    override suspend fun runDiagnosticSelfTest(): SpendingInsightResult = withContext(defaultDispatcher) {
        val fallback = "El modelo local no pudo responder en este momento."
        if (!localSlmEngine.isGgufModelReady()) {
            return@withContext SpendingInsightResult(
                text = "Primero descarga o importa un modelo .gguf para probar la inferencia local.",
                guardrailVerdict = GuardrailVerdict.BLOCKED,
                guardrailNote = "Sin modelo .gguf instalado.",
                usedLocalSlm = false,
            )
        }

        localSlmEngine.generate(
            scope = LocalAiTaskScope.DIAGNOSTIC_SELF_TEST,
            userPrompt = "Confirma en una oración corta en español que estás operando localmente con los guardrails de privacidad de dumbBudget.",
            maxTokens = 80,
        ).fold(
            onSuccess = { output ->
                val validated = LocalAiGuardrails.validateTextOutput(
                    rawOutput = output.rawText,
                    fallbackText = fallback,
                )
                SpendingInsightResult(
                    text = validated.safeText,
                    guardrailVerdict = validated.verdict,
                    guardrailNote = validated.note,
                    usedLocalSlm = true,
                    modelFileName = output.modelFileName,
                    tokensPerSecond = output.tokensPerSecond,
                    generateTimeMs = output.generateTimeMs,
                )
            },
            onFailure = { error ->
                SpendingInsightResult(
                    text = error.message ?: fallback,
                    guardrailVerdict = GuardrailVerdict.FALLBACK_DETERMINISTIC,
                    guardrailNote = "Error al ejecutar el modelo local.",
                    usedLocalSlm = false,
                )
            },
        )
    }

    private fun buildDeterministicFallback(input: SpendingInsightInput): String {
        val topCategory = input.topCategoryShares.firstOrNull()
        val netLabel = MoneyFormatter.formatCents(input.netFlowCents, input.currencyCode)
        return buildString {
            if (input.netFlowCents >= 0L) {
                append("Mantienes un balance neto positivo de $netLabel en este periodo.")
            } else {
                append("Tus gastos superan tus ingresos por $netLabel en este periodo.")
            }
            if (topCategory != null) {
                val pct = (topCategory.second * 100f).roundToInt()
                append(" Tu mayor categoría de gasto es ${topCategory.first} ($pct%).")
            }
        }
    }
}

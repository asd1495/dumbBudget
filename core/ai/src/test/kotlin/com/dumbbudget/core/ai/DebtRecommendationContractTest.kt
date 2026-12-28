package com.dumbbudget.core.ai

import com.dumbbudget.core.model.CardPaymentAllocation
import com.dumbbudget.core.model.DebtPaymentPlan
import com.dumbbudget.core.model.DebtStrategyType
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DebtRecommendationContractTest {

    private val deterministicPlan = DebtPaymentPlan(
        strategy = DebtStrategyType.AVALANCHE,
        availableBudgetCents = 500_000L,
        totalAllocatedCents = 500_000L,
        remainingBudgetCents = 0L,
        summary = "Prioriza la tarjeta Banamex Oro por tener el interés anual más alto (62%) y corte en 4 días.",
        allocations = listOf(
            CardPaymentAllocation(
                cardId = "uuid-1",
                cardName = "Banamex Oro",
                suggestedAmountCents = 450_000L,
                daysUntilDue = 4,
                annualInterestRateBps = 6200,
                coversStatementBalance = true,
                coversMinimumPayment = true,
                reason = "Cubre el pago para no generar intereses y evita cargos de 62% anual.",
            ),
            CardPaymentAllocation(
                cardId = "uuid-2",
                cardName = "Nu",
                suggestedAmountCents = 50_000L,
                daysUntilDue = 15,
                annualInterestRateBps = 4500,
                coversStatementBalance = false,
                coversMinimumPayment = true,
                reason = "Cubre el pago mínimo.",
            ),
        ),
    )

    @Test
    fun `serialize and parseAndValidate round-trip matches SKILL md JSON contract`() {
        val json = DebtRecommendationJsonContract.serialize(deterministicPlan)
        assertTrue(json.contains("\"estrategia_recomendada\": \"avalancha\""))
        assertTrue(json.contains("\"tarjeta_id\": \"uuid-1\""))
        assertTrue(json.contains("\"monto_sugerido_centavos\": 450000"))

        val parsed = DebtRecommendationJsonContract.parseAndValidate(json, deterministicPlan)
        assertTrue(parsed.isSuccess)
        assertEquals(2, parsed.getOrThrow().distribucion.size)
        assertEquals(450_000L, parsed.getOrThrow().distribucion.first().montoSugeridoCentavos)
    }

    @Test
    fun `parseAndValidate rejects SLM output that tampers with even 1 centavo`() {
        val tamperedJson = """
            {
              "estrategia_recomendada": "avalancha",
              "resumen": "Resumen redactado por SLM",
              "distribucion": [
                {
                  "tarjeta_id": "uuid-1",
                  "monto_sugerido_centavos": 450001,
                  "razon": "Cubre el pago"
                },
                {
                  "tarjeta_id": "uuid-2",
                  "monto_sugerido_centavos": 50000,
                  "razon": "Cubre el mínimo"
                }
              ]
            }
        """.trimIndent()

        val result = DebtRecommendationJsonContract.parseAndValidate(tamperedJson, deterministicPlan)
        assertTrue("Validator MUST reject tampered amounts", result.isFailure)
    }

    @Test
    fun `parseAndValidate rejects floating point amounts or wrong strategy`() {
        val floatJson = """
            {
              "estrategia_recomendada": "avalancha",
              "resumen": "Resumen",
              "distribucion": [
                { "tarjeta_id": "uuid-1", "monto_sugerido_centavos": 450000.5, "razon": "ok" },
                { "tarjeta_id": "uuid-2", "monto_sugerido_centavos": 50000, "razon": "ok" }
              ]
            }
        """.trimIndent()

        val wrongStrategyJson = DebtRecommendationJsonContract
            .serialize(deterministicPlan)
            .replace("\"avalancha\"", "\"bola_de_nieve\"")

        assertTrue(DebtRecommendationJsonContract.parseAndValidate(floatJson, deterministicPlan).isFailure)
        assertTrue(DebtRecommendationJsonContract.parseAndValidate(wrongStrategyJson, deterministicPlan).isFailure)
    }

    @Test
    fun `localDebtStrategyNarrator runs local SLM engine and enforces exact Kotlin cent math`() = runTest {
        val dispatcher = StandardTestDispatcher(testScheduler)
        val expectedJson = DebtRecommendationJsonContract.serialize(deterministicPlan)
        val fakeEngine = object : LocalSlmEngine {
            override fun isGgufModelReady(): Boolean = true
            override suspend fun generate(
                scope: LocalAiTaskScope,
                userPrompt: String,
                maxTokens: Int,
            ): Result<SlmInferenceOutput> = Result.success(
                SlmInferenceOutput(
                    rawText = expectedJson,
                    tokensGenerated = 64,
                    tokensPerSecond = 18.5f,
                    generateTimeMs = 1200L,
                    modelFileName = "qwen2.5-0.5b-instruct-q4_k_m.gguf",
                ),
            )

            override fun releaseModel() = Unit
            override fun close() = Unit
        }
        val narrator = LocalDebtStrategyNarrator(fakeEngine, dispatcher)

        val prompt = narrator.buildAnonymizedPrompt(deterministicPlan)
        assertTrue(prompt.contains("avalancha"))
        assertTrue(prompt.contains("uuid-1"))
        assertTrue(prompt.contains("450000"))

        val result = narrator.narrate(deterministicPlan, currencyCode = "MXN")
        assertTrue(result.usedLocalSlm)
        assertEquals(GuardrailVerdict.APPROVED, result.guardrailVerdict)
        assertEquals(18.5f, result.tokensPerSecond)
        assertTrue(DebtRecommendationJsonContract.parseAndValidate(result.verifiedJson, deterministicPlan).isSuccess)
    }
}

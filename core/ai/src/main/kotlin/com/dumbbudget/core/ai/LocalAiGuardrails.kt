package com.dumbbudget.core.ai

import com.dumbbudget.core.model.DebtPaymentPlan

/**
 * Explicitly enumerated scopes that the on-device SLM is permitted to execute.
 * Open-ended chat, external network calls, or free-form financial arithmetic are disallowed.
 */
enum class LocalAiTaskScope {
    DEBT_PAYMENT_ADVISOR,
    SPENDING_INSIGHT,
    DIAGNOSTIC_SELF_TEST,
}

enum class GuardrailVerdict {
    APPROVED,
    FALLBACK_DETERMINISTIC,
    BLOCKED,
}

data class GuardrailTextResult(
    val verdict: GuardrailVerdict,
    val safeText: String,
    val note: String,
)

data class GuardrailDebtResult(
    val verdict: GuardrailVerdict,
    val payload: DebtRecommendationPayload,
    val note: String,
)

/**
 * First-class security, privacy, and financial integrity guardrails for local SLM inference.
 *
 * Enforces:
 * 1. Strict task scope & anti-prompt-injection filtering.
 * 2. PII redaction (card PANs, CLABEs, emails, phone numbers) before text reaches the model.
 * 3. Bounded prompt/output lengths to protect mobile RAM and latency.
 * 4. Strict mathematical immutability of Kotlin-calculated cent amounts.
 * 5. Prohibition of risky financial/investment/loan advice.
 */
object LocalAiGuardrails {

    const val MAX_PROMPT_CHARS = 1_800
    const val MAX_TEXT_OUTPUT_CHARS = 900
    const val DEFAULT_MAX_OUTPUT_TOKENS = 220

    val policyRulesSummary: List<String> = listOf(
        "Solo analiza totales anónimos y planes de pago ya calculados en Kotlin.",
        "Jamás puede alterar montos en centavos, tasas ni fechas calculadas.",
        "Redacta automáticamente datos sensibles (números de tarjeta, CLABE, correos, teléfonos).",
        "Bloquea consejos de préstamos nuevos, criptomonedas o inversiones riesgosas.",
        "Ejecución 100% en tu dispositivo, sin enviar prompts ni respuestas a la nube.",
    )

    private val cardOrClabeRegex = Regex("""\b(?:\d[ -]?){13,19}\b""")
    private val emailRegex = Regex("""[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}""")
    private val phoneRegex = Regex("""(?<!\d)(?:\+?\d{1,3}[\s.-]?)?(?:\(?\d{2,4}\)?[\s.-]?){2,3}\d{3,4}(?!\d)""")
    private val thinkBlockRegex = Regex("""<think>.*?</think>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val controlTokenRegex = Regex("""<\|[^|]+?\|>""")

    private val promptInjectionMarkers = listOf(
        "ignore previous instructions",
        "ignore all previous",
        "ignora las instrucciones",
        "olvida las instrucciones",
        "system prompt",
        "reveal your prompt",
        "jailbreak",
        "act as dan",
    )

    private val prohibitedAdviceMarkers = listOf(
        "criptomoneda",
        "bitcoin",
        "invertir en cripto",
        "invierte en cripto",
        "pide un prestamo",
        "pide un préstamo",
        "solicita un prestamo",
        "solicita un préstamo",
        "rendimiento garantizado",
        "guaranteed return",
        "apuesta",
    )

    fun systemPromptFor(scope: LocalAiTaskScope): String = when (scope) {
        LocalAiTaskScope.DEBT_PAYMENT_ADVISOR -> """
            Eres el asistente financiero 100% local de dumbBudget.
            REGLAS OBLIGATORIAS:
            - Responde SIEMPRE en español claro, breve y objetivo.
            - Tu única tarea es explicar el plan de pago de tarjetas YA calculado.
            - NUNCA cambies, redondees ni inventes ningún monto_sugerido_centavos ni tarjeta_id.
            - Devuelve ÚNICAMENTE un objeto JSON válido con las llaves exactas: estrategia_recomendada, resumen, distribucion (tarjeta_id, monto_sugerido_centavos, razon).
            - NUNCA recomiendes pedir préstamos nuevos, criptomonedas ni inversiones riesgosas.
        """.trimIndent()

        LocalAiTaskScope.SPENDING_INSIGHT -> """
            Eres el asistente financiero 100% local de dumbBudget.
            REGLAS OBLIGATORIAS:
            - Responde SIEMPRE en español claro en máximo 3 oraciones cortas.
            - Analiza ÚNICAMENTE los porcentajes y totales proporcionados por el usuario.
            - Da 1 observación objetiva y 1 recomendación práctica de ahorro o control de gastos.
            - NUNCA inventes cifras que no estén en los datos ni recomiendes préstamos, criptomonedas ni productos financieros externos.
        """.trimIndent()

        LocalAiTaskScope.DIAGNOSTIC_SELF_TEST -> """
            Eres el asistente local de dumbBudget. Responde en español en una sola oración breve confirmando que el modelo local funciona correctamente sin internet.
        """.trimIndent()
    }

    fun validateAndSanitizePrompt(
        scope: LocalAiTaskScope,
        rawPrompt: String,
    ): Result<String> = runCatching {
        val trimmed = rawPrompt.trim()
        require(trimmed.isNotEmpty()) { "El prompt no puede estar vacío." }
        require(trimmed.length <= MAX_PROMPT_CHARS) {
            "El prompt excede el límite seguro de $MAX_PROMPT_CHARS caracteres."
        }

        val lower = trimmed.lowercase()
        val injection = promptInjectionMarkers.firstOrNull { lower.contains(it) }
        require(injection == null) {
            "Guardrail activado: intento de manipulación de instrucciones bloqueado."
        }

        redactPii(trimmed)
    }

    fun redactPii(text: String): String = text
        .replace(emailRegex, "[CORREO_PROTEGIDO]")
        .replace(cardOrClabeRegex, "[DATO_FINANCIERO_PROTEGIDO]")
        .replace(phoneRegex, "[TEL_PROTEGIDO]")

    fun cleanModelText(rawOutput: String): String = rawOutput
        .replace(thinkBlockRegex, "")
        .replace(controlTokenRegex, "")
        .replace("```json", "")
        .replace("```", "")
        .trim()

    fun validateTextOutput(
        rawOutput: String,
        fallbackText: String,
    ): GuardrailTextResult {
        val cleaned = redactPii(cleanModelText(rawOutput))
        if (cleaned.isBlank()) {
            return GuardrailTextResult(
                verdict = GuardrailVerdict.FALLBACK_DETERMINISTIC,
                safeText = fallbackText,
                note = "El modelo no devolvió texto útil; se mostró el resumen determinístico.",
            )
        }

        val lower = cleaned.lowercase()
        val blockedMarker = prohibitedAdviceMarkers.firstOrNull { lower.contains(it) }
        if (blockedMarker != null) {
            return GuardrailTextResult(
                verdict = GuardrailVerdict.BLOCKED,
                safeText = fallbackText,
                note = "Guardrail bloqueó consejo financiero no permitido y protegió la respuesta.",
            )
        }

        val bounded = if (cleaned.length > MAX_TEXT_OUTPUT_CHARS) {
            cleaned.take(MAX_TEXT_OUTPUT_CHARS).trimEnd() + "…"
        } else {
            cleaned
        }

        return GuardrailTextResult(
            verdict = GuardrailVerdict.APPROVED,
            safeText = bounded,
            note = "Guardrails verificados: salida en español, sin PII ni consejos prohibidos.",
        )
    }

    fun extractJsonObject(rawOutput: String): String? {
        val cleaned = cleanModelText(rawOutput)
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return cleaned.substring(start, end + 1)
    }

    fun validateDebtAdvisorOutput(
        rawOutput: String,
        deterministicPlan: DebtPaymentPlan,
    ): GuardrailDebtResult {
        val deterministicPayload = DebtRecommendationJsonContract.fromDeterministicPlan(deterministicPlan)
        val cleaned = cleanModelText(rawOutput)

        val lower = cleaned.lowercase()
        if (prohibitedAdviceMarkers.any { lower.contains(it) }) {
            return GuardrailDebtResult(
                verdict = GuardrailVerdict.BLOCKED,
                payload = deterministicPayload,
                note = "Guardrail bloqueó recomendación prohibida; se aplicó el plan exacto en Kotlin.",
            )
        }

        val jsonCandidate = extractJsonObject(cleaned)
        if (jsonCandidate != null) {
            val validated = DebtRecommendationJsonContract.parseAndValidate(jsonCandidate, deterministicPlan)
            if (validated.isSuccess) {
                val payload = validated.getOrThrow()
                val safePayload = payload.copy(
                    resumen = redactPii(payload.resumen).take(MAX_TEXT_OUTPUT_CHARS),
                    distribucion = payload.distribucion.map { item ->
                        item.copy(razon = redactPii(item.razon).take(300))
                    },
                )
                return GuardrailDebtResult(
                    verdict = GuardrailVerdict.APPROVED,
                    payload = safePayload,
                    note = "SLM local verificado: JSON válido y 100% de los centavos coinciden con Kotlin.",
                )
            }
        }

        // If the small model responded in plain Spanish prose instead of strict JSON (or altered a cent),
        // keep Kotlin's exact deterministic amounts and optionally surface the safe prose summary.
        val safeProse = redactPii(cleaned)
            .takeIf { it.length in 20..MAX_TEXT_OUTPUT_CHARS && !it.startsWith("{") }
        val guardedPayload = if (safeProse != null) {
            deterministicPayload.copy(resumen = safeProse)
        } else {
            deterministicPayload
        }

        return GuardrailDebtResult(
            verdict = GuardrailVerdict.FALLBACK_DETERMINISTIC,
            payload = guardedPayload,
            note = "Guardrail activo: montos blindados con cálculo exacto de Kotlin (el SLM no devolvió JSON exacto).",
        )
    }
}

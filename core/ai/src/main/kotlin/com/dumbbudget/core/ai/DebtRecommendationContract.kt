package com.dumbbudget.core.ai

import com.dumbbudget.core.model.DebtPaymentPlan

data class DebtDistributionItem(
    val tarjetaId: String,
    val montoSugeridoCentavos: Long,
    val razon: String,
)

data class DebtRecommendationPayload(
    val estrategiaRecomendada: String,
    val resumen: String,
    val distribucion: List<DebtDistributionItem>,
)

/**
 * Serializer and strict mathematical validator for the Level-2 SLM JSON contract defined in SKILL.md.
 *
 * Inviolable rule (AGENTS.md):
 * Local SLMs MUST NEVER alter monetary amounts computed deterministically in Kotlin.
 * [parseAndValidate] rejects any JSON payload whose strategy, card IDs, or cent amounts
 * diverge from [DebtPaymentPlan] by even a single cent.
 */
object DebtRecommendationJsonContract {

    fun serialize(plan: DebtPaymentPlan): String {
        val payload = fromDeterministicPlan(plan)
        return serializePayload(payload)
    }

    fun fromDeterministicPlan(plan: DebtPaymentPlan): DebtRecommendationPayload =
        DebtRecommendationPayload(
            estrategiaRecomendada = plan.strategy.wireName,
            resumen = plan.summary,
            distribucion = plan.allocations.map { allocation ->
                DebtDistributionItem(
                    tarjetaId = allocation.cardId,
                    montoSugeridoCentavos = allocation.suggestedAmountCents,
                    razon = allocation.reason,
                )
            },
        )

    fun serializePayload(payload: DebtRecommendationPayload): String = buildString {
        append("{\n")
        append("  \"estrategia_recomendada\": \"${escapeJson(payload.estrategiaRecomendada)}\",\n")
        append("  \"resumen\": \"${escapeJson(payload.resumen)}\",\n")
        append("  \"distribucion\": [\n")
        payload.distribucion.forEachIndexed { index, item ->
            append("    {\n")
            append("      \"tarjeta_id\": \"${escapeJson(item.tarjetaId)}\",\n")
            append("      \"monto_sugerido_centavos\": ${item.montoSugeridoCentavos},\n")
            append("      \"razon\": \"${escapeJson(item.razon)}\"\n")
            append("    }")
            if (index < payload.distribucion.lastIndex) append(",")
            append("\n")
        }
        append("  ]\n")
        append("}")
    }

    fun parseAndValidate(
        rawJson: String,
        deterministicPlan: DebtPaymentPlan,
    ): Result<DebtRecommendationPayload> = runCatching {
        val parsed = MiniJsonParser(rawJson).parseObject()

        val strategy = parsed["estrategia_recomendada"] as? String
            ?: throw IllegalArgumentException("Missing estrategia_recomendada")
        val resumen = (parsed["resumen"] as? String)?.trim().orEmpty()
        require(resumen.isNotEmpty()) { "resumen must not be blank" }
        require(strategy == deterministicPlan.strategy.wireName) {
            "Strategy mismatch: expected ${deterministicPlan.strategy.wireName}, got $strategy"
        }

        val rawDistribution = parsed["distribucion"] as? List<*>
            ?: throw IllegalArgumentException("Missing distribucion array")

        val items = rawDistribution.map { element ->
            val obj = element as? Map<*, *>
                ?: throw IllegalArgumentException("Invalid distribucion entry")
            val cardId = obj["tarjeta_id"] as? String
                ?: throw IllegalArgumentException("Missing tarjeta_id")
            val amountCents = (obj["monto_sugerido_centavos"] as? Long)
                ?: throw IllegalArgumentException("Missing integer monto_sugerido_centavos")
            val reason = (obj["razon"] as? String)?.trim().orEmpty()
            require(reason.isNotEmpty()) { "razon must not be blank for card $cardId" }
            DebtDistributionItem(
                tarjetaId = cardId,
                montoSugeridoCentavos = amountCents,
                razon = reason,
            )
        }

        val expectedByCardId = deterministicPlan.allocations.associateBy { it.cardId }
        require(items.size == expectedByCardId.size) {
            "Distribution card count mismatch: expected ${expectedByCardId.size}, got ${items.size}"
        }

        val seenIds = hashSetOf<String>()
        for (item in items) {
            require(seenIds.add(item.tarjetaId)) {
                "Duplicate tarjeta_id in SLM output: ${item.tarjetaId}"
            }
            val expected = expectedByCardId[item.tarjetaId]
                ?: throw IllegalArgumentException("Unknown tarjeta_id in SLM output: ${item.tarjetaId}")
            require(item.montoSugeridoCentavos == expected.suggestedAmountCents) {
                "Arithmetic integrity violation for ${item.tarjetaId}: expected ${expected.suggestedAmountCents}, got ${item.montoSugeridoCentavos}"
            }
        }

        DebtRecommendationPayload(
            estrategiaRecomendada = strategy,
            resumen = resumen,
            distribucion = items,
        )
    }

    private fun escapeJson(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(ch)
            }
        }
    }
}

/**
 * Minimal strict JSON parser for JVM + Android without external serialization libraries.
 */
private class MiniJsonParser(private val input: String) {
    private var pos = 0

    fun parseObject(): Map<String, Any?> {
        skipWhitespace()
        expect('{')
        val result = linkedMapOf<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            pos++
            return result
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            skipWhitespace()
            val value = parseValue()
            result[key] = value
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' at index $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val result = mutableListOf<Any?>()
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return result
        }
        while (true) {
            skipWhitespace()
            result.add(parseValue())
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return result
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' at index $pos")
            }
        }
    }

    private fun parseValue(): Any? = when (peek()) {
        '{' -> parseObject()
        '[' -> parseArray()
        '"' -> parseString()
        '-', in '0'..'9' -> parseLong()
        't' -> {
            expectLiteral("true")
            true
        }
        'f' -> {
            expectLiteral("false")
            false
        }
        'n' -> {
            expectLiteral("null")
            null
        }
        else -> throw IllegalArgumentException("Unexpected token at index $pos")
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= input.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = input[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            val hex = input.substring(pos, pos + 4)
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape \\$esc")
                    }
                }
                else -> sb.append(ch)
            }
        }
        throw IllegalArgumentException("Unterminated string")
    }

    private fun parseLong(): Long {
        val start = pos
        if (peek() == '-') pos++
        while (pos < input.length && input[pos].isDigit()) {
            pos++
        }
        if (pos < input.length && (input[pos] == '.' || input[pos] == 'e' || input[pos] == 'E')) {
            throw IllegalArgumentException("Floating-point number not permitted for integer cents")
        }
        return input.substring(start, pos).toLong()
    }

    private fun expect(expected: Char) {
        if (pos >= input.length || input[pos] != expected) {
            throw IllegalArgumentException("Expected '$expected' at index $pos")
        }
        pos++
    }

    private fun expectLiteral(literal: String) {
        if (!input.startsWith(literal, pos)) {
            throw IllegalArgumentException("Expected '$literal' at index $pos")
        }
        pos += literal.length
    }

    private fun peek(): Char {
        if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
        return input[pos]
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) {
            pos++
        }
    }
}

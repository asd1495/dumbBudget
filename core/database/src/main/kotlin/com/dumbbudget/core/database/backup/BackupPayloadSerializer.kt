package com.dumbbudget.core.database.backup

import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import com.dumbbudget.core.model.UserPreferences
import java.time.Instant

data class BackupSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val exportedAtEpochMillis: Long,
    val accounts: List<Account>,
    val categories: List<Category>,
    val transactions: List<Transaction>,
    val creditCards: List<CreditCard>,
    val preferences: UserPreferences,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class BackupSummary(
    val accountsCount: Int,
    val categoriesCount: Int,
    val transactionsCount: Int,
    val creditCardsCount: Int,
)

/**
 * Deterministic JSON serializer/deserializer for encrypted local backups.
 * Uses strictly integer cents ([Long]) and epoch millis ([Long]) with zero floating-point values.
 */
object BackupPayloadSerializer {

    fun encode(snapshot: BackupSnapshot): String = buildString {
        append("{")
        append("\"schemaVersion\":${snapshot.schemaVersion},")
        append("\"exportedAtEpochMillis\":${snapshot.exportedAtEpochMillis},")
        append("\"preferences\":{")
        append("\"amoledPureBlackEnabled\":${snapshot.preferences.amoledPureBlackEnabled},")
        append("\"defaultCurrencyCode\":\"${escape(snapshot.preferences.defaultCurrencyCode)}\",")
        append("\"isLocalSlmInstalled\":${snapshot.preferences.isLocalSlmInstalled}")
        append("},")

        append("\"accounts\":[")
        snapshot.accounts.forEachIndexed { idx, a ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${escape(a.id)}\",")
            append("\"name\":\"${escape(a.name)}\",")
            append("\"type\":\"${a.type.name}\",")
            append("\"balanceCents\":${a.balanceCents},")
            append("\"currencyCode\":\"${escape(a.currencyCode)}\",")
            append("\"isActive\":${a.isActive}")
            append("}")
        }
        append("],")

        append("\"categories\":[")
        snapshot.categories.forEachIndexed { idx, c ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${escape(c.id)}\",")
            append("\"name\":\"${escape(c.name)}\",")
            append("\"type\":\"${c.type.name}\",")
            append("\"iconName\":\"${escape(c.iconName)}\",")
            append("\"isDefault\":${c.isDefault}")
            append("}")
        }
        append("],")

        append("\"creditCards\":[")
        snapshot.creditCards.forEachIndexed { idx, card ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${escape(card.id)}\",")
            append("\"name\":\"${escape(card.name)}\",")
            append("\"creditLimitCents\":${card.creditLimitCents},")
            append("\"currentBalanceCents\":${card.currentBalanceCents},")
            append("\"statementBalanceCents\":${card.statementBalanceCents},")
            append("\"minimumPaymentCents\":${card.minimumPaymentCents},")
            append("\"cutoffDay\":${card.cutoffDay},")
            append("\"paymentDueDay\":${card.paymentDueDay},")
            append("\"annualInterestRateBps\":${card.annualInterestRateBps},")
            append("\"isActive\":${card.isActive}")
            append("}")
        }
        append("],")

        append("\"transactions\":[")
        snapshot.transactions.forEachIndexed { idx, tx ->
            if (idx > 0) append(",")
            append("{")
            append("\"id\":\"${escape(tx.id)}\",")
            append("\"accountId\":\"${escape(tx.accountId)}\",")
            append("\"categoryId\":\"${escape(tx.categoryId)}\",")
            append("\"amountCents\":${tx.amountCents},")
            append("\"type\":\"${tx.type.name}\",")
            append("\"note\":\"${escape(tx.note)}\",")
            append("\"occurredAtEpochMillis\":${tx.occurredAt.toEpochMilli()},")
            val cardJson = tx.creditCardId?.let { "\"${escape(it)}\"" } ?: "null"
            append("\"creditCardId\":$cardJson")
            append("}")
        }
        append("]}")
    }

    fun decode(json: String): BackupSnapshot {
        val root = BackupJsonParser(json).parseObject()
        val schemaVersion = root.reqLong("schemaVersion").toInt()
        require(schemaVersion == BackupSnapshot.CURRENT_SCHEMA_VERSION) {
            "Versión de esquema de backup no soportada: $schemaVersion"
        }
        val exportedAt = root.reqLong("exportedAtEpochMillis")

        val prefsObj = root.reqObject("preferences")
        val preferences = UserPreferences(
            amoledPureBlackEnabled = prefsObj.reqBool("amoledPureBlackEnabled"),
            defaultCurrencyCode = prefsObj.reqString("defaultCurrencyCode"),
            isLocalSlmInstalled = prefsObj.reqBool("isLocalSlmInstalled"),
        )

        val accounts = root.reqArray("accounts").map { item ->
            val obj = item.asObj()
            Account(
                id = obj.reqString("id"),
                name = obj.reqString("name"),
                type = AccountType.valueOf(obj.reqString("type")),
                balanceCents = obj.reqLong("balanceCents"),
                currencyCode = obj.reqString("currencyCode"),
                isActive = obj.reqBool("isActive"),
            )
        }

        val categories = root.reqArray("categories").map { item ->
            val obj = item.asObj()
            Category(
                id = obj.reqString("id"),
                name = obj.reqString("name"),
                type = CategoryType.valueOf(obj.reqString("type")),
                iconName = obj.reqString("iconName"),
                isDefault = obj.reqBool("isDefault"),
            )
        }

        val creditCards = root.reqArray("creditCards").map { item ->
            val obj = item.asObj()
            CreditCard(
                id = obj.reqString("id"),
                name = obj.reqString("name"),
                creditLimitCents = obj.reqLong("creditLimitCents"),
                currentBalanceCents = obj.reqLong("currentBalanceCents"),
                statementBalanceCents = obj.reqLong("statementBalanceCents"),
                minimumPaymentCents = obj.reqLong("minimumPaymentCents"),
                cutoffDay = obj.reqLong("cutoffDay").toInt(),
                paymentDueDay = obj.reqLong("paymentDueDay").toInt(),
                annualInterestRateBps = obj.reqLong("annualInterestRateBps").toInt(),
                isActive = obj.reqBool("isActive"),
            )
        }

        val transactions = root.reqArray("transactions").map { item ->
            val obj = item.asObj()
            Transaction(
                id = obj.reqString("id"),
                accountId = obj.reqString("accountId"),
                categoryId = obj.reqString("categoryId"),
                amountCents = obj.reqLong("amountCents"),
                type = TransactionType.valueOf(obj.reqString("type")),
                note = obj.reqString("note"),
                occurredAt = Instant.ofEpochMilli(obj.reqLong("occurredAtEpochMillis")),
                creditCardId = obj["creditCardId"] as? String,
            )
        }

        return BackupSnapshot(
            schemaVersion = schemaVersion,
            exportedAtEpochMillis = exportedAt,
            accounts = accounts,
            categories = categories,
            transactions = transactions,
            creditCards = creditCards,
            preferences = preferences,
        )
    }

    private fun escape(value: String): String = buildString(value.length) {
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

    @Suppress("UNCHECKED_CAST")
    private fun Any?.asObj(): Map<String, Any?> = this as? Map<String, Any?>
        ?: throw IllegalArgumentException("Expected JSON object")

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.reqObject(key: String): Map<String, Any?> = this[key] as? Map<String, Any?>
        ?: throw IllegalArgumentException("Missing object field: $key")

    private fun Map<String, Any?>.reqArray(key: String): List<Any?> = this[key] as? List<*>
        ?: throw IllegalArgumentException("Missing array field: $key")

    private fun Map<String, Any?>.reqString(key: String): String = this[key] as? String
        ?: throw IllegalArgumentException("Missing string field: $key")

    private fun Map<String, Any?>.reqLong(key: String): Long = this[key] as? Long
        ?: throw IllegalArgumentException("Missing long field: $key")

    private fun Map<String, Any?>.reqBool(key: String): Boolean = this[key] as? Boolean
        ?: throw IllegalArgumentException("Missing boolean field: $key")
}

private class BackupJsonParser(private val input: String) {
    private var pos = 0

    fun parseObject(): Map<String, Any?> {
        skipWhitespace()
        expect('{')
        val map = linkedMapOf<String, Any?>()
        skipWhitespace()
        if (peek() == '}') {
            pos++
            return map
        }
        while (true) {
            skipWhitespace()
            val key = parseString()
            skipWhitespace()
            expect(':')
            skipWhitespace()
            map[key] = parseValue()
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return map
                }
                else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        expect('[')
        val list = mutableListOf<Any?>()
        skipWhitespace()
        if (peek() == ']') {
            pos++
            return list
        }
        while (true) {
            skipWhitespace()
            list.add(parseValue())
            skipWhitespace()
            when (peek()) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return list
                }
                else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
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
        else -> throw IllegalArgumentException("Unexpected token at $pos")
    }

    private fun parseString(): String {
        expect('"')
        val sb = StringBuilder()
        while (pos < input.length) {
            val ch = input[pos++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    when (val esc = input[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            sb.append(input.substring(pos, pos + 4).toInt(16).toChar())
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
        while (pos < input.length && input[pos].isDigit()) pos++
        return input.substring(start, pos).toLong()
    }

    private fun expect(expected: Char) {
        if (pos >= input.length || input[pos] != expected) {
            throw IllegalArgumentException("Expected '$expected' at $pos")
        }
        pos++
    }

    private fun expectLiteral(literal: String) {
        if (!input.startsWith(literal, pos)) {
            throw IllegalArgumentException("Expected '$literal' at $pos")
        }
        pos += literal.length
    }

    private fun peek(): Char {
        if (pos >= input.length) throw IllegalArgumentException("Unexpected end of JSON")
        return input[pos]
    }

    private fun skipWhitespace() {
        while (pos < input.length && input[pos].isWhitespace()) pos++
    }
}

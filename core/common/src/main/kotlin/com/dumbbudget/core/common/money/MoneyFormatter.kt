package com.dumbbudget.core.common.money

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale

/**
 * Exact monetary conversion utilities backed by integer cents ([Long]) and [BigDecimal].
 */
object MoneyFormatter {

    fun centsToBigDecimal(cents: Long): BigDecimal =
        BigDecimal.valueOf(cents, 2)

    fun bigDecimalToCents(amount: BigDecimal): Long =
        amount.setScale(2, RoundingMode.HALF_UP)
            .movePointRight(2)
            .longValueExact()

    /**
     * Parses a user-entered decimal string (e.g. "125.50", "1,250.5", "40") into exact integer cents.
     * Returns null if blank, malformed, non-positive (unless [allowZero] is true), or overflowing [Long].
     */
    fun parseAmountToCents(rawInput: String, allowZero: Boolean = false): Long? {
        val cleaned = rawInput.trim().replace(",", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val decimal = cleaned.toBigDecimalOrNull() ?: return null
        val cents = runCatching { bigDecimalToCents(decimal) }.getOrNull() ?: return null
        return when {
            cents < 0L -> null
            cents == 0L && !allowZero -> null
            else -> cents
        }
    }

    fun formatCents(
        cents: Long,
        currencyCode: String = "MXN",
        locale: Locale = Locale.getDefault(),
    ): String {
        val formatter = NumberFormat.getCurrencyInstance(locale).apply {
            currency = Currency.getInstance(currencyCode)
        }
        return formatter.format(centsToBigDecimal(cents))
    }

    fun formatInterestRateBps(bps: Int): String {
        val percentage = BigDecimal.valueOf(bps.toLong(), 2).stripTrailingZeros()
        return "${percentage.toPlainString()}%"
    }

    /**
     * Parses an annual interest rate percentage string (e.g. "62", "45.75", "0") into
     * exact integer basis points (e.g. 6200, 4575, 0) using [BigDecimal].
     */
    fun parseInterestRateToBps(rawInput: String): Int? {
        val cleaned = rawInput.trim().replace("%", "").replace(",", "").replace(" ", "")
        if (cleaned.isEmpty()) return null
        val decimal = cleaned.toBigDecimalOrNull() ?: return null
        val bpsLong = runCatching {
            decimal.setScale(2, RoundingMode.HALF_UP)
                .movePointRight(2)
                .longValueExact()
        }.getOrNull() ?: return null
        return if (bpsLong in 0L..MAX_INTEREST_RATE_BPS) bpsLong.toInt() else null
    }

    private const val MAX_INTEREST_RATE_BPS = 50_000L // 500.00% safety bound
}

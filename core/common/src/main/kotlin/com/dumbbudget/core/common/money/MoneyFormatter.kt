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
}

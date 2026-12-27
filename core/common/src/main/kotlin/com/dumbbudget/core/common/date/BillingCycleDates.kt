package com.dumbbudget.core.common.date

import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/**
 * Deterministic billing-cycle date calculator using java.time.
 * Safely clamps days 29..31 to the actual length of shorter months (28/29/30 days).
 */
object BillingCycleDates {

    const val DUE_SOON_THRESHOLD_DAYS = 5

    fun resolveDayInMonth(yearMonth: YearMonth, dayOfMonth: Int): LocalDate {
        require(dayOfMonth in 1..31) { "dayOfMonth must be between 1 and 31" }
        val clampedDay = dayOfMonth.coerceAtMost(yearMonth.lengthOfMonth())
        return yearMonth.atDay(clampedDay)
    }

    fun nextOccurrence(dayOfMonth: Int, referenceDate: LocalDate = LocalDate.now()): LocalDate {
        val currentMonth = YearMonth.from(referenceDate)
        val candidate = resolveDayInMonth(currentMonth, dayOfMonth)
        return if (!candidate.isBefore(referenceDate)) {
            candidate
        } else {
            resolveDayInMonth(currentMonth.plusMonths(1), dayOfMonth)
        }
    }

    fun daysUntil(dayOfMonth: Int, referenceDate: LocalDate = LocalDate.now()): Int {
        val nextDate = nextOccurrence(dayOfMonth, referenceDate)
        return ChronoUnit.DAYS.between(referenceDate, nextDate).toInt()
    }

    fun isPaymentDueSoon(paymentDueDay: Int, referenceDate: LocalDate = LocalDate.now()): Boolean =
        daysUntil(paymentDueDay, referenceDate) <= DUE_SOON_THRESHOLD_DAYS
}

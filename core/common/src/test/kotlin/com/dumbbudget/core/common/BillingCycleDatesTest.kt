package com.dumbbudget.core.common

import com.dumbbudget.core.common.date.BillingCycleDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class BillingCycleDatesTest {

    @Test
    fun `resolveDayInMonth clamps day 31 in non-leap February to Feb 28`() {
        val resolved = BillingCycleDates.resolveDayInMonth(YearMonth.of(2025, 2), 31)
        assertEquals(LocalDate.of(2025, 2, 28), resolved)
    }

    @Test
    fun `resolveDayInMonth clamps day 31 in leap February to Feb 29`() {
        val resolved = BillingCycleDates.resolveDayInMonth(YearMonth.of(2028, 2), 31)
        assertEquals(LocalDate.of(2028, 2, 29), resolved)
    }

    @Test
    fun `nextOccurrence rolls over to next month when day already passed`() {
        val reference = LocalDate.of(2026, 3, 20)
        val next = BillingCycleDates.nextOccurrence(dayOfMonth = 5, referenceDate = reference)
        assertEquals(LocalDate.of(2026, 4, 5), next)
        assertEquals(16, BillingCycleDates.daysUntil(dayOfMonth = 5, referenceDate = reference))
    }

    @Test
    fun `isPaymentDueSoon triggers within five days`() {
        val reference = LocalDate.of(2026, 3, 10)
        assertTrue(BillingCycleDates.isPaymentDueSoon(paymentDueDay = 15, referenceDate = reference))
        assertFalse(BillingCycleDates.isPaymentDueSoon(paymentDueDay = 16, referenceDate = reference))
    }
}

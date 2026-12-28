package com.dumbbudget.core.common

import com.dumbbudget.core.common.money.InstallmentCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallmentCalculatorTest {

    @Test
    fun `MSI divides evenly and absorbs cent remainder in first installment`() {
        // $100.00 (10_000 cents) over 3 MSI -> 3334 + 3333 + 3333 = 10_000 exact!
        val schedule = InstallmentCalculator.calculate(
            principalCents = 10_000L,
            totalMonths = 3,
            annualInterestRateBps = 0,
        )

        assertTrue(schedule.isInterestFree)
        assertEquals(10_000L, schedule.totalPayableCents)
        assertEquals(0L, schedule.totalInterestCents)
        assertEquals(3_334L, schedule.firstInstallmentCents)
        assertEquals(3_333L, schedule.monthlyInstallmentCents)
        assertEquals(
            schedule.totalPayableCents,
            schedule.firstInstallmentCents + schedule.monthlyInstallmentCents * 2,
        )
    }

    @Test
    fun `MCI calculates fixed monthly amortization payment with exact interest`() {
        // $12,000.00 (1_200_000 cents) at 24.00% annual (2% monthly) for 12 months
        // Standard PMT(2%, 12, 12000) = 1134.715 -> 113_472 cents/month
        val schedule = InstallmentCalculator.calculate(
            principalCents = 1_200_000L,
            totalMonths = 12,
            annualInterestRateBps = 2400,
        )

        assertFalse(schedule.isInterestFree)
        assertEquals(113_472L, schedule.monthlyInstallmentCents)
        assertEquals(1_361_664L, schedule.totalPayableCents)
        assertEquals(161_664L, schedule.totalInterestCents)
    }
}

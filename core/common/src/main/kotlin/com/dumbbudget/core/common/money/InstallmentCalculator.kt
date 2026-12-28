package com.dumbbudget.core.common.money

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

data class InstallmentScheduleSummary(
    val principalCents: Long,
    val totalPayableCents: Long,
    val totalInterestCents: Long,
    val firstInstallmentCents: Long,
    val monthlyInstallmentCents: Long,
    val totalMonths: Int,
    val annualInterestRateBps: Int,
) {
    val isInterestFree: Boolean
        get() = annualInterestRateBps == 0
}

/**
 * Deterministic Kotlin calculator for Credit Card installments:
 * - MSI (Meses Sin Intereses): exact integer cent division with cent remainder absorbed in month 1.
 * - MCI (Meses Con Intereses): standard fixed-payment amortization using [BigDecimal].
 */
object InstallmentCalculator {

    val STANDARD_TERMS: List<Int> = listOf(3, 6, 9, 12, 18, 24)

    fun calculate(
        principalCents: Long,
        totalMonths: Int,
        annualInterestRateBps: Int = 0,
    ): InstallmentScheduleSummary {
        require(principalCents > 0L) { "principalCents must be positive" }
        require(totalMonths >= 2) { "totalMonths must be at least 2" }
        require(annualInterestRateBps >= 0) { "annualInterestRateBps cannot be negative" }

        if (annualInterestRateBps == 0) {
            val baseCents = principalCents / totalMonths
            val remainderCents = principalCents % totalMonths
            return InstallmentScheduleSummary(
                principalCents = principalCents,
                totalPayableCents = principalCents,
                totalInterestCents = 0L,
                firstInstallmentCents = baseCents + remainderCents,
                monthlyInstallmentCents = baseCents,
                totalMonths = totalMonths,
                annualInterestRateBps = 0,
            )
        }

        // Fixed monthly payment (French amortization): P * r / (1 - (1 + r)^(-n))
        val mc = MathContext.DECIMAL128
        val principal = BigDecimal.valueOf(principalCents)
        val annualRate = BigDecimal.valueOf(annualInterestRateBps.toLong())
            .divide(BigDecimal.valueOf(10_000L), mc)
        val monthlyRate = annualRate.divide(BigDecimal.valueOf(12L), mc)

        val onePlusR = BigDecimal.ONE.add(monthlyRate, mc)
        val powPositive = onePlusR.pow(totalMonths, mc)
        val powNegative = BigDecimal.ONE.divide(powPositive, mc)
        val denominator = BigDecimal.ONE.subtract(powNegative, mc)

        val monthlyPayment = principal.multiply(monthlyRate, mc).divide(denominator, mc)
        val monthlyCents = monthlyPayment.setScale(0, RoundingMode.HALF_UP).longValueExact()
        val totalPayableCents = monthlyCents * totalMonths
        val totalInterestCents = (totalPayableCents - principalCents).coerceAtLeast(0L)

        return InstallmentScheduleSummary(
            principalCents = principalCents,
            totalPayableCents = totalPayableCents,
            totalInterestCents = totalInterestCents,
            firstInstallmentCents = monthlyCents,
            monthlyInstallmentCents = monthlyCents,
            totalMonths = totalMonths,
            annualInterestRateBps = annualInterestRateBps,
        )
    }
}

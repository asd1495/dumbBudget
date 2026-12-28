package com.dumbbudget.core.model

/**
 * Credit-card installment plan (MSI when [annualInterestRateBps] == 0, MCI when > 0).
 * All monetary amounts are stored as exact integer cents ([Long]).
 */
data class InstallmentPlan(
    val id: String,
    val creditCardId: String,
    val transactionId: String,
    val description: String,
    val principalCents: Long,
    val totalPayableCents: Long,
    val firstInstallmentCents: Long,
    val monthlyInstallmentCents: Long,
    val totalMonths: Int,
    val paidMonths: Int = 0,
    val annualInterestRateBps: Int = 0,
    val startYearMonth: String,
    val isActive: Boolean = true,
) {
    init {
        require(principalCents > 0L) { "principalCents must be positive" }
        require(totalMonths >= 2) { "totalMonths must be at least 2" }
        require(paidMonths in 0..totalMonths) { "paidMonths must be within 0..totalMonths" }
        require(annualInterestRateBps >= 0) { "annualInterestRateBps cannot be negative" }
    }

    val isInterestFree: Boolean
        get() = annualInterestRateBps == 0

    val remainingMonths: Int
        get() = (totalMonths - paidMonths).coerceAtLeast(0)

    val progressRatio: Float
        get() = (paidMonths.toFloat() / totalMonths.toFloat()).coerceIn(0f, 1f)

    val remainingBalanceCents: Long
        get() {
            if (remainingMonths <= 0) return 0L
            return if (paidMonths == 0) {
                totalPayableCents
            } else {
                (monthlyInstallmentCents * remainingMonths).coerceAtMost(totalPayableCents)
            }
        }
}

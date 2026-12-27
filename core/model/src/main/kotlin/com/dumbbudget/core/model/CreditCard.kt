package com.dumbbudget.core.model

/**
 * Domain model for a Credit Card.
 * Monetary amounts are represented in integer cents ([Long]) and annual interest rate
 * in basis points ([Int], e.g. 4500 = 45.00%).
 */
data class CreditCard(
    val id: String,
    val name: String,
    val creditLimitCents: Long,
    val currentBalanceCents: Long,
    val statementBalanceCents: Long,
    val minimumPaymentCents: Long,
    val cutoffDay: Int,
    val paymentDueDay: Int,
    val annualInterestRateBps: Int,
    val isActive: Boolean = true,
) {
    init {
        require(cutoffDay in 1..31) { "cutoffDay must be between 1 and 31" }
        require(paymentDueDay in 1..31) { "paymentDueDay must be between 1 and 31" }
        require(creditLimitCents >= 0L) { "creditLimitCents cannot be negative" }
        require(annualInterestRateBps >= 0) { "annualInterestRateBps cannot be negative" }
    }

    val utilizationRatio: Float
        get() = if (creditLimitCents <= 0L) {
            0f
        } else {
            (currentBalanceCents.toDouble() / creditLimitCents.toDouble()).toFloat().coerceIn(0f, 1f)
        }
}

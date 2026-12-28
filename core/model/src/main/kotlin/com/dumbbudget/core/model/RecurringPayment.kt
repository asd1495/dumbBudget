package com.dumbbudget.core.model

/**
 * Monthly recurring payment (subscriptions like Netflix, Spotify, Apple Music, utilities, etc.)
 * domiciled to either a credit card ([creditCardId] != null) or a cash/debit account.
 */
data class RecurringPayment(
    val id: String,
    val name: String,
    val amountCents: Long,
    val categoryId: String,
    val accountId: String,
    val creditCardId: String? = null,
    val billingDay: Int,
    val lastProcessedYearMonth: String? = null,
    val isActive: Boolean = true,
) {
    init {
        require(name.isNotBlank()) { "RecurringPayment name cannot be blank" }
        require(amountCents > 0L) { "RecurringPayment amountCents must be positive" }
        require(billingDay in 1..31) { "billingDay must be between 1 and 31" }
    }
}

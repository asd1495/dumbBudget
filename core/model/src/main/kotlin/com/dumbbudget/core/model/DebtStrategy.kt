package com.dumbbudget.core.model

enum class DebtStrategyType(val wireName: String) {
    AVALANCHE("avalancha"),
    SNOWBALL("bola_de_nieve"),
    DUE_DATE_URGENCY("urgencia_fecha_pago"),
}

data class CardPaymentAllocation(
    val cardId: String,
    val cardName: String,
    val suggestedAmountCents: Long,
    val daysUntilDue: Int,
    val annualInterestRateBps: Int,
    val coversStatementBalance: Boolean,
    val coversMinimumPayment: Boolean,
    val reason: String,
)

data class DebtPaymentPlan(
    val strategy: DebtStrategyType,
    val availableBudgetCents: Long,
    val totalAllocatedCents: Long,
    val remainingBudgetCents: Long,
    val summary: String,
    val allocations: List<CardPaymentAllocation>,
)

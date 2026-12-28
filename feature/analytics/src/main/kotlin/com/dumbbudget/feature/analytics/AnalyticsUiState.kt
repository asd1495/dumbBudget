package com.dumbbudget.feature.analytics

data class CategorySpendItem(
    val categoryId: String,
    val categoryName: String,
    val amountCents: Long,
    val shareRatio: Float,
)

data class MonthlyFlowItem(
    val monthKey: String,
    val monthLabel: String,
    val incomeCents: Long,
    val expenseCents: Long,
)

data class CardUtilizationItem(
    val cardId: String,
    val cardName: String,
    val currentBalanceCents: Long,
    val creditLimitCents: Long,
    val utilizationRatio: Float,
)

sealed interface AnalyticsUiState {
    data object Loading : AnalyticsUiState

    data class Success(
        val currencyCode: String,
        val totalIncomeCents: Long,
        val totalExpenseCents: Long,
        val netFlowCents: Long,
        val categoryBreakdown: List<CategorySpendItem>,
        val monthlyEvolution: List<MonthlyFlowItem>,
        val cardUtilizations: List<CardUtilizationItem>,
        val overallCreditUtilization: Float,
    ) : AnalyticsUiState

    data class Error(val throwable: Throwable) : AnalyticsUiState
}

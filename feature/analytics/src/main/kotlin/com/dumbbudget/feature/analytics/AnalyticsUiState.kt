package com.dumbbudget.feature.analytics

import com.dumbbudget.core.ai.SpendingInsightResult
import java.time.LocalDate

sealed interface AnalyticsTimeRange {
    data object ThisMonth : AnalyticsTimeRange
    data object OneWeek : AnalyticsTimeRange
    data object ThreeMonths : AnalyticsTimeRange
    data object SixMonths : AnalyticsTimeRange
    data object OneYear : AnalyticsTimeRange
    data class Custom(
        val startDate: LocalDate,
        val endDate: LocalDate,
    ) : AnalyticsTimeRange {
        init {
            require(!endDate.isBefore(startDate)) { "endDate cannot be before startDate" }
        }
    }
}

data class CategorySpendItem(
    val categoryId: String,
    val categoryName: String,
    val amountCents: Long,
    val shareRatio: Float,
)

data class ComboChartPoint(
    val key: String,
    val label: String,
    val incomeCents: Long,
    val expenseCents: Long,
    val netCents: Long,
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
        val selectedRange: AnalyticsTimeRange,
        val rangeSubtitle: String,
        val totalIncomeCents: Long,
        val totalExpenseCents: Long,
        val netFlowCents: Long,
        val categoryBreakdown: List<CategorySpendItem>,
        val comboSeries: List<ComboChartPoint>,
        val cardUtilizations: List<CardUtilizationItem>,
        val overallCreditUtilization: Float,
        val isLocalSlmAvailable: Boolean = false,
        val aiInsight: SpendingInsightResult? = null,
        val isGeneratingAiInsight: Boolean = false,
    ) : AnalyticsUiState

    data class Error(val throwable: Throwable) : AnalyticsUiState
}

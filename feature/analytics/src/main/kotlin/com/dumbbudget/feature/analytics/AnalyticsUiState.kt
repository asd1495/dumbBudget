package com.dumbbudget.feature.analytics

sealed interface AnalyticsUiState {
    data object Loading : AnalyticsUiState

    data class Success(
        val totalIncomeCents: Long,
        val totalExpenseCents: Long,
        val netFlowCents: Long,
    ) : AnalyticsUiState

    data class Error(val throwable: Throwable) : AnalyticsUiState
}

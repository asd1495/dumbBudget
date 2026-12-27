package com.dumbbudget.feature.dashboard

import com.dumbbudget.core.model.Transaction

sealed interface DashboardUiState {
    data object Loading : DashboardUiState

    data class Success(
        val totalBalanceCents: Long,
        val totalCardDebtCents: Long,
        val activeAccountsCount: Int,
        val activeCardsCount: Int,
        val recentTransactions: List<Transaction>,
    ) : DashboardUiState

    data class Error(val throwable: Throwable) : DashboardUiState
}

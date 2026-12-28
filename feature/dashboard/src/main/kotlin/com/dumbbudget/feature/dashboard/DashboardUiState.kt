package com.dumbbudget.feature.dashboard

import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction

sealed interface DashboardUiState {
    data object Loading : DashboardUiState

    data class Success(
        val accounts: List<Account>,
        val cards: List<CreditCard> = emptyList(),
        val totalBalanceCents: Long,
        val totalCardDebtCents: Long,
        val activeAccountsCount: Int,
        val activeCardsCount: Int,
        val recentTransactions: List<Transaction>,
        val categoriesById: Map<String, Category>,
        val currencyCode: String,
    ) : DashboardUiState

    data class Error(val throwable: Throwable) : DashboardUiState
}

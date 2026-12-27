package com.dumbbudget.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.mapper.toDomain
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    accountDao: AccountDao,
    creditCardDao: CreditCardDao,
    transactionDao: TransactionDao,
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        accountDao.observeActiveAccounts(),
        creditCardDao.observeActiveCards(),
        transactionDao.observeAll(),
    ) { accounts, cards, transactions ->
        val domainAccounts = accounts.map { it.toDomain() }
        val domainCards = cards.map { it.toDomain() }
        val recent = transactions.take(RECENT_TRANSACTIONS_LIMIT).map { it.toDomain() }

        DashboardUiState.Success(
            totalBalanceCents = domainAccounts.sumOf { it.balanceCents },
            totalCardDebtCents = domainCards.sumOf { it.currentBalanceCents },
            activeAccountsCount = domainAccounts.size,
            activeCardsCount = domainCards.size,
            recentTransactions = recent,
        ) as DashboardUiState
    }
        .catch { emit(DashboardUiState.Error(it)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DashboardUiState.Loading,
        )

    private companion object {
        const val RECENT_TRANSACTIONS_LIMIT = 5
    }
}

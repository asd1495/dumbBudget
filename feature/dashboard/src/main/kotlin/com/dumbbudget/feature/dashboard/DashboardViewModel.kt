package com.dumbbudget.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.database.repository.AccountRepository
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.TransactionRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    creditCardRepository: CreditCardRepository,
    transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        accountRepository.observeActiveAccounts(),
        creditCardRepository.observeActiveCards(),
        transactionRepository.observeAll(),
        categoryRepository.observeAll(),
        userPreferencesRepository.observePreferences(),
    ) { accounts, cards, transactions, categories, prefs ->
        DashboardUiState.Success(
            accounts = accounts,
            cards = cards,
            totalBalanceCents = accounts.sumOf { it.balanceCents },
            totalCardDebtCents = cards.sumOf { it.currentBalanceCents },
            activeAccountsCount = accounts.size,
            activeCardsCount = cards.size,
            recentTransactions = transactions.take(RECENT_TRANSACTIONS_LIMIT),
            categoriesById = categories.associateBy { it.id },
            currencyCode = prefs.defaultCurrencyCode,
        ) as DashboardUiState
    }
        .catch { emit(DashboardUiState.Error(it)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = DashboardUiState.Loading,
        )

    fun createAccount(
        name: String,
        type: AccountType,
        initialBalanceCents: Long,
        currencyCode: String,
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return

        viewModelScope.launch {
            accountRepository.upsert(
                Account(
                    id = UUID.randomUUID().toString(),
                    name = trimmedName,
                    type = type,
                    balanceCents = initialBalanceCents,
                    currencyCode = currencyCode,
                    isActive = true,
                ),
            )
        }
    }

    fun archiveAccount(accountId: String) {
        viewModelScope.launch {
            accountRepository.archive(accountId)
        }
    }

    private companion object {
        const val RECENT_TRANSACTIONS_LIMIT = 5
    }
}

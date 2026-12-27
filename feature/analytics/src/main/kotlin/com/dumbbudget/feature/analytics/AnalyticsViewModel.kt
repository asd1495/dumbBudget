package com.dumbbudget.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.database.repository.TransactionRepository
import com.dumbbudget.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
) : ViewModel() {

    val uiState: StateFlow<AnalyticsUiState> = transactionRepository.observeAll()
        .map { transactions ->
            val income = transactions
                .filter { it.type == TransactionType.INCOME }
                .sumOf { it.amountCents }
            val expense = transactions
                .filter { it.type == TransactionType.EXPENSE }
                .sumOf { it.amountCents }

            AnalyticsUiState.Success(
                totalIncomeCents = income,
                totalExpenseCents = expense,
                netFlowCents = income - expense,
            ) as AnalyticsUiState
        }
        .catch { emit(AnalyticsUiState.Error(it)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AnalyticsUiState.Loading,
        )
}

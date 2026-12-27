package com.dumbbudget.feature.transactions

import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.Transaction

sealed interface TransactionsUiState {
    data object Loading : TransactionsUiState

    data class Success(
        val transactions: List<Transaction>,
        val suggestedCategory: Category? = null,
    ) : TransactionsUiState

    data class Error(val throwable: Throwable) : TransactionsUiState
}

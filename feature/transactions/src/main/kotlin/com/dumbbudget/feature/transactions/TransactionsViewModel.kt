package com.dumbbudget.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.ai.TransactionClassifier
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.TransactionRepository
import com.dumbbudget.core.model.Category
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionClassifier: TransactionClassifier,
) : ViewModel() {

    private val suggestedCategory = MutableStateFlow<Category?>(null)

    val uiState: StateFlow<TransactionsUiState> = combine(
        transactionRepository.observeAll(),
        suggestedCategory,
    ) { transactions, suggestion ->
        TransactionsUiState.Success(
            transactions = transactions,
            suggestedCategory = suggestion,
        ) as TransactionsUiState
    }
        .catch { emit(TransactionsUiState.Error(it)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = TransactionsUiState.Loading,
        )

    fun onNoteChanged(note: String) {
        viewModelScope.launch {
            val suggestion = transactionClassifier.classify(note)
            if (suggestion != null && suggestion.isHighConfidence) {
                val categories = categoryRepository.observeAll().first()
                suggestedCategory.value = categories.getOrNull(suggestion.categoryIndex)
            } else {
                suggestedCategory.value = null
            }
        }
    }

    fun clearSuggestion() {
        suggestedCategory.value = null
    }

    override fun onCleared() {
        transactionClassifier.releaseSession()
        super.onCleared()
    }
}

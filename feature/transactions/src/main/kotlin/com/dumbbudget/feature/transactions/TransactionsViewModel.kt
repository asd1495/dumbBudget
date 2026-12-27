package com.dumbbudget.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.ai.TransactionClassifier
import com.dumbbudget.core.database.dao.CategoryDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.mapper.toDomain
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
    transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val transactionClassifier: TransactionClassifier,
) : ViewModel() {

    private val suggestedCategory = MutableStateFlow<Category?>(null)

    val uiState: StateFlow<TransactionsUiState> = combine(
        transactionDao.observeAll(),
        suggestedCategory,
    ) { entities, suggestion ->
        TransactionsUiState.Success(
            transactions = entities.map { it.toDomain() },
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
                val categories = categoryDao.observeAll().first().map { it.toDomain() }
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

package com.dumbbudget.feature.transactions

import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType

data class QuickCaptureDraft(
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    val note: String = "",
    val selectedAccountId: String? = null,
    val selectedCreditCardId: String? = null,
    val selectedCategoryId: String? = null,
    val isDeferredInstallments: Boolean = false,
    val installmentMonths: Int = 6,
    val installmentsWithInterest: Boolean = false,
    val installmentAnnualRateText: String = "",
    val isSaving: Boolean = false,
    val validationError: String? = null,
)

sealed interface TransactionsUiState {
    data object Loading : TransactionsUiState

    data class Success(
        val transactions: List<Transaction>,
        val accounts: List<Account>,
        val creditCards: List<CreditCard>,
        val categories: List<Category>,
        val categoriesById: Map<String, Category>,
        val accountsById: Map<String, Account>,
        val currencyCode: String,
        val activeFilter: TransactionType? = null,
        val suggestedCategory: Category? = null,
        val draft: QuickCaptureDraft = QuickCaptureDraft(),
    ) : TransactionsUiState

    data class Error(val throwable: Throwable) : TransactionsUiState
}

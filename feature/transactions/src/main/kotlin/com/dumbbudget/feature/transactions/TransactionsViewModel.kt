package com.dumbbudget.feature.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.ai.TransactionClassifier
import com.dumbbudget.core.common.money.InstallmentCalculator
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.database.repository.AccountRepository
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.InstallmentPlanRepository
import com.dumbbudget.core.database.repository.TransactionRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.YearMonth
import java.util.UUID
import javax.inject.Inject

@OptIn(FlowPreview::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val installmentPlanRepository: InstallmentPlanRepository,
    private val accountRepository: AccountRepository,
    private val creditCardRepository: CreditCardRepository,
    private val categoryRepository: CategoryRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val transactionClassifier: TransactionClassifier,
) : ViewModel() {

    private val activeFilter = MutableStateFlow<TransactionType?>(null)
    private val draft = MutableStateFlow(QuickCaptureDraft())
    private val noteForClassification = MutableStateFlow("")
    private val suggestedCategory = MutableStateFlow<Category?>(null)

    private val dataSnapshot = combine(
        transactionRepository.observeAll(),
        accountRepository.observeActiveAccounts(),
        creditCardRepository.observeActiveCards(),
        categoryRepository.observeAll(),
        userPreferencesRepository.observePreferences(),
    ) { transactions, accounts, cards, categories, prefs ->
        TransactionsDataSnapshot(
            transactions = transactions,
            accounts = accounts,
            creditCards = cards,
            categories = categories,
            currencyCode = prefs.defaultCurrencyCode,
        )
    }

    val uiState: StateFlow<TransactionsUiState> = combine(
        dataSnapshot,
        activeFilter,
        suggestedCategory,
        draft,
    ) { snapshot, filter, suggestion, currentDraft ->
        val filteredTransactions = if (filter == null) {
            snapshot.transactions
        } else {
            snapshot.transactions.filter { it.type == filter }
        }
        val matchingCategories = snapshot.categories.filter { it.type == currentDraft.type.toCategoryType() }
        val resolvedDraft = currentDraft.copy(
            selectedAccountId = currentDraft.selectedAccountId
                ?.takeIf { id -> snapshot.accounts.any { it.id == id } }
                ?: snapshot.accounts.firstOrNull()?.id,
            selectedCategoryId = currentDraft.selectedCategoryId
                ?.takeIf { id -> matchingCategories.any { it.id == id } }
                ?: matchingCategories.firstOrNull()?.id,
        )

        TransactionsUiState.Success(
            transactions = filteredTransactions,
            accounts = snapshot.accounts,
            creditCards = snapshot.creditCards,
            categories = snapshot.categories,
            categoriesById = snapshot.categories.associateBy { it.id },
            accountsById = snapshot.accounts.associateBy { it.id },
            currencyCode = snapshot.currencyCode,
            activeFilter = filter,
            suggestedCategory = suggestion,
            draft = resolvedDraft,
        ) as TransactionsUiState
    }
        .catch { emit(TransactionsUiState.Error(it)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = TransactionsUiState.Loading,
        )

    init {
        viewModelScope.launch {
            noteForClassification
                .debounce(CLASSIFIER_DEBOUNCE_MS)
                .distinctUntilChanged()
                .collect { note ->
                    classifyNote(note)
                }
        }
    }

    fun onFilterSelected(filter: TransactionType?) {
        activeFilter.value = filter
    }

    fun onTransactionTypeSelected(type: TransactionType) {
        draft.update {
            it.copy(
                type = type,
                selectedCreditCardId = if (type == TransactionType.INCOME) null else it.selectedCreditCardId,
                selectedCategoryId = null,
                isDeferredInstallments = if (type != TransactionType.EXPENSE) false else it.isDeferredInstallments,
                validationError = null,
            )
        }
        suggestedCategory.value = null
    }

    fun onAmountChanged(amountText: String) {
        draft.update { it.copy(amountText = amountText, validationError = null) }
    }

    fun onNoteChanged(note: String) {
        draft.update { it.copy(note = note) }
        noteForClassification.value = note
    }

    fun onAccountSelected(accountId: String) {
        draft.update {
            it.copy(
                selectedAccountId = accountId,
                selectedCreditCardId = if (it.type == TransactionType.EXPENSE) null else it.selectedCreditCardId,
                isDeferredInstallments = if (it.type == TransactionType.EXPENSE) false else it.isDeferredInstallments,
                validationError = null,
            )
        }
    }

    fun onCreditCardSelected(creditCardId: String?) {
        draft.update {
            it.copy(
                selectedCreditCardId = creditCardId,
                isDeferredInstallments = if (creditCardId == null) false else it.isDeferredInstallments,
                validationError = null,
            )
        }
    }

    fun onDeferredInstallmentsToggled(enabled: Boolean) {
        draft.update {
            it.copy(
                isDeferredInstallments = enabled,
                validationError = null,
            )
        }
    }

    fun onInstallmentMonthsSelected(months: Int) {
        draft.update { it.copy(installmentMonths = months, validationError = null) }
    }

    fun onInstallmentsWithInterestToggled(withInterest: Boolean) {
        draft.update {
            it.copy(
                installmentsWithInterest = withInterest,
                installmentAnnualRateText = if (!withInterest) "" else it.installmentAnnualRateText,
                validationError = null,
            )
        }
    }

    fun onInstallmentAnnualRateChanged(rateText: String) {
        draft.update { it.copy(installmentAnnualRateText = rateText, validationError = null) }
    }

    fun onCategorySelected(categoryId: String) {
        draft.update { it.copy(selectedCategoryId = categoryId, validationError = null) }
        suggestedCategory.value = null
    }

    fun applySuggestedCategory(category: Category) {
        draft.update {
            it.copy(
                selectedCategoryId = category.id,
                validationError = null,
            )
        }
        suggestedCategory.value = null
    }

    fun clearSuggestion() {
        suggestedCategory.value = null
    }

    fun resetDraft() {
        draft.value = QuickCaptureDraft()
        noteForClassification.value = ""
        suggestedCategory.value = null
    }

    fun prepareQuickCapture(preferredType: TransactionType? = null) {
        val resolvedType = preferredType ?: activeFilter.value ?: TransactionType.EXPENSE
        draft.value = QuickCaptureDraft(type = resolvedType)
        noteForClassification.value = ""
        suggestedCategory.value = null
    }

    fun createDefaultCashAccount() {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.observePreferences().first()
            val newAccountId = UUID.randomUUID().toString()
            accountRepository.upsert(
                Account(
                    id = newAccountId,
                    name = "Efectivo",
                    type = AccountType.CASH,
                    balanceCents = 0L,
                    currencyCode = prefs.defaultCurrencyCode,
                    isActive = true,
                ),
            )
            draft.update { it.copy(selectedAccountId = newAccountId, validationError = null) }
        }
    }

    fun saveQuickTransaction(onSaved: () -> Unit = {}) {
        val currentState = uiState.value as? TransactionsUiState.Success ?: return
        val currentDraft = currentState.draft
        val amountCents = MoneyFormatter.parseAmountToCents(currentDraft.amountText)
        if (amountCents == null) {
            draft.update { it.copy(validationError = "Ingresa un monto válido mayor a cero") }
            return
        }

        val accountId = currentDraft.selectedAccountId
        if (accountId == null) {
            draft.update { it.copy(validationError = "Crea o selecciona una cuenta primero") }
            return
        }

        val categoryId = currentDraft.selectedCategoryId
        if (categoryId == null) {
            draft.update { it.copy(validationError = "Selecciona una categoría") }
            return
        }

        if (
            currentDraft.type == TransactionType.TRANSFER &&
            categoryId == CARD_PAYMENT_CATEGORY_ID &&
            currentState.creditCards.isNotEmpty() &&
            currentDraft.selectedCreditCardId == null
        ) {
            draft.update { it.copy(validationError = "Selecciona la tarjeta de crédito a pagar") }
            return
        }

        val isInstallmentPurchase = currentDraft.type == TransactionType.EXPENSE &&
            currentDraft.selectedCreditCardId != null &&
            currentDraft.isDeferredInstallments

        val annualRateBps = if (isInstallmentPurchase && currentDraft.installmentsWithInterest) {
            val parsedBps = parsePercentToBps(currentDraft.installmentAnnualRateText)
            if (parsedBps == null || parsedBps <= 0) {
                draft.update {
                    it.copy(validationError = "Ingresa una tasa anual válida mayor a 0% para diferir con intereses")
                }
                return
            }
            parsedBps
        } else {
            0
        }

        // Validate sufficient balance / credit limit on the selected payment source
        val selectedAccount = currentState.accountsById[accountId]
        val selectedCard = currentDraft.selectedCreditCardId?.let { cardId ->
            currentState.creditCards.firstOrNull { it.id == cardId }
        }
        val installmentSchedule = if (isInstallmentPurchase) {
            InstallmentCalculator.calculate(
                principalCents = amountCents,
                totalMonths = currentDraft.installmentMonths,
                annualInterestRateBps = annualRateBps,
            )
        } else {
            null
        }

        when (currentDraft.type) {
            TransactionType.INCOME -> Unit

            TransactionType.EXPENSE -> {
                if (selectedCard != null) {
                    val requiredCredit = installmentSchedule?.totalPayableCents ?: amountCents
                    val availableCredit = (selectedCard.creditLimitCents - selectedCard.currentBalanceCents)
                        .coerceAtLeast(0L)
                    if (requiredCredit > availableCredit) {
                        draft.update {
                            it.copy(
                                validationError = "Crédito insuficiente en ${selectedCard.name} " +
                                    "(disponible: ${MoneyFormatter.formatCents(availableCredit, currentState.currencyCode)})",
                            )
                        }
                        return
                    }
                } else if (selectedAccount != null && amountCents > selectedAccount.balanceCents) {
                    draft.update {
                        it.copy(
                            validationError = "Saldo insuficiente en ${selectedAccount.name} " +
                                "(disponible: ${MoneyFormatter.formatCents(selectedAccount.balanceCents, selectedAccount.currencyCode)})",
                        )
                    }
                    return
                }
            }

            TransactionType.TRANSFER -> {
                if (selectedAccount != null && amountCents > selectedAccount.balanceCents) {
                    draft.update {
                        it.copy(
                            validationError = "Saldo insuficiente en ${selectedAccount.name} " +
                                "(disponible: ${MoneyFormatter.formatCents(selectedAccount.balanceCents, selectedAccount.currencyCode)})",
                        )
                    }
                    return
                }
            }
        }

        viewModelScope.launch {
            draft.update { it.copy(isSaving = true, validationError = null) }
            try {
                val txId = UUID.randomUUID().toString()
                val rawNote = currentDraft.note.trim()
                if (isInstallmentPurchase && installmentSchedule != null) {
                    val cardId = requireNotNull(currentDraft.selectedCreditCardId)
                    val schedule = installmentSchedule
                    val fallbackDesc = currentState.categoriesById[categoryId]?.name ?: "Compra a meses"
                    val baseDesc = rawNote.ifBlank { fallbackDesc }
                    val modeTag = if (annualRateBps == 0) "MSI" else "MCI"
                    val transaction = Transaction(
                        id = txId,
                        accountId = accountId,
                        categoryId = categoryId,
                        amountCents = schedule.totalPayableCents,
                        type = TransactionType.EXPENSE,
                        note = "$baseDesc (${schedule.totalMonths} $modeTag)",
                        occurredAt = Instant.now(),
                        creditCardId = cardId,
                    )
                    val plan = InstallmentPlan(
                        id = UUID.randomUUID().toString(),
                        creditCardId = cardId,
                        transactionId = txId,
                        description = baseDesc,
                        principalCents = schedule.principalCents,
                        totalPayableCents = schedule.totalPayableCents,
                        firstInstallmentCents = schedule.firstInstallmentCents,
                        monthlyInstallmentCents = schedule.monthlyInstallmentCents,
                        totalMonths = schedule.totalMonths,
                        paidMonths = 0,
                        annualInterestRateBps = annualRateBps,
                        startYearMonth = YearMonth.now().toString(),
                        isActive = true,
                    )
                    installmentPlanRepository.recordInstallmentPurchase(transaction, plan)
                } else {
                    transactionRepository.recordTransaction(
                        Transaction(
                            id = txId,
                            accountId = accountId,
                            categoryId = categoryId,
                            amountCents = amountCents,
                            type = currentDraft.type,
                            note = rawNote,
                            occurredAt = Instant.now(),
                            creditCardId = currentDraft.selectedCreditCardId,
                        ),
                    )
                }
                resetDraft()
                onSaved()
            } catch (e: Exception) {
                draft.update {
                    it.copy(
                        isSaving = false,
                        validationError = e.message ?: "No se pudo guardar el movimiento",
                    )
                }
            }
        }
    }

    private fun parsePercentToBps(input: String): Int? {
        val cleaned = input.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        val pct = cleaned.toBigDecimalOrNull() ?: return null
        if (pct < BigDecimal.ZERO || pct > BigDecimal("250")) return null
        return pct.multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toInt()
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            transactionRepository.deleteTransaction(transactionId)
        }
    }

    private suspend fun classifyNote(note: String) {
        if (note.isBlank()) {
            suggestedCategory.value = null
            return
        }
        val suggestion = transactionClassifier.classify(note)
        if (suggestion != null && suggestion.isHighConfidence) {
            val categories = categoryRepository.observeAll().first()
            suggestedCategory.value = suggestion.categoryId?.let { id ->
                categories.firstOrNull { it.id == id }
            } ?: categories.getOrNull(suggestion.categoryIndex)
        } else {
            suggestedCategory.value = null
        }
    }

    override fun onCleared() {
        transactionClassifier.releaseSession()
        super.onCleared()
    }

    private companion object {
        const val CLASSIFIER_DEBOUNCE_MS = 250L
        const val CARD_PAYMENT_CATEGORY_ID = "00000000-0000-4000-8000-000000000201"
    }
}

private data class TransactionsDataSnapshot(
    val transactions: List<Transaction>,
    val accounts: List<Account>,
    val creditCards: List<com.dumbbudget.core.model.CreditCard>,
    val categories: List<Category>,
    val currencyCode: String,
)

private fun TransactionType.toCategoryType(): CategoryType = when (this) {
    TransactionType.INCOME -> CategoryType.INCOME
    TransactionType.EXPENSE -> CategoryType.EXPENSE
    TransactionType.TRANSFER -> CategoryType.TRANSFER
}

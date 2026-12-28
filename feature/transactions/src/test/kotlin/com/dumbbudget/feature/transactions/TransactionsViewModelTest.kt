package com.dumbbudget.feature.transactions

import com.dumbbudget.core.ai.CategorySuggestion
import com.dumbbudget.core.ai.TransactionClassifier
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
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import com.dumbbudget.core.model.UserPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `debounced note classification surfaces AI suggestion only above 70 percent confidence`() = runTest(testDispatcher) {
        val foodCategory = Category("cat-food", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
        val classifier = FakeClassifier { note ->
            when {
                note.contains("tacos", ignoreCase = true) -> CategorySuggestion(categoryIndex = 0, confidence = 0.88f)
                note.contains("duda", ignoreCase = true) -> CategorySuggestion(categoryIndex = 0, confidence = 0.70f)
                else -> null
            }
        }
        val viewModel = createViewModel(
            categories = listOf(foodCategory),
            classifier = classifier,
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        // Rapid typing should debounce and only classify the final value
        viewModel.onNoteChanged("ta")
        viewModel.onNoteChanged("tac")
        viewModel.onNoteChanged("tacos al pastor")
        advanceTimeBy(300L)
        advanceUntilIdle()

        val stateHigh = viewModel.uiState.value as TransactionsUiState.Success
        assertEquals(foodCategory, stateHigh.suggestedCategory)
        assertEquals(1, classifier.calls)

        // Exactly 0.70 confidence must NOT show suggestion (strictly > 70% per DESIGN.md)
        viewModel.onNoteChanged("duda")
        advanceTimeBy(300L)
        advanceUntilIdle()

        val stateLow = viewModel.uiState.value as TransactionsUiState.Success
        assertNull(stateLow.suggestedCategory)

        collectJob.cancel()
    }

    @Test
    fun `saveQuickTransaction persists exact cents and resets draft`() = runTest(testDispatcher) {
        val account = Account("acc-1", "Efectivo", AccountType.CASH, 50_000L)
        val category = Category("cat-1", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
        val txRepo = FakeTxRepository()
        val viewModel = createViewModel(
            accounts = listOf(account),
            categories = listOf(category),
            txRepo = txRepo,
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        var savedCallbackInvoked = false
        viewModel.onAmountChanged("145.50")
        viewModel.onNoteChanged("Desayuno")
        advanceUntilIdle()

        viewModel.saveQuickTransaction(onSaved = { savedCallbackInvoked = true })
        advanceUntilIdle()

        assertTrue(savedCallbackInvoked)
        assertEquals(1, txRepo.recorded.size)
        assertEquals(14_550L, txRepo.recorded.first().amountCents)
        assertEquals("Desayuno", txRepo.recorded.first().note)
        assertEquals(TransactionType.EXPENSE, txRepo.recorded.first().type)

        val stateAfterSave = viewModel.uiState.value as TransactionsUiState.Success
        assertEquals("", stateAfterSave.draft.amountText)
        assertEquals("", stateAfterSave.draft.note)

        // Delete removes transaction
        viewModel.deleteTransaction(txRepo.recorded.first().id)
        advanceUntilIdle()
        assertTrue(txRepo.recorded.isEmpty())

        collectJob.cancel()
    }

    @Test
    fun `invalid amount sets validationError without saving`() = runTest(testDispatcher) {
        val account = Account("acc-1", "Efectivo", AccountType.CASH, 50_000L)
        val category = Category("cat-1", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
        val txRepo = FakeTxRepository()
        val viewModel = createViewModel(
            accounts = listOf(account),
            categories = listOf(category),
            txRepo = txRepo,
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.onAmountChanged("0")
        viewModel.saveQuickTransaction()
        advanceUntilIdle()

        assertTrue(txRepo.recorded.isEmpty())
        val state = viewModel.uiState.value as TransactionsUiState.Success
        assertNotNull(state.draft.validationError)

        collectJob.cancel()
    }

    @Test
    fun `prepareQuickCapture preselects active filter type and matching category`() = runTest(testDispatcher) {
        val expenseCat = Category("cat-exp", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
        val incomeCat = Category("cat-inc", "Salario", CategoryType.INCOME, "payments", true)
        val transferCat = Category("cat-trf", "Transferencia", CategoryType.TRANSFER, "swap_horiz", true)
        val viewModel = createViewModel(
            categories = listOf(expenseCat, incomeCat, transferCat),
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.prepareQuickCapture(TransactionType.INCOME)
        advanceUntilIdle()
        val incomeState = viewModel.uiState.value as TransactionsUiState.Success
        assertEquals(TransactionType.INCOME, incomeState.draft.type)
        assertEquals(incomeCat.id, incomeState.draft.selectedCategoryId)

        viewModel.prepareQuickCapture(TransactionType.TRANSFER)
        advanceUntilIdle()
        val transferState = viewModel.uiState.value as TransactionsUiState.Success
        assertEquals(TransactionType.TRANSFER, transferState.draft.type)
        assertEquals(transferCat.id, transferState.draft.selectedCategoryId)

        viewModel.prepareQuickCapture(null)
        advanceUntilIdle()
        val defaultState = viewModel.uiState.value as TransactionsUiState.Success
        assertEquals(TransactionType.EXPENSE, defaultState.draft.type)
        assertEquals(expenseCat.id, defaultState.draft.selectedCategoryId)

        collectJob.cancel()
    }

    @Test
    fun `saveQuickTransaction with MSI deferral stores installment plan atomically`() = runTest(testDispatcher) {
        val account = Account("acc-1", "Efectivo", AccountType.CASH, 50_000L)
        val card = CreditCard(
            id = "card-1",
            name = "Nu",
            creditLimitCents = 2_000_000L,
            currentBalanceCents = 0L,
            statementBalanceCents = 0L,
            minimumPaymentCents = 0L,
            cutoffDay = 15,
            paymentDueDay = 5,
            annualInterestRateBps = 5500,
        )
        val category = Category("cat-1", "Compras", CategoryType.EXPENSE, "shopping_bag", true)
        val planRepo = FakeInstallmentPlanRepository()
        val viewModel = createViewModel(
            accounts = listOf(account),
            cards = listOf(card),
            categories = listOf(category),
            installmentPlanRepo = planRepo,
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.onAmountChanged("6000")
        viewModel.onNoteChanged("Monitor")
        viewModel.onCreditCardSelected("card-1")
        viewModel.onDeferredInstallmentsToggled(true)
        viewModel.onInstallmentMonthsSelected(6)
        advanceUntilIdle()
        viewModel.saveQuickTransaction()
        advanceUntilIdle()

        assertEquals(1, planRepo.recordedPlans.size)
        val plan = planRepo.recordedPlans.single()
        assertEquals(600_000L, plan.principalCents)
        assertEquals(100_000L, plan.monthlyInstallmentCents)
        assertEquals(6, plan.totalMonths)
        assertTrue(plan.isInterestFree)
        assertEquals("Monitor (6 MSI)", planRepo.recordedTransactions.single().note)

        // Also verify MCI (con intereses) calculates totalPayable > principal
        viewModel.onAmountChanged("12000")
        viewModel.onNoteChanged("Bicicleta")
        viewModel.onCreditCardSelected("card-1")
        viewModel.onDeferredInstallmentsToggled(true)
        viewModel.onInstallmentMonthsSelected(12)
        viewModel.onInstallmentsWithInterestToggled(true)
        viewModel.onInstallmentAnnualRateChanged("24")
        advanceUntilIdle()
        viewModel.saveQuickTransaction()
        advanceUntilIdle()

        assertEquals(2, planRepo.recordedPlans.size)
        val mciPlan = planRepo.recordedPlans.last()
        assertEquals(1_200_000L, mciPlan.principalCents)
        assertTrue(mciPlan.totalPayableCents > mciPlan.principalCents)
        assertEquals(2400, mciPlan.annualInterestRateBps)
        assertEquals("Bicicleta (12 MCI)", planRepo.recordedTransactions.last().note)

        collectJob.cancel()
    }

    @Test
    fun `saveQuickTransaction blocks expense or transfer when source account or card has insufficient funds`() = runTest(testDispatcher) {
        val account = Account("acc-1", "Débito", AccountType.CHECKING, 50_000L) // $500.00
        val card = CreditCard(
            id = "card-1",
            name = "Nu",
            creditLimitCents = 100_000L, // $1,000.00 limit
            currentBalanceCents = 80_000L, // $200.00 available
            statementBalanceCents = 80_000L,
            minimumPaymentCents = 8_000L,
            cutoffDay = 15,
            paymentDueDay = 5,
            annualInterestRateBps = 5500,
        )
        val expenseCat = Category("cat-exp", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
        val transferCat = Category("cat-trf", "Transferencia", CategoryType.TRANSFER, "swap_horiz", true)
        val txRepo = FakeTxRepository()
        val viewModel = createViewModel(
            accounts = listOf(account),
            cards = listOf(card),
            categories = listOf(expenseCat, transferCat),
            txRepo = txRepo,
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        // 1. Debit expense exceeding $500.00 must be blocked
        viewModel.onAmountChanged("600")
        advanceUntilIdle()
        viewModel.saveQuickTransaction()
        advanceUntilIdle()
        assertTrue(txRepo.recorded.isEmpty())
        val afterAccountReject = viewModel.uiState.value as TransactionsUiState.Success
        assertTrue(afterAccountReject.draft.validationError!!.contains("Saldo insuficiente"))

        // 2. Credit card expense exceeding $200.00 available credit must be blocked
        viewModel.onCreditCardSelected("card-1")
        viewModel.onAmountChanged("250")
        advanceUntilIdle()
        viewModel.saveQuickTransaction()
        advanceUntilIdle()
        assertTrue(txRepo.recorded.isEmpty())
        val afterCardReject = viewModel.uiState.value as TransactionsUiState.Success
        assertTrue(afterCardReject.draft.validationError!!.contains("Crédito insuficiente"))

        // 3. Transfer exceeding $500.00 source account balance must be blocked
        viewModel.onTransactionTypeSelected(TransactionType.TRANSFER)
        viewModel.onAmountChanged("700")
        advanceUntilIdle()
        viewModel.saveQuickTransaction()
        advanceUntilIdle()
        assertTrue(txRepo.recorded.isEmpty())
        val afterTransferReject = viewModel.uiState.value as TransactionsUiState.Success
        assertTrue(afterTransferReject.draft.validationError!!.contains("Saldo insuficiente"))

        collectJob.cancel()
    }

    private fun createViewModel(
        accounts: List<Account> = emptyList(),
        cards: List<CreditCard> = emptyList(),
        categories: List<Category> = emptyList(),
        txRepo: FakeTxRepository = FakeTxRepository(),
        installmentPlanRepo: FakeInstallmentPlanRepository = FakeInstallmentPlanRepository(),
        classifier: TransactionClassifier = FakeClassifier { null },
    ): TransactionsViewModel = TransactionsViewModel(
        transactionRepository = txRepo,
        installmentPlanRepository = installmentPlanRepo,
        accountRepository = FakeTxAccountRepository(accounts),
        creditCardRepository = FakeTxCreditCardRepository(cards),
        categoryRepository = FakeTxCategoryRepository(categories),
        userPreferencesRepository = FakeTxPreferencesRepository(),
        transactionClassifier = classifier,
    )
}

private class FakeClassifier(
    private val responder: (String) -> CategorySuggestion?,
) : TransactionClassifier {
    var calls: Int = 0
        private set

    override suspend fun classify(note: String): CategorySuggestion? {
        calls++
        return responder(note)
    }

    override fun releaseSession() = Unit
    override fun close() = Unit
}

private class FakeTxRepository : TransactionRepository {
    val recorded = mutableListOf<Transaction>()
    private val state = MutableStateFlow<List<Transaction>>(emptyList())

    override fun observeAll(): Flow<List<Transaction>> = state
    override suspend fun getById(id: String): Transaction? = recorded.firstOrNull { it.id == id }
    override suspend fun recordTransaction(transaction: Transaction) {
        recorded.removeAll { it.id == transaction.id }
        recorded.add(transaction)
        state.value = recorded.toList()
    }

    override suspend fun deleteTransaction(id: String) {
        recorded.removeAll { it.id == id }
        state.value = recorded.toList()
    }
}

private class FakeTxAccountRepository(initial: List<Account>) : AccountRepository {
    private val state = MutableStateFlow(initial)
    override fun observeActiveAccounts(): Flow<List<Account>> = state
    override suspend fun getById(id: String): Account? = state.value.firstOrNull { it.id == id }
    override suspend fun upsert(account: Account) {
        state.value = state.value.filterNot { it.id == account.id } + account
    }

    override suspend fun archive(id: String) = Unit
}

private class FakeTxCreditCardRepository(
    initial: List<CreditCard> = emptyList(),
) : CreditCardRepository {
    private val state = MutableStateFlow(initial)
    override fun observeActiveCards(): Flow<List<CreditCard>> = state
    override suspend fun getById(id: String): CreditCard? = state.value.firstOrNull { it.id == id }
    override suspend fun upsert(card: CreditCard) = Unit
    override suspend fun archive(id: String) = Unit
}

private class FakeInstallmentPlanRepository : InstallmentPlanRepository {
    val recordedPlans = mutableListOf<InstallmentPlan>()
    val recordedTransactions = mutableListOf<Transaction>()
    private val state = MutableStateFlow<List<InstallmentPlan>>(emptyList())

    override fun observeActive(): Flow<List<InstallmentPlan>> = state
    override fun observeActiveForCard(creditCardId: String): Flow<List<InstallmentPlan>> =
        state.map { list -> list.filter { it.creditCardId == creditCardId } }

    override suspend fun recordInstallmentPurchase(transaction: Transaction, plan: InstallmentPlan) {
        recordedTransactions.add(transaction)
        recordedPlans.add(plan)
        state.value = recordedPlans.toList()
    }

    override suspend fun recordInstallmentPaid(planId: String) = Unit
    override suspend fun archive(planId: String) = Unit
}

private class FakeTxCategoryRepository(initial: List<Category>) : CategoryRepository {
    private val state = MutableStateFlow(initial)
    override fun observeAll(): Flow<List<Category>> = state
    override fun observeByType(type: CategoryType): Flow<List<Category>> =
        state.map { list -> list.filter { it.type == type } }

    override suspend fun getById(id: String): Category? = state.value.firstOrNull { it.id == id }
    override suspend fun upsert(category: Category) = Unit
    override suspend fun seedDefaultCategoriesIfEmpty() = Unit
}

private class FakeTxPreferencesRepository : UserPreferencesRepository {
    override fun observePreferences(): Flow<UserPreferences> = MutableStateFlow(UserPreferences())
    override suspend fun setAmoledPureBlack(enabled: Boolean) = Unit
    override suspend fun setDefaultCurrencyCode(currencyCode: String) = Unit
    override suspend fun setLocalSlmInstalled(installed: Boolean) = Unit
}

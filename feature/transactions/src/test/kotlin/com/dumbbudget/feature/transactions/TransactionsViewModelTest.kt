package com.dumbbudget.feature.transactions

import com.dumbbudget.core.ai.CategorySuggestion
import com.dumbbudget.core.ai.TransactionClassifier
import com.dumbbudget.core.database.repository.AccountRepository
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.TransactionRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.AccountType
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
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

    private fun createViewModel(
        accounts: List<Account> = emptyList(),
        categories: List<Category> = emptyList(),
        txRepo: FakeTxRepository = FakeTxRepository(),
        classifier: TransactionClassifier = FakeClassifier { null },
    ): TransactionsViewModel = TransactionsViewModel(
        transactionRepository = txRepo,
        accountRepository = FakeTxAccountRepository(accounts),
        creditCardRepository = FakeTxCreditCardRepository(),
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

private class FakeTxCreditCardRepository : CreditCardRepository {
    override fun observeActiveCards(): Flow<List<CreditCard>> = MutableStateFlow(emptyList())
    override suspend fun getById(id: String): CreditCard? = null
    override suspend fun upsert(card: CreditCard) = Unit
    override suspend fun archive(id: String) = Unit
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

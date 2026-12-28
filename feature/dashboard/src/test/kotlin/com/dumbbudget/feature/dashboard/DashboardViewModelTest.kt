package com.dumbbudget.feature.dashboard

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
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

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
    fun `creating and archiving accounts updates totalBalanceCents and active count`() = runTest(testDispatcher) {
        val accountRepo = FakeDashboardAccountRepository()
        val viewModel = DashboardViewModel(
            accountRepository = accountRepo,
            creditCardRepository = FakeDashboardCreditCardRepository(),
            transactionRepository = FakeDashboardTransactionRepository(),
            categoryRepository = FakeDashboardCategoryRepository(),
            userPreferencesRepository = FakeDashboardPreferencesRepository(),
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        viewModel.createAccount(
            name = "Efectivo",
            type = AccountType.CASH,
            initialBalanceCents = 150_000L,
            currencyCode = "MXN",
        )
        viewModel.createAccount(
            name = "Ahorro",
            type = AccountType.SAVINGS,
            initialBalanceCents = 350_000L,
            currencyCode = "MXN",
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is DashboardUiState.Success)
        val success = state as DashboardUiState.Success
        assertEquals(2, success.activeAccountsCount)
        assertEquals(500_000L, success.totalBalanceCents)

        viewModel.archiveAccount(success.accounts.first().id)
        advanceUntilIdle()

        val afterArchive = viewModel.uiState.value as DashboardUiState.Success
        assertEquals(1, afterArchive.activeAccountsCount)

        collectJob.cancel()
    }
}

private class FakeDashboardAccountRepository : AccountRepository {
    private val state = MutableStateFlow<List<Account>>(emptyList())

    override fun observeActiveAccounts(): Flow<List<Account>> =
        state.map { list -> list.filter { it.isActive } }

    override suspend fun getById(id: String): Account? = state.value.firstOrNull { it.id == id }

    override suspend fun upsert(account: Account) {
        state.value = state.value.filterNot { it.id == account.id } + account
    }

    override suspend fun archive(id: String) {
        state.value = state.value.map { if (it.id == id) it.copy(isActive = false) else it }
    }
}

private class FakeDashboardCreditCardRepository : CreditCardRepository {
    override fun observeActiveCards(): Flow<List<CreditCard>> = MutableStateFlow(emptyList())
    override suspend fun getById(id: String): CreditCard? = null
    override suspend fun upsert(card: CreditCard) = Unit
    override suspend fun archive(id: String) = Unit
}

private class FakeDashboardTransactionRepository : TransactionRepository {
    override fun observeAll(): Flow<List<Transaction>> = MutableStateFlow(emptyList())
    override suspend fun getById(id: String): Transaction? = null
    override suspend fun recordTransaction(transaction: Transaction) = Unit
    override suspend fun deleteTransaction(id: String) = Unit
}

private class FakeDashboardCategoryRepository : CategoryRepository {
    override fun observeAll(): Flow<List<Category>> = MutableStateFlow(emptyList())
    override fun observeByType(type: CategoryType): Flow<List<Category>> = MutableStateFlow(emptyList())
    override suspend fun getById(id: String): Category? = null
    override suspend fun upsert(category: Category) = Unit
    override suspend fun seedDefaultCategoriesIfEmpty() = Unit
}

private class FakeDashboardPreferencesRepository : UserPreferencesRepository {
    override fun observePreferences(): Flow<UserPreferences> = MutableStateFlow(UserPreferences())
    override suspend fun setAmoledPureBlack(enabled: Boolean) = Unit
    override suspend fun setDefaultCurrencyCode(currencyCode: String) = Unit
    override suspend fun setLocalSlmInstalled(installed: Boolean) = Unit
}

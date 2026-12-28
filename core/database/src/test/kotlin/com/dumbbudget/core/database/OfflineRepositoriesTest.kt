package com.dumbbudget.core.database

import com.dumbbudget.core.database.dao.AccountDao
import com.dumbbudget.core.database.dao.CategoryDao
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.dao.TransactionDao
import com.dumbbudget.core.database.dao.UserPreferencesDao
import com.dumbbudget.core.database.entity.AccountEntity
import com.dumbbudget.core.database.entity.CategoryEntity
import com.dumbbudget.core.database.entity.CreditCardEntity
import com.dumbbudget.core.database.entity.TransactionEntity
import com.dumbbudget.core.database.entity.UserPreferencesEntity
import com.dumbbudget.core.database.repository.DatabaseTransactionRunner
import com.dumbbudget.core.database.repository.OfflineCategoryRepository
import com.dumbbudget.core.database.repository.OfflineTransactionRepository
import com.dumbbudget.core.database.repository.OfflineUserPreferencesRepository
import com.dumbbudget.core.database.seed.DefaultCategoriesSeed
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class OfflineRepositoriesTest {

    @Test
    fun `seedDefaultCategoriesIfEmpty populates defaults once and is idempotent`() = runTest {
        val fakeCategoryDao = FakeCategoryDao()
        val repository = OfflineCategoryRepository(fakeCategoryDao)

        repository.seedDefaultCategoriesIfEmpty()
        val firstPass = repository.observeAll().first()
        assertEquals(DefaultCategoriesSeed.categories.size, firstPass.size)
        assertEquals(1, fakeCategoryDao.upsertAllCalls)

        // Second call must be a no-op because table is no longer empty
        repository.seedDefaultCategoriesIfEmpty()
        assertEquals(1, fakeCategoryDao.upsertAllCalls)

        val expenseCategories = repository.observeByType(CategoryType.EXPENSE).first()
        assertTrue(expenseCategories.isNotEmpty())
        assertTrue(expenseCategories.all { it.type == CategoryType.EXPENSE })
    }

    @Test
    fun `recordTransaction and deleteTransaction update account and credit card balances atomically`() = runTest {
        val accountDao = FakeAccountDao(
            initial = listOf(
                AccountEntity(
                    id = "acc-1",
                    name = "Débito",
                    type = "CHECKING",
                    balanceCents = 100_000L,
                ),
            ),
        )
        val cardDao = FakeCreditCardDao(
            initial = listOf(
                CreditCardEntity(
                    id = "card-1",
                    name = "Oro",
                    creditLimitCents = 500_000L,
                    currentBalanceCents = 40_000L,
                    statementBalanceCents = 40_000L,
                    minimumPaymentCents = 5_000L,
                    cutoffDay = 15,
                    paymentDueDay = 5,
                    annualInterestRateBps = 5500,
                ),
            ),
        )
        val txDao = FakeTransactionDao()
        val runner = object : DatabaseTransactionRunner {
            override suspend fun <R> runInTransaction(block: suspend () -> R): R = block()
        }
        val repo = OfflineTransactionRepository(txDao, accountDao, cardDao, runner)

        // 1. Cash expense reduces account balance
        val cashExpense = Transaction(
            id = "tx-cash",
            accountId = "acc-1",
            categoryId = DefaultCategoriesSeed.categories.first().id,
            amountCents = 15_000L,
            type = TransactionType.EXPENSE,
            note = "Comida",
            occurredAt = Instant.ofEpochMilli(1_760_000_000_000L),
        )
        repo.recordTransaction(cashExpense)
        assertEquals(85_000L, accountDao.getById("acc-1")!!.balanceCents)

        // 2. Credit card expense increases card debt without touching cash account
        val cardExpense = Transaction(
            id = "tx-card",
            accountId = "acc-1",
            categoryId = DefaultCategoriesSeed.categories.first().id,
            amountCents = 25_000L,
            type = TransactionType.EXPENSE,
            note = "Supermercado",
            occurredAt = Instant.ofEpochMilli(1_760_000_001_000L),
            creditCardId = "card-1",
        )
        repo.recordTransaction(cardExpense)
        assertEquals(85_000L, accountDao.getById("acc-1")!!.balanceCents)
        assertEquals(65_000L, cardDao.getById("card-1")!!.currentBalanceCents)

        // 3. Transfer to pay credit card decreases cash account, current balance, statement balance, and minimum payment
        val cardPayment = Transaction(
            id = "tx-pay",
            accountId = "acc-1",
            categoryId = "00000000-0000-4000-8000-000000000201",
            amountCents = 30_000L,
            type = TransactionType.TRANSFER,
            note = "Pago TDC",
            occurredAt = Instant.ofEpochMilli(1_760_000_002_000L),
            creditCardId = "card-1",
        )
        repo.recordTransaction(cardPayment)
        assertEquals(55_000L, accountDao.getById("acc-1")!!.balanceCents)
        val paidCard = cardDao.getById("card-1")!!
        assertEquals(35_000L, paidCard.currentBalanceCents)
        assertEquals(10_000L, paidCard.statementBalanceCents)
        assertEquals(0L, paidCard.minimumPaymentCents)

        // 4. Updating cashExpense from 15_000 to 20_000 adjusts delta (-5_000) cleanly
        repo.recordTransaction(cashExpense.copy(amountCents = 20_000L))
        assertEquals(50_000L, accountDao.getById("acc-1")!!.balanceCents)

        // 5. Deleting cashExpense refunds 20_000 back to account
        repo.deleteTransaction("tx-cash")
        assertEquals(70_000L, accountDao.getById("acc-1")!!.balanceCents)

        // 6. Income increases account balance
        repo.recordTransaction(
            Transaction(
                id = "tx-inc",
                accountId = "acc-1",
                categoryId = "00000000-0000-4000-8000-000000000101",
                amountCents = 50_000L,
                type = TransactionType.INCOME,
                note = "Nómina",
                occurredAt = Instant.ofEpochMilli(1_760_000_003_000L),
            ),
        )
        assertEquals(120_000L, accountDao.getById("acc-1")!!.balanceCents)
    }

    @Test
    fun `userPreferencesRepository persists AMOLED, currency, and SLM flags`() = runTest {
        val dao = FakeUserPreferencesDao()
        val repo = OfflineUserPreferencesRepository(dao)

        val initial = repo.observePreferences().first()
        assertFalse(initial.amoledPureBlackEnabled)
        assertEquals("MXN", initial.defaultCurrencyCode)
        assertFalse(initial.isLocalSlmInstalled)

        repo.setAmoledPureBlack(true)
        repo.setDefaultCurrencyCode("usd")
        repo.setLocalSlmInstalled(true)

        val updated = repo.observePreferences().first()
        assertTrue(updated.amoledPureBlackEnabled)
        assertEquals("USD", updated.defaultCurrencyCode)
        assertTrue(updated.isLocalSlmInstalled)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `userPreferencesRepository rejects non-ISO currency code`() = runTest {
        val repo = OfflineUserPreferencesRepository(FakeUserPreferencesDao())
        repo.setDefaultCurrencyCode("US")
    }
}

private class FakeAccountDao(initial: List<AccountEntity>) : AccountDao {
    private val state = MutableStateFlow(initial.associateBy { it.id })

    override fun observeActiveAccounts(): Flow<List<AccountEntity>> =
        state.map { map -> map.values.filter { it.isActive } }

    override suspend fun getById(id: String): AccountEntity? = state.value[id]

    override suspend fun upsert(account: AccountEntity) {
        state.value = state.value + (account.id to account)
    }

    override suspend fun adjustBalance(id: String, deltaCents: Long) {
        val current = state.value[id] ?: return
        state.value = state.value + (id to current.copy(balanceCents = current.balanceCents + deltaCents))
    }

    override suspend fun archive(id: String) {
        val current = state.value[id] ?: return
        state.value = state.value + (id to current.copy(isActive = false))
    }
}

private class FakeCreditCardDao(initial: List<CreditCardEntity>) : CreditCardDao {
    private val state = MutableStateFlow(initial.associateBy { it.id })

    override fun observeActiveCards(): Flow<List<CreditCardEntity>> =
        state.map { map -> map.values.filter { it.isActive } }

    override suspend fun getById(id: String): CreditCardEntity? = state.value[id]

    override suspend fun upsert(card: CreditCardEntity) {
        state.value = state.value + (card.id to card)
    }

    override suspend fun adjustCurrentBalance(id: String, deltaCents: Long) {
        val current = state.value[id] ?: return
        val next = (current.currentBalanceCents + deltaCents).coerceAtLeast(0L)
        state.value = state.value + (id to current.copy(currentBalanceCents = next))
    }

    override suspend fun adjustBalances(
        id: String,
        currentDeltaCents: Long,
        statementDeltaCents: Long,
        minimumDeltaCents: Long,
    ) {
        val current = state.value[id] ?: return
        val nextCurrent = (current.currentBalanceCents + currentDeltaCents).coerceAtLeast(0L)
        val nextStatement = (current.statementBalanceCents + statementDeltaCents).coerceAtLeast(0L)
        val nextMinimum = (current.minimumPaymentCents + minimumDeltaCents)
            .coerceIn(0L, nextStatement)
        state.value = state.value + (
            id to current.copy(
                currentBalanceCents = nextCurrent,
                statementBalanceCents = nextStatement,
                minimumPaymentCents = nextMinimum,
            )
            )
    }

    override suspend fun archive(id: String) {
        val current = state.value[id] ?: return
        state.value = state.value + (id to current.copy(isActive = false))
    }
}

private class FakeCategoryDao : CategoryDao {
    private val state = MutableStateFlow<Map<String, CategoryEntity>>(emptyMap())
    var upsertAllCalls: Int = 0
        private set

    override fun observeAll(): Flow<List<CategoryEntity>> =
        state.map { it.values.sortedBy { c -> c.name } }

    override fun observeByType(type: String): Flow<List<CategoryEntity>> =
        state.map { it.values.filter { c -> c.type == type }.sortedBy { c -> c.name } }

    override suspend fun getById(id: String): CategoryEntity? = state.value[id]

    override suspend fun count(): Int = state.value.size

    override suspend fun upsertAll(categories: List<CategoryEntity>) {
        upsertAllCalls++
        state.value = state.value + categories.associateBy { it.id }
    }

    override suspend fun upsert(category: CategoryEntity) {
        state.value = state.value + (category.id to category)
    }
}

private class FakeTransactionDao : TransactionDao {
    private val state = MutableStateFlow<Map<String, TransactionEntity>>(emptyMap())

    override fun observeAll(): Flow<List<TransactionEntity>> =
        state.map { it.values.sortedByDescending { tx -> tx.occurredAt } }

    override suspend fun getById(id: String): TransactionEntity? = state.value[id]

    override suspend fun upsert(transaction: TransactionEntity) {
        state.value = state.value + (transaction.id to transaction)
    }

    override suspend fun deleteById(id: String) {
        state.value = state.value - id
    }
}

private class FakeUserPreferencesDao : UserPreferencesDao {
    private val state = MutableStateFlow<UserPreferencesEntity?>(null)

    override fun observe(id: String): Flow<UserPreferencesEntity?> = state

    override suspend fun get(id: String): UserPreferencesEntity? = state.value

    override suspend fun upsert(preferences: UserPreferencesEntity) {
        state.value = preferences
    }
}

package com.dumbbudget.feature.cards

import com.dumbbudget.core.ai.DebtRecommendationJsonContract
import com.dumbbudget.core.ai.DebtStrategyNarrator
import com.dumbbudget.core.ai.NarratedDebtRecommendation
import com.dumbbudget.core.database.repository.AccountRepository
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.InstallmentPlanRepository
import com.dumbbudget.core.database.repository.RecurringPaymentRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.DebtPaymentPlan
import com.dumbbudget.core.model.DebtStrategyType
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.RecurringPayment
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.UserPreferences
import com.dumbbudget.feature.cards.domain.CalculateDebtStrategyUseCase
import java.time.LocalDate
import java.time.YearMonth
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CardsViewModelTest {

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
    fun `saveCard creates, edits, archives and validates billing days`() = runTest(testDispatcher) {
        val cardRepo = FakeCardsRepository()
        val prefsRepo = FakeCardsPreferencesRepository()
        val viewModel = CardsViewModel(
            creditCardRepository = cardRepo,
            recurringPaymentRepository = FakeRecurringPaymentRepository(),
            installmentPlanRepository = FakeCardsInstallmentPlanRepository(),
            accountRepository = FakeCardsAccountRepository(),
            categoryRepository = FakeCardsCategoryRepository(),
            userPreferencesRepository = prefsRepo,
            calculateDebtStrategyUseCase = CalculateDebtStrategyUseCase(),
            debtStrategyNarrator = FakeDebtStrategyNarrator(),
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }

        // Invalid cutoffDay (32) must be ignored
        viewModel.saveCard(
            existingCardId = null,
            name = "Invalid",
            creditLimitCents = 100_000L,
            currentBalanceCents = 10_000L,
            statementBalanceCents = 10_000L,
            minimumPaymentCents = 1_000L,
            cutoffDay = 32,
            paymentDueDay = 5,
            annualInterestRateBps = 5000,
        )
        advanceUntilIdle()
        assertEquals(0, (viewModel.uiState.value as CardsUiState.Success).cards.size)

        // Valid creation
        viewModel.saveCard(
            existingCardId = null,
            name = "Banamex Oro",
            creditLimitCents = 2_000_000L,
            currentBalanceCents = 450_000L,
            statementBalanceCents = 450_000L,
            minimumPaymentCents = 45_000L,
            cutoffDay = 15,
            paymentDueDay = 5,
            annualInterestRateBps = 6200,
        )
        advanceUntilIdle()

        val afterCreate = viewModel.uiState.value as CardsUiState.Success
        assertEquals(1, afterCreate.cards.size)
        assertEquals(450_000L, afterCreate.totalDebtCents)
        assertEquals(2_000_000L, afterCreate.totalLimitCents)

        // Edit existing card
        val createdId = afterCreate.cards.first().id
        viewModel.saveCard(
            existingCardId = createdId,
            name = "Banamex Oro Editada",
            creditLimitCents = 2_500_000L,
            currentBalanceCents = 400_000L,
            statementBalanceCents = 400_000L,
            minimumPaymentCents = 40_000L,
            cutoffDay = 16,
            paymentDueDay = 6,
            annualInterestRateBps = 5900,
        )
        advanceUntilIdle()

        val afterEdit = viewModel.uiState.value as CardsUiState.Success
        assertEquals(1, afterEdit.cards.size)
        assertEquals("Banamex Oro Editada", afterEdit.cards.first().name)
        assertEquals(400_000L, afterEdit.totalDebtCents)

        // Archive removes from active list
        viewModel.archiveCard(createdId)
        advanceUntilIdle()
        assertEquals(0, (viewModel.uiState.value as CardsUiState.Success).cards.size)

        collectJob.cancel()
    }

    @Test
    fun `live simulator updates deterministic plan on budget and strategy changes and reflects SLM flag`() = runTest(testDispatcher) {
        val highApr = CreditCard(
            id = "card-high",
            name = "Alta Tasa",
            creditLimitCents = 1_000_000L,
            currentBalanceCents = 500_000L,
            statementBalanceCents = 500_000L,
            minimumPaymentCents = 50_000L,
            cutoffDay = 10,
            paymentDueDay = 25,
            annualInterestRateBps = 6800,
        )
        val lowBal = CreditCard(
            id = "card-small",
            name = "Saldo Chico",
            creditLimitCents = 1_000_000L,
            currentBalanceCents = 120_000L,
            statementBalanceCents = 120_000L,
            minimumPaymentCents = 20_000L,
            cutoffDay = 10,
            paymentDueDay = 25,
            annualInterestRateBps = 3000,
        )
        val prefsRepo = FakeCardsPreferencesRepository()
        val viewModel = CardsViewModel(
            creditCardRepository = FakeCardsRepository(listOf(highApr, lowBal)),
            recurringPaymentRepository = FakeRecurringPaymentRepository(),
            installmentPlanRepository = FakeCardsInstallmentPlanRepository(),
            accountRepository = FakeCardsAccountRepository(),
            categoryRepository = FakeCardsCategoryRepository(),
            userPreferencesRepository = prefsRepo,
            calculateDebtStrategyUseCase = CalculateDebtStrategyUseCase(),
            debtStrategyNarrator = FakeDebtStrategyNarrator(),
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        val initial = viewModel.uiState.value as CardsUiState.Success
        assertNull(initial.simulatedPlan)
        assertFalse(initial.isLocalSlmAvailable)

        // Enter budget -> instant Avalanche plan
        viewModel.onSimulationBudgetChanged("3000")
        advanceUntilIdle()
        val avalanchePlan = (viewModel.uiState.value as CardsUiState.Success).simulatedPlan
        assertNotNull(avalanchePlan)
        assertEquals(DebtStrategyType.AVALANCHE, avalanchePlan!!.strategy)
        assertEquals("card-high", avalanchePlan.allocations.first().cardId)
        assertEquals(300_000L, avalanchePlan.totalAllocatedCents)

        // Switch strategy -> Snowball prioritizes lowBal
        viewModel.onStrategySelected(DebtStrategyType.SNOWBALL)
        advanceUntilIdle()
        val snowballPlan = (viewModel.uiState.value as CardsUiState.Success).simulatedPlan
        assertNotNull(snowballPlan)
        assertEquals(DebtStrategyType.SNOWBALL, snowballPlan!!.strategy)
        assertEquals("card-small", snowballPlan.allocations.first().cardId)

        // Toggle local SLM installed -> button becomes visible and triggers local AI narration
        prefsRepo.setLocalSlmInstalled(true)
        advanceUntilIdle()
        assertTrue((viewModel.uiState.value as CardsUiState.Success).isLocalSlmAvailable)

        viewModel.optimizeWithLocalAi()
        advanceUntilIdle()
        val withAi = viewModel.uiState.value as CardsUiState.Success
        assertNotNull(withAi.aiRecommendation)
        assertTrue(withAi.aiRecommendation!!.usedLocalSlm)

        collectJob.cancel()
    }

    @Test
    fun `recurring payments and installment plans aggregate monthly commitments and update progress`() = runTest(testDispatcher) {
        val recurringRepo = FakeRecurringPaymentRepository()
        val plan = InstallmentPlan(
            id = "plan-1",
            creditCardId = "card-1",
            transactionId = "tx-1",
            description = "Laptop",
            principalCents = 1_200_000L,
            totalPayableCents = 1_200_000L,
            firstInstallmentCents = 100_000L,
            monthlyInstallmentCents = 100_000L,
            totalMonths = 12,
            paidMonths = 0,
            annualInterestRateBps = 0,
            startYearMonth = "2026-04",
        )
        val planRepo = FakeCardsInstallmentPlanRepository(listOf(plan))
        val viewModel = CardsViewModel(
            creditCardRepository = FakeCardsRepository(),
            recurringPaymentRepository = recurringRepo,
            installmentPlanRepository = planRepo,
            accountRepository = FakeCardsAccountRepository(),
            categoryRepository = FakeCardsCategoryRepository(),
            userPreferencesRepository = FakeCardsPreferencesRepository(),
            calculateDebtStrategyUseCase = CalculateDebtStrategyUseCase(),
            debtStrategyNarrator = FakeDebtStrategyNarrator(),
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        viewModel.saveRecurringPayment(
            existingId = null,
            name = "Netflix",
            amountCents = 21_900L,
            categoryId = "cat-subs",
            accountId = "acc-1",
            creditCardId = "card-1",
            billingDay = 15,
            applyThisMonthNow = true,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.value as CardsUiState.Success
        assertEquals(1, state.recurringPayments.size)
        assertEquals(21_900L, state.monthlyRecurringTotalCents)
        assertEquals(100_000L, state.monthlyInstallmentsTotalCents)
        assertEquals(YearMonth.now().toString(), state.recurringPayments.single().lastProcessedYearMonth)

        viewModel.markInstallmentMonthPaid("plan-1")
        advanceUntilIdle()
        assertEquals(1, (viewModel.uiState.value as CardsUiState.Success).installmentPlans.single().paidMonths)

        collectJob.cancel()
    }
}

private class FakeRecurringPaymentRepository : RecurringPaymentRepository {
    private val state = MutableStateFlow<List<RecurringPayment>>(emptyList())

    override fun observeActive(): Flow<List<RecurringPayment>> =
        state.map { list -> list.filter { it.isActive } }

    override suspend fun upsert(payment: RecurringPayment) {
        state.value = state.value.filterNot { it.id == payment.id } + payment
    }

    override suspend fun archive(id: String) {
        state.value = state.value.map { if (it.id == id) it.copy(isActive = false) else it }
    }

    override suspend fun processDuePaymentsForMonth(referenceDate: LocalDate): Int = 0

    override suspend fun applyPaymentNowForMonth(paymentId: String, referenceDate: LocalDate): Boolean {
        val ym = YearMonth.from(referenceDate).toString()
        state.value = state.value.map {
            if (it.id == paymentId) it.copy(lastProcessedYearMonth = ym) else it
        }
        return true
    }
}

private class FakeCardsInstallmentPlanRepository(
    initial: List<InstallmentPlan> = emptyList(),
) : InstallmentPlanRepository {
    private val state = MutableStateFlow(initial)

    override fun observeActive(): Flow<List<InstallmentPlan>> =
        state.map { list -> list.filter { it.isActive } }

    override fun observeActiveForCard(creditCardId: String): Flow<List<InstallmentPlan>> =
        state.map { list -> list.filter { it.isActive && it.creditCardId == creditCardId } }

    override suspend fun recordInstallmentPurchase(transaction: Transaction, plan: InstallmentPlan) {
        state.value = state.value + plan
    }

    override suspend fun recordInstallmentPaid(planId: String) {
        state.value = state.value.map { plan ->
            if (plan.id == planId) {
                val next = (plan.paidMonths + 1).coerceAtMost(plan.totalMonths)
                plan.copy(paidMonths = next, isActive = next < plan.totalMonths)
            } else {
                plan
            }
        }
    }

    override suspend fun archive(planId: String) {
        state.value = state.value.map { if (it.id == planId) it.copy(isActive = false) else it }
    }
}

private class FakeCardsAccountRepository : AccountRepository {
    override fun observeActiveAccounts(): Flow<List<Account>> = MutableStateFlow(emptyList())
    override suspend fun getById(id: String): Account? = null
    override suspend fun upsert(account: Account) = Unit
    override suspend fun archive(id: String) = Unit
}

private class FakeCardsCategoryRepository : CategoryRepository {
    override fun observeAll(): Flow<List<Category>> = MutableStateFlow(emptyList())
    override fun observeByType(type: CategoryType): Flow<List<Category>> = MutableStateFlow(emptyList())
    override suspend fun getById(id: String): Category? = null
    override suspend fun upsert(category: Category) = Unit
    override suspend fun seedDefaultCategoriesIfEmpty() = Unit
}

private class FakeDebtStrategyNarrator : DebtStrategyNarrator {
    override suspend fun narrate(
        plan: DebtPaymentPlan,
        currencyCode: String,
    ): NarratedDebtRecommendation {
        val payload = DebtRecommendationJsonContract.fromDeterministicPlan(plan)
        return NarratedDebtRecommendation(
            payload = payload,
            verifiedJson = DebtRecommendationJsonContract.serializePayload(payload),
            usedLocalSlm = true,
        )
    }

    override fun buildAnonymizedPrompt(plan: DebtPaymentPlan): String = plan.summary
}

private class FakeCardsRepository(initial: List<CreditCard> = emptyList()) : CreditCardRepository {
    private val state = MutableStateFlow(initial)

    override fun observeActiveCards(): Flow<List<CreditCard>> =
        state.map { list -> list.filter { it.isActive } }

    override suspend fun getById(id: String): CreditCard? = state.value.firstOrNull { it.id == id }

    override suspend fun upsert(card: CreditCard) {
        state.value = state.value.filterNot { it.id == card.id } + card
    }

    override suspend fun archive(id: String) {
        state.value = state.value.map { if (it.id == id) it.copy(isActive = false) else it }
    }
}

private class FakeCardsPreferencesRepository : UserPreferencesRepository {
    private val state = MutableStateFlow(UserPreferences())
    override fun observePreferences(): Flow<UserPreferences> = state
    override suspend fun setAmoledPureBlack(enabled: Boolean) {
        state.value = state.value.copy(amoledPureBlackEnabled = enabled)
    }

    override suspend fun setDefaultCurrencyCode(currencyCode: String) {
        state.value = state.value.copy(defaultCurrencyCode = currencyCode)
    }

    override suspend fun setLocalSlmInstalled(installed: Boolean) {
        state.value = state.value.copy(isLocalSlmInstalled = installed)
    }
}

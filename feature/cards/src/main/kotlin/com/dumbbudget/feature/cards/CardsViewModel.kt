package com.dumbbudget.feature.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.ai.DebtStrategyNarrator
import com.dumbbudget.core.ai.NarratedDebtRecommendation
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.database.repository.AccountRepository
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.InstallmentPlanRepository
import com.dumbbudget.core.database.repository.RecurringPaymentRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.DebtStrategyType
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.RecurringPayment
import com.dumbbudget.core.model.UserPreferences
import com.dumbbudget.feature.cards.domain.CalculateDebtStrategyUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class CardsViewModel @Inject constructor(
    private val creditCardRepository: CreditCardRepository,
    private val recurringPaymentRepository: RecurringPaymentRepository,
    private val installmentPlanRepository: InstallmentPlanRepository,
    accountRepository: AccountRepository,
    categoryRepository: CategoryRepository,
    userPreferencesRepository: UserPreferencesRepository,
    private val calculateDebtStrategyUseCase: CalculateDebtStrategyUseCase,
    private val debtStrategyNarrator: DebtStrategyNarrator,
) : ViewModel() {

    private val selectedStrategy = MutableStateFlow(DebtStrategyType.AVALANCHE)
    private val simulationBudgetText = MutableStateFlow("")
    private val aiRecommendation = MutableStateFlow<NarratedDebtRecommendation?>(null)
    private val isGeneratingAiRecommendation = MutableStateFlow(false)

    private val portfolioStream = combine(
        creditCardRepository.observeActiveCards(),
        recurringPaymentRepository.observeActive(),
        installmentPlanRepository.observeActive(),
        accountRepository.observeActiveAccounts(),
        categoryRepository.observeAll(),
    ) { cards, recurring, installments, accounts, categories ->
        CardsPortfolioSnapshot(
            cards = cards,
            recurringPayments = recurring,
            installmentPlans = installments,
            accounts = accounts,
            categories = categories,
        )
    }

    private val simulationStream = combine(
        selectedStrategy,
        simulationBudgetText,
        userPreferencesRepository.observePreferences(),
        aiRecommendation,
        isGeneratingAiRecommendation,
    ) { strategy, budgetText, prefs, recommendation, generating ->
        CardsSimulationSnapshot(
            strategy = strategy,
            budgetText = budgetText,
            prefs = prefs,
            recommendation = recommendation,
            generating = generating,
        )
    }

    val uiState: StateFlow<CardsUiState> = combine(
        portfolioStream,
        simulationStream,
    ) { portfolio, sim ->
        val parsedBudgetCents = MoneyFormatter.parseAmountToCents(sim.budgetText)
        val plan = parsedBudgetCents?.let { budget ->
            calculateDebtStrategyUseCase(
                cards = portfolio.cards,
                availableBudgetCents = budget,
                strategy = sim.strategy,
            )
        }
        CardsUiState.Success(
            cards = portfolio.cards,
            recurringPayments = portfolio.recurringPayments,
            monthlyRecurringTotalCents = portfolio.recurringPayments.sumOf { it.amountCents },
            installmentPlans = portfolio.installmentPlans,
            monthlyInstallmentsTotalCents = portfolio.installmentPlans.sumOf { it.monthlyInstallmentCents },
            accounts = portfolio.accounts,
            categories = portfolio.categories,
            accountsById = portfolio.accounts.associateBy { it.id },
            cardsById = portfolio.cards.associateBy { it.id },
            categoriesById = portfolio.categories.associateBy { it.id },
            currencyCode = sim.prefs.defaultCurrencyCode,
            totalDebtCents = portfolio.cards.sumOf { it.currentBalanceCents },
            totalStatementCents = portfolio.cards.sumOf { it.statementBalanceCents },
            totalLimitCents = portfolio.cards.sumOf { it.creditLimitCents },
            selectedStrategy = sim.strategy,
            simulationBudgetText = sim.budgetText,
            simulatedPlan = plan,
            isLocalSlmAvailable = sim.prefs.isLocalSlmInstalled,
            aiRecommendation = sim.recommendation,
            isGeneratingAiRecommendation = sim.generating,
        ) as CardsUiState
    }
        .catch { emit(CardsUiState.Error(it)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = CardsUiState.Loading,
        )

    fun saveCard(
        existingCardId: String?,
        name: String,
        creditLimitCents: Long,
        currentBalanceCents: Long,
        statementBalanceCents: Long,
        minimumPaymentCents: Long,
        cutoffDay: Int,
        paymentDueDay: Int,
        annualInterestRateBps: Int,
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return
        if (cutoffDay !in 1..31 || paymentDueDay !in 1..31) return
        if (creditLimitCents < 0L || currentBalanceCents < 0L || statementBalanceCents < 0L || minimumPaymentCents < 0L) return
        if (annualInterestRateBps < 0) return

        viewModelScope.launch {
            creditCardRepository.upsert(
                CreditCard(
                    id = existingCardId ?: UUID.randomUUID().toString(),
                    name = trimmedName,
                    creditLimitCents = creditLimitCents,
                    currentBalanceCents = currentBalanceCents,
                    statementBalanceCents = statementBalanceCents,
                    minimumPaymentCents = minimumPaymentCents,
                    cutoffDay = cutoffDay,
                    paymentDueDay = paymentDueDay,
                    annualInterestRateBps = annualInterestRateBps,
                    isActive = true,
                ),
            )
        }
    }

    fun archiveCard(cardId: String) {
        viewModelScope.launch {
            creditCardRepository.archive(cardId)
        }
    }

    fun saveRecurringPayment(
        existingId: String?,
        name: String,
        amountCents: Long,
        categoryId: String,
        accountId: String,
        creditCardId: String?,
        billingDay: Int,
        applyThisMonthNow: Boolean,
    ) {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || amountCents <= 0L || billingDay !in 1..31) return
        if (creditCardId == null && accountId.isBlank()) return

        val existingProcessedYm = (uiState.value as? CardsUiState.Success)
            ?.recurringPayments
            ?.firstOrNull { it.id == existingId }
            ?.lastProcessedYearMonth

        val resolvedAccountId = accountId.ifBlank {
            (uiState.value as? CardsUiState.Success)?.accounts?.firstOrNull()?.id
                ?: CARD_DOMICILED_FALLBACK_ACCOUNT_ID
        }

        val id = existingId ?: UUID.randomUUID().toString()

        viewModelScope.launch {
            recurringPaymentRepository.upsert(
                RecurringPayment(
                    id = id,
                    name = trimmedName,
                    amountCents = amountCents,
                    categoryId = categoryId,
                    accountId = resolvedAccountId,
                    creditCardId = creditCardId,
                    billingDay = billingDay,
                    lastProcessedYearMonth = existingProcessedYm,
                    isActive = true,
                ),
            )
            if (applyThisMonthNow) {
                recurringPaymentRepository.applyPaymentNowForMonth(id)
            }
        }
    }

    fun applyRecurringPaymentNow(paymentId: String) {
        viewModelScope.launch {
            recurringPaymentRepository.applyPaymentNowForMonth(paymentId)
        }
    }

    fun archiveRecurringPayment(paymentId: String) {
        viewModelScope.launch {
            recurringPaymentRepository.archive(paymentId)
        }
    }

    fun markInstallmentMonthPaid(planId: String) {
        viewModelScope.launch {
            installmentPlanRepository.recordInstallmentPaid(planId)
        }
    }

    fun archiveInstallmentPlan(planId: String) {
        viewModelScope.launch {
            installmentPlanRepository.archive(planId)
        }
    }

    fun onStrategySelected(strategy: DebtStrategyType) {
        selectedStrategy.value = strategy
        aiRecommendation.value = null
    }

    fun onSimulationBudgetChanged(rawText: String) {
        simulationBudgetText.value = rawText
        aiRecommendation.value = null
    }

    fun optimizeWithLocalAi() {
        val current = uiState.value as? CardsUiState.Success ?: return
        val plan = current.simulatedPlan ?: return
        if (!current.isLocalSlmAvailable) return

        viewModelScope.launch {
            isGeneratingAiRecommendation.value = true
            try {
                aiRecommendation.value = debtStrategyNarrator.narrate(
                    plan = plan,
                    currencyCode = current.currencyCode,
                )
            } finally {
                isGeneratingAiRecommendation.value = false
            }
        }
    }

    fun resetSimulation() {
        simulationBudgetText.value = ""
        aiRecommendation.value = null
    }

    private companion object {
        const val CARD_DOMICILED_FALLBACK_ACCOUNT_ID = "domiciled-card-account"
    }
}

private data class CardsPortfolioSnapshot(
    val cards: List<CreditCard>,
    val recurringPayments: List<RecurringPayment>,
    val installmentPlans: List<InstallmentPlan>,
    val accounts: List<Account>,
    val categories: List<Category>,
)

private data class CardsSimulationSnapshot(
    val strategy: DebtStrategyType,
    val budgetText: String,
    val prefs: UserPreferences,
    val recommendation: NarratedDebtRecommendation?,
    val generating: Boolean,
)

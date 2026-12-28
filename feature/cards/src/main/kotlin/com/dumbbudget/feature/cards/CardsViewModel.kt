package com.dumbbudget.feature.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.DebtStrategyType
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
    userPreferencesRepository: UserPreferencesRepository,
    private val calculateDebtStrategyUseCase: CalculateDebtStrategyUseCase,
) : ViewModel() {

    private val selectedStrategy = MutableStateFlow(DebtStrategyType.AVALANCHE)
    private val simulationBudgetText = MutableStateFlow("")

    val uiState: StateFlow<CardsUiState> = combine(
        creditCardRepository.observeActiveCards(),
        selectedStrategy,
        simulationBudgetText,
        userPreferencesRepository.observePreferences(),
    ) { cards, strategy, budgetText, prefs ->
        val parsedBudgetCents = MoneyFormatter.parseAmountToCents(budgetText)
        val plan = parsedBudgetCents?.let { budget ->
            calculateDebtStrategyUseCase(
                cards = cards,
                availableBudgetCents = budget,
                strategy = strategy,
            )
        }
        CardsUiState.Success(
            cards = cards,
            currencyCode = prefs.defaultCurrencyCode,
            totalDebtCents = cards.sumOf { it.currentBalanceCents },
            totalStatementCents = cards.sumOf { it.statementBalanceCents },
            totalLimitCents = cards.sumOf { it.creditLimitCents },
            selectedStrategy = strategy,
            simulationBudgetText = budgetText,
            simulatedPlan = plan,
            isLocalSlmAvailable = prefs.isLocalSlmInstalled,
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

    fun onStrategySelected(strategy: DebtStrategyType) {
        selectedStrategy.value = strategy
    }

    fun onSimulationBudgetChanged(rawText: String) {
        simulationBudgetText.value = rawText
    }

    fun resetSimulation() {
        simulationBudgetText.value = ""
    }
}

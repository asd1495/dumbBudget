package com.dumbbudget.feature.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.DebtStrategyType
import com.dumbbudget.feature.cards.domain.CalculateDebtStrategyUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class CardsViewModel @Inject constructor(
    creditCardRepository: CreditCardRepository,
    userPreferencesRepository: UserPreferencesRepository,
    private val calculateDebtStrategyUseCase: CalculateDebtStrategyUseCase,
) : ViewModel() {

    private val selectedStrategy = MutableStateFlow(DebtStrategyType.AVALANCHE)
    private val simulationBudgetCents = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<CardsUiState> = combine(
        creditCardRepository.observeActiveCards(),
        selectedStrategy,
        simulationBudgetCents,
        userPreferencesRepository.observePreferences(),
    ) { cards, strategy, budgetCents, prefs ->
        val plan = budgetCents?.let { budget ->
            calculateDebtStrategyUseCase(
                cards = cards,
                availableBudgetCents = budget,
                strategy = strategy,
            )
        }
        CardsUiState.Success(
            cards = cards,
            selectedStrategy = strategy,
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

    fun onStrategySelected(strategy: DebtStrategyType) {
        selectedStrategy.value = strategy
    }

    fun onSimulateBudget(budgetCents: Long) {
        simulationBudgetCents.value = budgetCents.coerceAtLeast(0L)
    }
}

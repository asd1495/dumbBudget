package com.dumbbudget.feature.cards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.database.dao.CreditCardDao
import com.dumbbudget.core.database.mapper.toDomain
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
    creditCardDao: CreditCardDao,
    private val calculateDebtStrategyUseCase: CalculateDebtStrategyUseCase,
) : ViewModel() {

    private val selectedStrategy = MutableStateFlow(DebtStrategyType.AVALANCHE)
    private val simulationBudgetCents = MutableStateFlow<Long?>(null)

    val uiState: StateFlow<CardsUiState> = combine(
        creditCardDao.observeActiveCards(),
        selectedStrategy,
        simulationBudgetCents,
    ) { cardEntities, strategy, budgetCents ->
        val domainCards = cardEntities.map { it.toDomain() }
        val plan = budgetCents?.let { budget ->
            calculateDebtStrategyUseCase(
                cards = domainCards,
                availableBudgetCents = budget,
                strategy = strategy,
            )
        }
        CardsUiState.Success(
            cards = domainCards,
            selectedStrategy = strategy,
            simulatedPlan = plan,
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

package com.dumbbudget.feature.cards

import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.DebtPaymentPlan
import com.dumbbudget.core.model.DebtStrategyType

sealed interface CardsUiState {
    data object Loading : CardsUiState

    data class Success(
        val cards: List<CreditCard>,
        val selectedStrategy: DebtStrategyType = DebtStrategyType.AVALANCHE,
        val simulatedPlan: DebtPaymentPlan? = null,
        val isLocalSlmAvailable: Boolean = false,
    ) : CardsUiState

    data class Error(val throwable: Throwable) : CardsUiState
}

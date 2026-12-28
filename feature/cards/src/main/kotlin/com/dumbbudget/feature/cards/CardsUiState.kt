package com.dumbbudget.feature.cards

import com.dumbbudget.core.ai.NarratedDebtRecommendation
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.DebtPaymentPlan
import com.dumbbudget.core.model.DebtStrategyType

sealed interface CardsUiState {
    data object Loading : CardsUiState

    data class Success(
        val cards: List<CreditCard>,
        val currencyCode: String = "MXN",
        val totalDebtCents: Long = 0L,
        val totalStatementCents: Long = 0L,
        val totalLimitCents: Long = 0L,
        val selectedStrategy: DebtStrategyType = DebtStrategyType.AVALANCHE,
        val simulationBudgetText: String = "",
        val simulatedPlan: DebtPaymentPlan? = null,
        val isLocalSlmAvailable: Boolean = false,
        val aiRecommendation: NarratedDebtRecommendation? = null,
        val isGeneratingAiRecommendation: Boolean = false,
    ) : CardsUiState

    data class Error(val throwable: Throwable) : CardsUiState
}

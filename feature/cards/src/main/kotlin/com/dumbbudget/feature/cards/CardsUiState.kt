package com.dumbbudget.feature.cards

import com.dumbbudget.core.ai.NarratedDebtRecommendation
import com.dumbbudget.core.model.Account
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.DebtPaymentPlan
import com.dumbbudget.core.model.DebtStrategyType
import com.dumbbudget.core.model.InstallmentPlan
import com.dumbbudget.core.model.RecurringPayment

sealed interface CardsUiState {
    data object Loading : CardsUiState

    data class Success(
        val cards: List<CreditCard>,
        val recurringPayments: List<RecurringPayment> = emptyList(),
        val monthlyRecurringTotalCents: Long = 0L,
        val installmentPlans: List<InstallmentPlan> = emptyList(),
        val monthlyInstallmentsTotalCents: Long = 0L,
        val accounts: List<Account> = emptyList(),
        val categories: List<Category> = emptyList(),
        val accountsById: Map<String, Account> = emptyMap(),
        val cardsById: Map<String, CreditCard> = emptyMap(),
        val categoriesById: Map<String, Category> = emptyMap(),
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

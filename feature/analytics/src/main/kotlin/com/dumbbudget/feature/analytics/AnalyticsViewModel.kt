package com.dumbbudget.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.TransactionRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    creditCardRepository: CreditCardRepository,
    userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<AnalyticsUiState> = combine(
        transactionRepository.observeAll(),
        categoryRepository.observeAll(),
        creditCardRepository.observeActiveCards(),
        userPreferencesRepository.observePreferences(),
    ) { transactions, categories, cards, prefs ->
        buildAnalyticsState(
            transactions = transactions,
            categories = categories,
            cards = cards,
            currencyCode = prefs.defaultCurrencyCode,
        ) as AnalyticsUiState
    }
        .catch { emit(AnalyticsUiState.Error(it)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AnalyticsUiState.Loading,
        )

    companion object {
        private const val MONTHLY_WINDOW_SIZE = 6

        internal fun buildAnalyticsState(
            transactions: List<Transaction>,
            categories: List<Category>,
            cards: List<CreditCard>,
            currencyCode: String,
            currentMonth: YearMonth = YearMonth.now(),
            zoneId: ZoneId = ZoneId.systemDefault(),
            locale: Locale = Locale.getDefault(),
        ): AnalyticsUiState.Success {
            val categoriesById = categories.associateBy { it.id }

            val totalIncome = transactions
                .filter { it.type == TransactionType.INCOME }
                .sumOf { it.amountCents }
            val totalExpense = transactions
                .filter { it.type == TransactionType.EXPENSE }
                .sumOf { it.amountCents }

            // 1. Expense breakdown by category
            val expenseByCategory = transactions
                .filter { it.type == TransactionType.EXPENSE }
                .groupBy { it.categoryId }
                .map { (catId, txs) ->
                    val amount = txs.sumOf { it.amountCents }
                    val share = if (totalExpense <= 0L) {
                        0f
                    } else {
                        (amount.toDouble() / totalExpense.toDouble()).toFloat().coerceIn(0f, 1f)
                    }
                    CategorySpendItem(
                        categoryId = catId,
                        categoryName = categoriesById[catId]?.name ?: "Sin categoría",
                        amountCents = amount,
                        shareRatio = share,
                    )
                }
                .sortedByDescending { it.amountCents }

            // 2. Last 6 months income vs expense evolution
            val months = (MONTHLY_WINDOW_SIZE - 1 downTo 0).map { offset ->
                currentMonth.minusMonths(offset.toLong())
            }
            val txByMonth = transactions.groupBy { tx ->
                YearMonth.from(tx.occurredAt.atZone(zoneId).toLocalDate())
            }
            val monthlyEvolution = months.map { ym ->
                val monthTxs = txByMonth[ym].orEmpty()
                val income = monthTxs
                    .filter { it.type == TransactionType.INCOME }
                    .sumOf { it.amountCents }
                val expense = monthTxs
                    .filter { it.type == TransactionType.EXPENSE }
                    .sumOf { it.amountCents }
                MonthlyFlowItem(
                    monthKey = ym.toString(),
                    monthLabel = ym.month.getDisplayName(TextStyle.SHORT, locale)
                        .replace(".", "")
                        .replaceFirstChar { it.uppercase(locale) },
                    incomeCents = income,
                    expenseCents = expense,
                )
            }

            // 3. Credit card utilization metrics
            val cardUtilizations = cards.map { card ->
                CardUtilizationItem(
                    cardId = card.id,
                    cardName = card.name,
                    currentBalanceCents = card.currentBalanceCents,
                    creditLimitCents = card.creditLimitCents,
                    utilizationRatio = card.utilizationRatio,
                )
            }.sortedByDescending { it.utilizationRatio }

            val totalCardDebt = cards.sumOf { it.currentBalanceCents }
            val totalCardLimit = cards.sumOf { it.creditLimitCents }
            val overallUtilization = if (totalCardLimit <= 0L) {
                0f
            } else {
                (totalCardDebt.toDouble() / totalCardLimit.toDouble()).toFloat().coerceIn(0f, 1f)
            }

            return AnalyticsUiState.Success(
                currencyCode = currencyCode,
                totalIncomeCents = totalIncome,
                totalExpenseCents = totalExpense,
                netFlowCents = totalIncome - totalExpense,
                categoryBreakdown = expenseByCategory,
                monthlyEvolution = monthlyEvolution,
                cardUtilizations = cardUtilizations,
                overallCreditUtilization = overallUtilization,
            )
        }
    }
}

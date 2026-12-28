package com.dumbbudget.feature.analytics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dumbbudget.core.ai.SpendingInsightGenerator
import com.dumbbudget.core.ai.SpendingInsightInput
import com.dumbbudget.core.ai.SpendingInsightResult
import com.dumbbudget.core.database.repository.CategoryRepository
import com.dumbbudget.core.database.repository.CreditCardRepository
import com.dumbbudget.core.database.repository.TransactionRepository
import com.dumbbudget.core.database.repository.UserPreferencesRepository
import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class AnalyticsViewModel @Inject constructor(
    transactionRepository: TransactionRepository,
    categoryRepository: CategoryRepository,
    creditCardRepository: CreditCardRepository,
    userPreferencesRepository: UserPreferencesRepository,
    private val spendingInsightGenerator: SpendingInsightGenerator,
) : ViewModel() {

    private val selectedRange = MutableStateFlow<AnalyticsTimeRange>(AnalyticsTimeRange.ThisMonth)
    private val aiInsight = MutableStateFlow<SpendingInsightResult?>(null)
    private val isGeneratingAiInsight = MutableStateFlow(false)

    private val dataSnapshot = combine(
        transactionRepository.observeAll(),
        categoryRepository.observeAll(),
        creditCardRepository.observeActiveCards(),
        userPreferencesRepository.observePreferences(),
    ) { transactions, categories, cards, prefs ->
        AnalyticsDataSnapshot(
            transactions = transactions,
            categories = categories,
            cards = cards,
            currencyCode = prefs.defaultCurrencyCode,
            isLocalSlmInstalled = prefs.isLocalSlmInstalled,
        )
    }

    val uiState: StateFlow<AnalyticsUiState> = combine(
        dataSnapshot,
        selectedRange,
        aiInsight,
        isGeneratingAiInsight,
    ) { snapshot, range, insight, generating ->
        buildAnalyticsState(
            transactions = snapshot.transactions,
            categories = snapshot.categories,
            cards = snapshot.cards,
            currencyCode = snapshot.currencyCode,
            timeRange = range,
        ).copy(
            isLocalSlmAvailable = snapshot.isLocalSlmInstalled,
            aiInsight = insight,
            isGeneratingAiInsight = generating,
        ) as AnalyticsUiState
    }
        .catch { emit(AnalyticsUiState.Error(it)) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = AnalyticsUiState.Loading,
        )

    fun onTimeRangeSelected(range: AnalyticsTimeRange) {
        selectedRange.value = range
        aiInsight.value = null
    }

    fun onCustomRangeSelected(startDate: LocalDate, endDate: LocalDate) {
        val (safeStart, safeEnd) = if (endDate.isBefore(startDate)) {
            endDate to startDate
        } else {
            startDate to endDate
        }
        selectedRange.value = AnalyticsTimeRange.Custom(safeStart, safeEnd)
        aiInsight.value = null
    }

    fun generateLocalAiInsight() {
        val current = uiState.value as? AnalyticsUiState.Success ?: return
        if (isGeneratingAiInsight.value) return

        viewModelScope.launch {
            isGeneratingAiInsight.value = true
            try {
                aiInsight.value = spendingInsightGenerator.generateInsight(
                    SpendingInsightInput(
                        rangeSubtitle = current.rangeSubtitle,
                        currencyCode = current.currencyCode,
                        totalIncomeCents = current.totalIncomeCents,
                        totalExpenseCents = current.totalExpenseCents,
                        netFlowCents = current.netFlowCents,
                        topCategoryShares = current.categoryBreakdown.map { it.categoryName to it.shareRatio },
                        overallCreditUtilization = current.overallCreditUtilization,
                    ),
                )
            } finally {
                isGeneratingAiInsight.value = false
            }
        }
    }

    companion object {
        private const val DAILY_BUCKET_MAX_DAYS = 14L
        private const val WEEKLY_BUCKET_MAX_DAYS = 90L

        internal fun buildAnalyticsState(
            transactions: List<Transaction>,
            categories: List<Category>,
            cards: List<CreditCard>,
            currencyCode: String,
            timeRange: AnalyticsTimeRange = AnalyticsTimeRange.SixMonths,
            referenceDate: LocalDate = LocalDate.now(),
            zoneId: ZoneId = ZoneId.systemDefault(),
            locale: Locale = Locale.getDefault(),
        ): AnalyticsUiState.Success {
            val categoriesById = categories.associateBy { it.id }
            val (startDate, endDate) = resolveDateBounds(timeRange, referenceDate)

            val transactionsWithDates = transactions.map { tx ->
                tx to tx.occurredAt.atZone(zoneId).toLocalDate()
            }
            val filtered = transactionsWithDates.filter { (_, txDate) ->
                !txDate.isBefore(startDate) && !txDate.isAfter(endDate)
            }

            val totalIncome = filtered
                .filter { (tx, _) -> tx.type == TransactionType.INCOME }
                .sumOf { (tx, _) -> tx.amountCents }
            val totalExpense = filtered
                .filter { (tx, _) -> tx.type == TransactionType.EXPENSE }
                .sumOf { (tx, _) -> tx.amountCents }

            // 1. Expense breakdown by category within the selected time range
            val expenseByCategory = filtered
                .filter { (tx, _) -> tx.type == TransactionType.EXPENSE }
                .groupBy { (tx, _) -> tx.categoryId }
                .map { (catId, items) ->
                    val amount = items.sumOf { (tx, _) -> tx.amountCents }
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

            // 2. Combo chart buckets (Income bars, Expense bars, Net Trend line)
            val comboSeries = buildComboSeries(
                timeRange = timeRange,
                startDate = startDate,
                endDate = endDate,
                filteredTransactions = filtered,
                locale = locale,
            )

            // 3. Credit card utilization (live current snapshot)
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

            val subtitleFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", locale)
            val rangeSubtitle = "${startDate.format(subtitleFormatter)} – ${endDate.format(subtitleFormatter)}"

            return AnalyticsUiState.Success(
                currencyCode = currencyCode,
                selectedRange = timeRange,
                rangeSubtitle = rangeSubtitle,
                totalIncomeCents = totalIncome,
                totalExpenseCents = totalExpense,
                netFlowCents = totalIncome - totalExpense,
                categoryBreakdown = expenseByCategory,
                comboSeries = comboSeries,
                cardUtilizations = cardUtilizations,
                overallCreditUtilization = overallUtilization,
            )
        }

        private fun resolveDateBounds(
            timeRange: AnalyticsTimeRange,
            referenceDate: LocalDate,
        ): Pair<LocalDate, LocalDate> {
            val currentMonth = YearMonth.from(referenceDate)
            return when (timeRange) {
                AnalyticsTimeRange.ThisMonth -> currentMonth.atDay(1) to referenceDate
                AnalyticsTimeRange.OneWeek -> referenceDate.minusDays(6) to referenceDate
                AnalyticsTimeRange.ThreeMonths -> currentMonth.minusMonths(2).atDay(1) to referenceDate
                AnalyticsTimeRange.SixMonths -> currentMonth.minusMonths(5).atDay(1) to referenceDate
                AnalyticsTimeRange.OneYear -> currentMonth.minusMonths(11).atDay(1) to referenceDate
                is AnalyticsTimeRange.Custom -> timeRange.startDate to timeRange.endDate
            }
        }

        private fun buildComboSeries(
            timeRange: AnalyticsTimeRange,
            startDate: LocalDate,
            endDate: LocalDate,
            filteredTransactions: List<Pair<Transaction, LocalDate>>,
            locale: Locale,
        ): List<ComboChartPoint> = when (timeRange) {
            AnalyticsTimeRange.ThisMonth -> {
                val spanDays = ChronoUnit.DAYS.between(startDate, endDate) + 1L
                if (spanDays <= DAILY_BUCKET_MAX_DAYS) {
                    buildDailySeries(
                        startDate = startDate,
                        endDate = endDate,
                        filtered = filteredTransactions,
                        useWeekdayLabel = false,
                        locale = locale,
                    )
                } else {
                    buildWeeklySeries(
                        startDate = startDate,
                        endDate = endDate,
                        filtered = filteredTransactions,
                        locale = locale,
                    )
                }
            }

            AnalyticsTimeRange.OneWeek -> buildDailySeries(
                startDate = startDate,
                endDate = endDate,
                filtered = filteredTransactions,
                useWeekdayLabel = true,
                locale = locale,
            )

            AnalyticsTimeRange.ThreeMonths,
            AnalyticsTimeRange.SixMonths,
            AnalyticsTimeRange.OneYear,
            -> buildMonthlySeries(
                startMonth = YearMonth.from(startDate),
                endMonth = YearMonth.from(endDate),
                filtered = filteredTransactions,
                compactLabel = timeRange == AnalyticsTimeRange.OneYear,
                locale = locale,
            )

            is AnalyticsTimeRange.Custom -> {
                val spanDays = ChronoUnit.DAYS.between(startDate, endDate) + 1L
                when {
                    spanDays <= DAILY_BUCKET_MAX_DAYS -> buildDailySeries(
                        startDate = startDate,
                        endDate = endDate,
                        filtered = filteredTransactions,
                        useWeekdayLabel = false,
                        locale = locale,
                    )

                    spanDays <= WEEKLY_BUCKET_MAX_DAYS -> buildWeeklySeries(
                        startDate = startDate,
                        endDate = endDate,
                        filtered = filteredTransactions,
                        locale = locale,
                    )

                    else -> buildMonthlySeries(
                        startMonth = YearMonth.from(startDate),
                        endMonth = YearMonth.from(endDate),
                        filtered = filteredTransactions,
                        compactLabel = ChronoUnit.MONTHS.between(
                            YearMonth.from(startDate),
                            YearMonth.from(endDate),
                        ) >= 8L,
                        locale = locale,
                    )
                }
            }
        }

        private fun buildDailySeries(
            startDate: LocalDate,
            endDate: LocalDate,
            filtered: List<Pair<Transaction, LocalDate>>,
            useWeekdayLabel: Boolean,
            locale: Locale,
        ): List<ComboChartPoint> {
            val byDate = filtered.groupBy { (_, date) -> date }
            val dayFormatter = DateTimeFormatter.ofPattern("dd/MM", locale)
            val result = mutableListOf<ComboChartPoint>()
            var cursor = startDate
            while (!cursor.isAfter(endDate)) {
                val dayItems = byDate[cursor].orEmpty()
                val income = dayItems.filter { it.first.type == TransactionType.INCOME }.sumOf { it.first.amountCents }
                val expense = dayItems.filter { it.first.type == TransactionType.EXPENSE }.sumOf { it.first.amountCents }
                val label = if (useWeekdayLabel) {
                    cursor.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                        .replace(".", "")
                        .replaceFirstChar { it.uppercase(locale) }
                } else {
                    cursor.format(dayFormatter)
                }
                result.add(
                    ComboChartPoint(
                        key = cursor.toString(),
                        label = label,
                        incomeCents = income,
                        expenseCents = expense,
                        netCents = income - expense,
                    ),
                )
                cursor = cursor.plusDays(1)
            }
            return result
        }

        private fun buildWeeklySeries(
            startDate: LocalDate,
            endDate: LocalDate,
            filtered: List<Pair<Transaction, LocalDate>>,
            locale: Locale,
        ): List<ComboChartPoint> {
            val labelFormatter = DateTimeFormatter.ofPattern("dd/MM", locale)
            val result = mutableListOf<ComboChartPoint>()
            var bucketStart = startDate
            while (!bucketStart.isAfter(endDate)) {
                val bucketEnd = minOf(bucketStart.plusDays(6), endDate)
                val items = filtered.filter { (_, date) ->
                    !date.isBefore(bucketStart) && !date.isAfter(bucketEnd)
                }
                val income = items.filter { it.first.type == TransactionType.INCOME }.sumOf { it.first.amountCents }
                val expense = items.filter { it.first.type == TransactionType.EXPENSE }.sumOf { it.first.amountCents }
                result.add(
                    ComboChartPoint(
                        key = "${bucketStart}_$bucketEnd",
                        label = bucketStart.format(labelFormatter),
                        incomeCents = income,
                        expenseCents = expense,
                        netCents = income - expense,
                    ),
                )
                bucketStart = bucketStart.plusDays(7)
            }
            return result
        }

        private fun buildMonthlySeries(
            startMonth: YearMonth,
            endMonth: YearMonth,
            filtered: List<Pair<Transaction, LocalDate>>,
            compactLabel: Boolean,
            locale: Locale,
        ): List<ComboChartPoint> {
            val byMonth = filtered.groupBy { (_, date) -> YearMonth.from(date) }
            val result = mutableListOf<ComboChartPoint>()
            var cursor = startMonth
            while (!cursor.isAfter(endMonth)) {
                val items = byMonth[cursor].orEmpty()
                val income = items.filter { it.first.type == TransactionType.INCOME }.sumOf { it.first.amountCents }
                val expense = items.filter { it.first.type == TransactionType.EXPENSE }.sumOf { it.first.amountCents }
                val style = if (compactLabel) TextStyle.NARROW else TextStyle.SHORT
                val label = cursor.month.getDisplayName(style, locale)
                    .replace(".", "")
                    .replaceFirstChar { it.uppercase(locale) }
                result.add(
                    ComboChartPoint(
                        key = cursor.toString(),
                        label = label,
                        incomeCents = income,
                        expenseCents = expense,
                        netCents = income - expense,
                    ),
                )
                cursor = cursor.plusMonths(1)
            }
            return result
        }
    }
}

private data class AnalyticsDataSnapshot(
    val transactions: List<Transaction>,
    val categories: List<Category>,
    val cards: List<CreditCard>,
    val currencyCode: String,
    val isLocalSlmInstalled: Boolean,
)

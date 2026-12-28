package com.dumbbudget.feature.analytics

import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

class AnalyticsViewModelTest {

    private val food = Category("cat-food", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
    private val transport = Category("cat-trans", "Transporte", CategoryType.EXPENSE, "directions_car", true)
    private val salary = Category("cat-sal", "Salario", CategoryType.INCOME, "payments", true)
    private val referenceDate = LocalDate.of(2026, 3, 20)

    private val sampleTransactions = listOf(
        Transaction(
            id = "tx-mar-inc",
            accountId = "acc-1",
            categoryId = salary.id,
            amountCents = 1_000_000L,
            type = TransactionType.INCOME,
            note = "Nómina marzo",
            occurredAt = LocalDate.of(2026, 3, 18).atStartOfDay().toInstant(ZoneOffset.UTC),
        ),
        Transaction(
            id = "tx-mar-exp",
            accountId = "acc-1",
            categoryId = food.id,
            amountCents = 300_000L,
            type = TransactionType.EXPENSE,
            note = "Súper",
            occurredAt = LocalDate.of(2026, 3, 16).atStartOfDay().toInstant(ZoneOffset.UTC),
        ),
        Transaction(
            id = "tx-feb-exp",
            accountId = "acc-1",
            categoryId = transport.id,
            amountCents = 100_000L,
            type = TransactionType.EXPENSE,
            note = "Gasolina",
            occurredAt = LocalDate.of(2026, 2, 12).atStartOfDay().toInstant(ZoneOffset.UTC),
        ),
        Transaction(
            id = "tx-old-inc",
            accountId = "acc-1",
            categoryId = salary.id,
            amountCents = 500_000L,
            type = TransactionType.INCOME,
            note = "Bono año pasado",
            occurredAt = LocalDate.of(2025, 6, 10).atStartOfDay().toInstant(ZoneOffset.UTC),
        ),
    )

    private val sampleCards = listOf(
        CreditCard(
            id = "card-1",
            name = "Oro",
            creditLimitCents = 1_000_000L,
            currentBalanceCents = 800_000L,
            statementBalanceCents = 800_000L,
            minimumPaymentCents = 80_000L,
            cutoffDay = 15,
            paymentDueDay = 5,
            annualInterestRateBps = 6200,
        ),
    )

    @Test
    fun `this month range bounds from day 1 to reference date and adapts daily or weekly buckets`() {
        val lateMonth = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.ThisMonth,
            referenceDate = referenceDate, // Mar 20 -> 20 days -> weekly buckets
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )
        assertEquals(3, lateMonth.comboSeries.size)
        assertEquals(1_000_000L, lateMonth.totalIncomeCents)
        assertEquals(300_000L, lateMonth.totalExpenseCents)
        assertEquals(700_000L, lateMonth.netFlowCents)
        assertEquals(1, lateMonth.categoryBreakdown.size)

        val earlyMonth = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.ThisMonth,
            referenceDate = LocalDate.of(2026, 3, 10), // Mar 1..10 -> 10 daily buckets
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )
        assertEquals(10, earlyMonth.comboSeries.size)
        assertEquals(0L, earlyMonth.totalExpenseCents)
    }

    @Test
    fun `one week range creates 7 daily buckets and excludes older transactions`() {
        val state = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.OneWeek,
            referenceDate = referenceDate,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )

        assertEquals(7, state.comboSeries.size)
        assertEquals(1_000_000L, state.totalIncomeCents)
        assertEquals(300_000L, state.totalExpenseCents)
        assertEquals(700_000L, state.netFlowCents)
        assertEquals(1, state.categoryBreakdown.size)
        assertEquals("Alimentos", state.categoryBreakdown.first().categoryName)

        val mar16 = state.comboSeries.first { it.key == "2026-03-16" }
        assertEquals(-300_000L, mar16.netCents)
        val mar18 = state.comboSeries.first { it.key == "2026-03-18" }
        assertEquals(1_000_000L, mar18.netCents)
    }

    @Test
    fun `three months, six months, and one year ranges produce exact monthly buckets and net trends`() {
        val threeM = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.ThreeMonths,
            referenceDate = referenceDate,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )
        assertEquals(3, threeM.comboSeries.size)
        assertEquals(1_000_000L, threeM.totalIncomeCents)
        assertEquals(400_000L, threeM.totalExpenseCents)
        assertEquals(0.75f, threeM.categoryBreakdown[0].shareRatio, 0.001f)
        assertEquals(0.25f, threeM.categoryBreakdown[1].shareRatio, 0.001f)

        val sixM = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.SixMonths,
            referenceDate = referenceDate,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )
        assertEquals(6, sixM.comboSeries.size)
        assertEquals(0.80f, sixM.overallCreditUtilization, 0.001f)

        val oneY = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.OneYear,
            referenceDate = referenceDate,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )
        assertEquals(12, oneY.comboSeries.size)
        // Includes the June 2025 bonus
        assertEquals(1_500_000L, oneY.totalIncomeCents)
        val jun2025 = oneY.comboSeries.first { it.key == "2025-06" }
        assertEquals(500_000L, jun2025.netCents)
    }

    @Test
    fun `custom range adapts bucketing granularity across short, medium, and long spans`() {
        val shortCustom = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.Custom(
                startDate = LocalDate.of(2026, 3, 15),
                endDate = LocalDate.of(2026, 3, 19),
            ),
            referenceDate = referenceDate,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )
        assertEquals(5, shortCustom.comboSeries.size) // Daily buckets

        val mediumCustom = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.Custom(
                startDate = LocalDate.of(2026, 2, 1),
                endDate = LocalDate.of(2026, 3, 20),
            ),
            referenceDate = referenceDate,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )
        assertEquals(7, mediumCustom.comboSeries.size) // Weekly buckets over 48 days
        assertEquals(400_000L, mediumCustom.totalExpenseCents)

        val longCustom = AnalyticsViewModel.buildAnalyticsState(
            transactions = sampleTransactions,
            categories = listOf(food, transport, salary),
            cards = sampleCards,
            currencyCode = "MXN",
            timeRange = AnalyticsTimeRange.Custom(
                startDate = LocalDate.of(2025, 6, 1),
                endDate = LocalDate.of(2026, 3, 20),
            ),
            referenceDate = referenceDate,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )
        assertEquals(10, longCustom.comboSeries.size) // Monthly buckets Jun 2025..Mar 2026
        assertEquals(1_500_000L, longCustom.totalIncomeCents)
    }
}

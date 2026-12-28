package com.dumbbudget.feature.analytics

import com.dumbbudget.core.model.Category
import com.dumbbudget.core.model.CategoryType
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.Transaction
import com.dumbbudget.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.Locale

class AnalyticsViewModelTest {

    @Test
    fun `buildAnalyticsState aggregates category shares, 6-month evolution, and credit utilization`() {
        val food = Category("cat-food", "Alimentos", CategoryType.EXPENSE, "restaurant", true)
        val transport = Category("cat-trans", "Transporte", CategoryType.EXPENSE, "directions_car", true)
        val salary = Category("cat-sal", "Salario", CategoryType.INCOME, "payments", true)

        val march2026 = YearMonth.of(2026, 3)
        val transactions = listOf(
            Transaction(
                id = "tx-1",
                accountId = "acc-1",
                categoryId = salary.id,
                amountCents = 1_000_000L,
                type = TransactionType.INCOME,
                note = "Nómina marzo",
                occurredAt = LocalDate.of(2026, 3, 15).atStartOfDay().toInstant(ZoneOffset.UTC),
            ),
            Transaction(
                id = "tx-2",
                accountId = "acc-1",
                categoryId = food.id,
                amountCents = 300_000L,
                type = TransactionType.EXPENSE,
                note = "Súper",
                occurredAt = LocalDate.of(2026, 3, 10).atStartOfDay().toInstant(ZoneOffset.UTC),
            ),
            Transaction(
                id = "tx-3",
                accountId = "acc-1",
                categoryId = transport.id,
                amountCents = 100_000L,
                type = TransactionType.EXPENSE,
                note = "Gasolina",
                occurredAt = LocalDate.of(2026, 2, 12).atStartOfDay().toInstant(ZoneOffset.UTC),
            ),
        )
        val cards = listOf(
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

        val state = AnalyticsViewModel.buildAnalyticsState(
            transactions = transactions,
            categories = listOf(food, transport, salary),
            cards = cards,
            currencyCode = "MXN",
            currentMonth = march2026,
            zoneId = ZoneOffset.UTC,
            locale = Locale.US,
        )

        assertEquals(1_000_000L, state.totalIncomeCents)
        assertEquals(400_000L, state.totalExpenseCents)
        assertEquals(600_000L, state.netFlowCents)

        assertEquals(2, state.categoryBreakdown.size)
        assertEquals("Alimentos", state.categoryBreakdown[0].categoryName)
        assertEquals(0.75f, state.categoryBreakdown[0].shareRatio, 0.001f)
        assertEquals("Transporte", state.categoryBreakdown[1].categoryName)
        assertEquals(0.25f, state.categoryBreakdown[1].shareRatio, 0.001f)

        assertEquals(6, state.monthlyEvolution.size)
        val feb = state.monthlyEvolution.first { it.monthKey == "2026-02" }
        val mar = state.monthlyEvolution.first { it.monthKey == "2026-03" }
        assertEquals(100_000L, feb.expenseCents)
        assertEquals(1_000_000L, mar.incomeCents)
        assertEquals(300_000L, mar.expenseCents)

        assertEquals(0.80f, state.overallCreditUtilization, 0.001f)
        assertEquals(1, state.cardUtilizations.size)
    }
}

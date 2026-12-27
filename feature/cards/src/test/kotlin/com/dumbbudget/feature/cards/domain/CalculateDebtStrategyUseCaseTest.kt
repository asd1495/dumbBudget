package com.dumbbudget.feature.cards.domain

import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.DebtStrategyType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CalculateDebtStrategyUseCaseTest {

    private val useCase = CalculateDebtStrategyUseCase()
    private val referenceDate = LocalDate.of(2026, 3, 10)

    private val highInterestCard = CreditCard(
        id = "uuid-high-apr",
        name = "Banamex Oro",
        creditLimitCents = 2_000_000L,
        currentBalanceCents = 500_000L,
        statementBalanceCents = 450_000L,
        minimumPaymentCents = 50_000L,
        cutoffDay = 24,
        paymentDueDay = 14, // 4 days away
        annualInterestRateBps = 6200,
    )

    private val smallBalanceCard = CreditCard(
        id = "uuid-small-bal",
        name = "Nu",
        creditLimitCents = 1_000_000L,
        currentBalanceCents = 150_000L,
        statementBalanceCents = 150_000L,
        minimumPaymentCents = 20_000L,
        cutoffDay = 5,
        paymentDueDay = 25, // 15 days away
        annualInterestRateBps = 4500,
    )

    private val urgentCard = CreditCard(
        id = "uuid-urgent",
        name = "BBVA Azul",
        creditLimitCents = 1_500_000L,
        currentBalanceCents = 300_000L,
        statementBalanceCents = 300_000L,
        minimumPaymentCents = 30_000L,
        cutoffDay = 20,
        paymentDueDay = 12, // 2 days away
        annualInterestRateBps = 3800,
    )

    @Test
    fun `avalanche covers all minimums first then prioritizes highest APR statement balance`() {
        // Total minimums = 50k + 20k + 30k = 100k. Budget = 500k -> 400k extra goes to highInterestCard!
        val plan = useCase(
            cards = listOf(smallBalanceCard, urgentCard, highInterestCard),
            availableBudgetCents = 500_000L,
            strategy = DebtStrategyType.AVALANCHE,
            referenceDate = referenceDate,
        )

        assertEquals(500_000L, plan.totalAllocatedCents)
        assertEquals(0L, plan.remainingBudgetCents)
        assertEquals("uuid-high-apr", plan.allocations[0].cardId)
        assertEquals(450_000L, plan.allocations[0].suggestedAmountCents)
        assertTrue(plan.allocations[0].coversStatementBalance)

        // Remaining cards still receive their exact minimum payments
        val smallAllocation = plan.allocations.first { it.cardId == "uuid-small-bal" }
        val urgentAllocation = plan.allocations.first { it.cardId == "uuid-urgent" }
        assertEquals(20_000L, smallAllocation.suggestedAmountCents)
        assertEquals(30_000L, urgentAllocation.suggestedAmountCents)
    }

    @Test
    fun `snowball prioritizes smallest balance card first`() {
        val plan = useCase(
            cards = listOf(highInterestCard, smallBalanceCard, urgentCard),
            availableBudgetCents = 230_000L,
            strategy = DebtStrategyType.SNOWBALL,
            referenceDate = referenceDate,
        )

        assertEquals("uuid-small-bal", plan.allocations[0].cardId)
        assertEquals(150_000L, plan.allocations[0].suggestedAmountCents)
        assertEquals(230_000L, plan.totalAllocatedCents)
    }

    @Test
    fun `due date urgency prioritizes card with fewest days until payment due`() {
        val plan = useCase(
            cards = listOf(highInterestCard, smallBalanceCard, urgentCard),
            availableBudgetCents = 370_000L,
            strategy = DebtStrategyType.DUE_DATE_URGENCY,
            referenceDate = referenceDate,
        )

        assertEquals("uuid-urgent", plan.allocations[0].cardId)
        assertEquals(2, plan.allocations[0].daysUntilDue)
        assertEquals(300_000L, plan.allocations[0].suggestedAmountCents)
        assertEquals(370_000L, plan.totalAllocatedCents)
    }

    @Test
    fun `excess budget returns exact unallocated remainder`() {
        val plan = useCase(
            cards = listOf(smallBalanceCard),
            availableBudgetCents = 500_000L,
            strategy = DebtStrategyType.AVALANCHE,
            referenceDate = referenceDate,
        )

        assertEquals(150_000L, plan.totalAllocatedCents)
        assertEquals(350_000L, plan.remainingBudgetCents)
    }
}

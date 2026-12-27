package com.dumbbudget.feature.cards.domain

import com.dumbbudget.core.common.date.BillingCycleDates
import com.dumbbudget.core.common.money.MoneyFormatter
import com.dumbbudget.core.model.CardPaymentAllocation
import com.dumbbudget.core.model.CreditCard
import com.dumbbudget.core.model.DebtPaymentPlan
import com.dumbbudget.core.model.DebtStrategyType
import java.time.LocalDate
import javax.inject.Inject

/**
 * Deterministic Kotlin debt payment distribution calculator.
 * All arithmetic uses exact integer cents ([Long]) and [LocalDate] billing-cycle math.
 * Local SLMs MUST NEVER compute or alter these amounts; they only narrate this output.
 */
class CalculateDebtStrategyUseCase @Inject constructor() {

    operator fun invoke(
        cards: List<CreditCard>,
        availableBudgetCents: Long,
        strategy: DebtStrategyType,
        referenceDate: LocalDate = LocalDate.now(),
    ): DebtPaymentPlan {
        require(availableBudgetCents >= 0L) { "availableBudgetCents cannot be negative" }

        val activeDebtCards = cards.filter { it.isActive && it.effectivePayableCents() > 0L }
        if (activeDebtCards.isEmpty() || availableBudgetCents == 0L) {
            return DebtPaymentPlan(
                strategy = strategy,
                availableBudgetCents = availableBudgetCents,
                totalAllocatedCents = 0L,
                remainingBudgetCents = availableBudgetCents,
                summary = if (activeDebtCards.isEmpty()) {
                    "No hay saldo pendiente en tarjetas activas."
                } else {
                    "Ingresa un monto disponible mayor a cero para simular el pago."
                },
                allocations = emptyList(),
            )
        }

        val orderedCards = orderCards(activeDebtCards, strategy, referenceDate)
        val allocatedByCardId = linkedMapOf<String, Long>().apply {
            orderedCards.forEach { put(it.id, 0L) }
        }
        var remaining = availableBudgetCents

        // Pass 1: Cover minimum payments first (in strategy order) to avoid late penalties.
        for (card in orderedCards) {
            if (remaining <= 0L) break
            val targetMinimum = card.minimumPaymentCents
                .coerceAtLeast(0L)
                .coerceAtMost(card.effectivePayableCents())
            val payment = minOf(remaining, targetMinimum)
            if (payment > 0L) {
                allocatedByCardId[card.id] = (allocatedByCardId[card.id] ?: 0L) + payment
                remaining -= payment
            }
        }

        // Pass 2: Cover statement balance (no-interest payment) in strategy priority order.
        for (card in orderedCards) {
            if (remaining <= 0L) break
            val alreadyAllocated = allocatedByCardId[card.id] ?: 0L
            val statementTarget = card.statementBalanceCents
                .coerceAtLeast(0L)
                .coerceAtMost(card.effectivePayableCents())
            val needed = (statementTarget - alreadyAllocated).coerceAtLeast(0L)
            val payment = minOf(remaining, needed)
            if (payment > 0L) {
                allocatedByCardId[card.id] = alreadyAllocated + payment
                remaining -= payment
            }
        }

        // Pass 3: Allocate any leftover funds against remaining current balance in strategy order.
        for (card in orderedCards) {
            if (remaining <= 0L) break
            val alreadyAllocated = allocatedByCardId[card.id] ?: 0L
            val needed = (card.effectivePayableCents() - alreadyAllocated).coerceAtLeast(0L)
            val payment = minOf(remaining, needed)
            if (payment > 0L) {
                allocatedByCardId[card.id] = alreadyAllocated + payment
                remaining -= payment
            }
        }

        val allocations = orderedCards.map { card ->
            val suggested = allocatedByCardId[card.id] ?: 0L
            val daysUntilDue = BillingCycleDates.daysUntil(card.paymentDueDay, referenceDate)
            val statementTarget = card.statementBalanceCents.coerceAtLeast(0L)
            val minimumTarget = card.minimumPaymentCents.coerceAtLeast(0L)
            val coversStatement = statementTarget > 0L && suggested >= statementTarget
            val coversMinimum = suggested >= minimumTarget

            CardPaymentAllocation(
                cardId = card.id,
                cardName = card.name,
                suggestedAmountCents = suggested,
                daysUntilDue = daysUntilDue,
                annualInterestRateBps = card.annualInterestRateBps,
                coversStatementBalance = coversStatement,
                coversMinimumPayment = coversMinimum,
                reason = buildReason(card, suggested, coversStatement, coversMinimum, daysUntilDue),
            )
        }

        val totalAllocated = availableBudgetCents - remaining
        val topCard = allocations.first()
        val summary = buildSummary(strategy, topCard)

        return DebtPaymentPlan(
            strategy = strategy,
            availableBudgetCents = availableBudgetCents,
            totalAllocatedCents = totalAllocated,
            remainingBudgetCents = remaining,
            summary = summary,
            allocations = allocations,
        )
    }

    private fun orderCards(
        cards: List<CreditCard>,
        strategy: DebtStrategyType,
        referenceDate: LocalDate,
    ): List<CreditCard> = when (strategy) {
        DebtStrategyType.AVALANCHE -> cards.sortedWith(
            compareByDescending<CreditCard> { it.annualInterestRateBps }
                .thenBy { BillingCycleDates.daysUntil(it.paymentDueDay, referenceDate) }
                .thenByDescending { it.effectivePayableCents() },
        )

        DebtStrategyType.SNOWBALL -> cards.sortedWith(
            compareBy<CreditCard> { it.effectivePayableCents() }
                .thenBy { BillingCycleDates.daysUntil(it.paymentDueDay, referenceDate) }
                .thenByDescending { it.annualInterestRateBps },
        )

        DebtStrategyType.DUE_DATE_URGENCY -> cards.sortedWith(
            compareBy<CreditCard> { BillingCycleDates.daysUntil(it.paymentDueDay, referenceDate) }
                .thenByDescending { it.annualInterestRateBps }
                .thenByDescending { it.effectivePayableCents() },
        )
    }

    private fun CreditCard.effectivePayableCents(): Long =
        maxOf(currentBalanceCents, statementBalanceCents).coerceAtLeast(0L)

    private fun buildReason(
        card: CreditCard,
        suggestedCents: Long,
        coversStatement: Boolean,
        coversMinimum: Boolean,
        daysUntilDue: Int,
    ): String {
        val rateText = MoneyFormatter.formatInterestRateBps(card.annualInterestRateBps)
        return when {
            suggestedCents == 0L -> "Presupuesto insuficiente tras cubrir pagos prioritarios."
            coversStatement -> "Cubre el pago para no generar intereses y evita cargos de $rateText anual."
            coversMinimum -> "Cubre el pago mínimo (vence en $daysUntilDue días) y reduce saldo con tasa de $rateText anual."
            else -> "Abono parcial prioritario hacia el mínimo (vence en $daysUntilDue días)."
        }
    }

    private fun buildSummary(
        strategy: DebtStrategyType,
        topAllocation: CardPaymentAllocation,
    ): String {
        val rateText = MoneyFormatter.formatInterestRateBps(topAllocation.annualInterestRateBps)
        return when (strategy) {
            DebtStrategyType.AVALANCHE ->
                "Prioriza ${topAllocation.cardName} por tener el interés anual más alto ($rateText) y pago en ${topAllocation.daysUntilDue} días."

            DebtStrategyType.SNOWBALL ->
                "Prioriza ${topAllocation.cardName} por tener el saldo más pequeño para liquidarla primero."

            DebtStrategyType.DUE_DATE_URGENCY ->
                "Prioriza ${topAllocation.cardName} por vencer en ${topAllocation.daysUntilDue} días."
        }
    }
}

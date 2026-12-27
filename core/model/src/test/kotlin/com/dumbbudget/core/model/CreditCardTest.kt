package com.dumbbudget.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CreditCardTest {

    @Test
    fun `utilizationRatio calculates exact bounded ratio`() {
        val card = CreditCard(
            id = "card-1",
            name = "Banamex Oro",
            creditLimitCents = 1_000_000L,
            currentBalanceCents = 450_000L,
            statementBalanceCents = 450_000L,
            minimumPaymentCents = 45_000L,
            cutoffDay = 15,
            paymentDueDay = 5,
            annualInterestRateBps = 6200,
        )

        assertEquals(0.45f, card.utilizationRatio, 0.0001f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `invalid paymentDueDay throws IllegalArgumentException`() {
        CreditCard(
            id = "card-invalid",
            name = "Invalid",
            creditLimitCents = 100_000L,
            currentBalanceCents = 0L,
            statementBalanceCents = 0L,
            minimumPaymentCents = 0L,
            cutoffDay = 10,
            paymentDueDay = 32,
            annualInterestRateBps = 3500,
        )
    }
}

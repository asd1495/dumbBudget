package com.dumbbudget.core.common

import com.dumbbudget.core.common.money.MoneyFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.math.BigDecimal

class MoneyFormatterTest {

    @Test
    fun `parseAmountToCents parses exact decimals and comma separators`() {
        assertEquals(12_550L, MoneyFormatter.parseAmountToCents("125.50"))
        assertEquals(125_050L, MoneyFormatter.parseAmountToCents("1,250.5"))
        assertEquals(4_000L, MoneyFormatter.parseAmountToCents(" 40 "))
        assertEquals(100L, MoneyFormatter.parseAmountToCents("0.999"))
        assertEquals(0L, MoneyFormatter.parseAmountToCents("0", allowZero = true))
    }

    @Test
    fun `parseAmountToCents rejects invalid or non-positive inputs`() {
        assertNull(MoneyFormatter.parseAmountToCents(""))
        assertNull(MoneyFormatter.parseAmountToCents("   "))
        assertNull(MoneyFormatter.parseAmountToCents("abc"))
        assertNull(MoneyFormatter.parseAmountToCents("-10.00"))
        assertNull(MoneyFormatter.parseAmountToCents("0"))
        assertNull(MoneyFormatter.parseAmountToCents("0.00"))
    }

    @Test
    fun `bigDecimal and cents conversions are exact`() {
        assertEquals(BigDecimal("199.99"), MoneyFormatter.centsToBigDecimal(19_999L))
        assertEquals(19_999L, MoneyFormatter.bigDecimalToCents(BigDecimal("199.99")))
        assertEquals("62%", MoneyFormatter.formatInterestRateBps(6200))
        assertEquals("45.75%", MoneyFormatter.formatInterestRateBps(4575))
    }

    @Test
    fun `parseInterestRateToBps parses exact basis points and rejects invalid rates`() {
        assertEquals(6200, MoneyFormatter.parseInterestRateToBps("62"))
        assertEquals(4575, MoneyFormatter.parseInterestRateToBps("45.75%"))
        assertEquals(0, MoneyFormatter.parseInterestRateToBps("0"))
        assertNull(MoneyFormatter.parseInterestRateToBps(""))
        assertNull(MoneyFormatter.parseInterestRateToBps("-5"))
        assertNull(MoneyFormatter.parseInterestRateToBps("abc"))
        assertNull(MoneyFormatter.parseInterestRateToBps("600"))
    }
}

package com.expensetracker.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun parsesWholeAndDecimalAmounts() {
        assertEquals(2500L, Money.parseAgorot("25"))
        assertEquals(2550L, Money.parseAgorot("25.5"))
        assertEquals(2550L, Money.parseAgorot("25.50"))
        assertEquals(2550L, Money.parseAgorot("25,50"))
        assertEquals(5L, Money.parseAgorot("0.05"))
        assertEquals(2500L, Money.parseAgorot("  25  "))
    }

    @Test
    fun rejectsInvalidAmounts() {
        assertEquals(AmountResult.Empty, Money.parse(""))
        assertEquals(AmountResult.NotPositive, Money.parse("0"))
        assertEquals(AmountResult.NotPositive, Money.parse("0.00"))
        assertEquals(AmountResult.NotPositive, Money.parse("-5"))
        assertEquals(AmountResult.TooManyDecimals, Money.parse("1.234"))
        assertEquals(AmountResult.NotANumber, Money.parse("abc"))
        assertEquals(AmountResult.NotANumber, Money.parse("1.2.3"))
        assertEquals(AmountResult.TooLarge, Money.parse("999999999999999"))
        assertNull(Money.parseAgorot("12a"))
    }

    @Test
    fun formatsWithThousandsSeparatorAndTwoDecimals() {
        assertEquals("0.05 ש״ח", Money.format(5))
        assertEquals("25.50 ש״ח", Money.format(2550))
        assertEquals("1,234.50 ש״ח", Money.format(123450))
        assertEquals("1,000,000.00 ש״ח", Money.format(100_000_000))
    }

    @Test
    fun inputTextRoundTrips() {
        assertEquals("1234.50", Money.toInputText(123450))
        assertEquals(123450L, Money.parseAgorot(Money.toInputText(123450)))
    }
}

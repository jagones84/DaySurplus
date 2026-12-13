package com.daysurp.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class AmountInputTest {

    @Test
    fun parsesDotDecimalSeparator() {
        assertEquals(12.5, parseAmount("12.5")!!, 0.0001)
    }

    @Test
    fun parsesCommaDecimalSeparatorTypedOnALocalisedKeyboard() {
        assertEquals(12.5, parseAmount("12,5")!!, 0.0001)
        assertEquals(4057.0, parseAmount("4057,00")!!, 0.0001)
    }

    @Test
    fun rejectsIncompleteOrInvalidInput() {
        assertNull(parseAmount(""))
        assertNull(parseAmount("."))
        assertNull(parseAmount(","))
        assertNull(parseAmount("abc"))
        assertNull(parseAmount("1.2.3"))
    }

    @Test
    fun sanitizeKeepsOnlyTheFirstDecimalSeparator() {
        assertEquals("12.5", sanitizeAmountInput("12.5"))
        assertEquals("12,5", sanitizeAmountInput("12,5"))
        assertEquals("1234", sanitizeAmountInput("1 234"))
        assertEquals("12.34", sanitizeAmountInput("12.3.4"))
        assertEquals("125", sanitizeAmountInput("-12x5"))
    }

    @Test
    fun formatsWholeAmountsWithoutTrailingZeros() {
        assertEquals("40", formatAmountInput(40.0))
        assertEquals("4057", formatAmountInput(4057.0))
    }

    @Test
    fun formatsFractionalAmountsWithTheLocaleSeparator() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ITALY)
            assertEquals("12,5", formatAmountInput(12.5))
            assertEquals("12,35", formatAmountInput(12.345))
            assertEquals("40", formatAmountInput(40.0))

            Locale.setDefault(Locale.US)
            assertEquals("12.5", formatAmountInput(12.5))
        } finally {
            Locale.setDefault(original)
        }
    }

    @Test
    fun formatsNonFiniteAmountsAsEmpty() {
        assertEquals("", formatAmountInput(Double.NaN))
        assertEquals("", formatAmountInput(Double.POSITIVE_INFINITY))
    }

    @Test
    fun formattedAmountsRoundTripThroughParse() {
        val original = Locale.getDefault()
        try {
            Locale.setDefault(Locale.ITALY)
            assertEquals(12.5, parseAmount(formatAmountInput(12.5))!!, 0.0001)
            assertEquals(1234.0, parseAmount(formatAmountInput(1234.0))!!, 0.0001)
        } finally {
            Locale.setDefault(original)
        }
    }
}

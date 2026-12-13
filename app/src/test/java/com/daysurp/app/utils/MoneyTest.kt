package com.daysurp.app.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MoneyTest {

    @Test
    fun convertsDecimalsToWholeCents() {
        assertEquals(1234L, 12.34.toMinorUnits())
        assertEquals(0L, 0.0.toMinorUnits())
        assertEquals(-1234L, (-12.34).toMinorUnits())
    }

    @Test
    fun roundsHalfAwayFromZero() {
        assertEquals(1235L, 12.345.toMinorUnits())
        assertEquals(1234L, 12.344.toMinorUnits())
        assertEquals(-1235L, (-12.345).toMinorUnits())
    }

    @Test
    fun nonFiniteValuesBecomeZeroInsteadOfCrashing() {
        assertEquals(0L, Double.NaN.toMinorUnits())
        assertEquals(0L, Double.POSITIVE_INFINITY.toMinorUnits())
    }

    @Test
    fun roundTripThroughMinorUnitsIsStable() {
        val cents = 4057.00.toMinorUnits()
        assertEquals(405700L, cents)
        assertEquals(4057.00, cents.toMajorUnits(), 0.0)
    }

    @Test
    fun accumulatingInMinorUnitsIsExactWhereDoublesAreNot() {
        // The product of this app: the daily surplus is added to the running total
        // once per day for the whole retention window.
        val daily = 0.07

        var minorTotal = 0L
        repeat(900) { minorTotal += daily.toMinorUnits() }

        assertEquals(6300L, minorTotal)
        assertEquals(63.00, minorTotal.toMajorUnits(), 0.0)

        // Why the minor-unit path exists: the same arithmetic in binary floating
        // point is not exact.
        assertNotEquals(0.3, 0.1 + 0.2, 0.0)
    }

    @Test
    fun addingAndSubtractingRoundTripsExactly() {
        var total = 4057.00.toMinorUnits()
        val amounts = listOf(12.34, 0.01, 999.99, 0.07, 1.11)
        amounts.forEach { total += it.toMinorUnits() }
        amounts.forEach { total -= it.toMinorUnits() }

        assertEquals(405700L, total)
    }
}

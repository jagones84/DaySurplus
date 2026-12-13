package com.daysurp.app.utils

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Money helpers.
 *
 * Amounts are entered and shown with two decimals, so any value the app *accumulates*
 * is held as integer minor units (cents) and converted back to a decimal only at the
 * display boundary. IEEE-754 `Double` cannot represent most decimal fractions exactly
 * (`0.1 + 0.2 != 0.3`), and the daily surplus is added to the running total once per day
 * for the whole retention window — 900 times by default — so accumulating in binary
 * floating point is a correctness defect, not a style preference.
 *
 * The conversion goes through [BigDecimal.valueOf], which reads the value's canonical
 * decimal form. Rounding the raw binary value instead would mis-round the exact halves
 * a user can type: `12.345` is stored slightly below `12.345`, so naive scaling yields
 * 1234 cents where the user means 1235.
 *
 * The persisted `Double` fields are still written, rounded to whole cents, so a store
 * written by this version stays readable by the previous one.
 */

/** Number of minor units (cents) in one major unit. */
const val MINOR_UNITS_PER_UNIT = 100L

private val MAX_MINOR_UNITS: BigDecimal = BigDecimal.valueOf(Long.MAX_VALUE)
private val MIN_MINOR_UNITS: BigDecimal = MAX_MINOR_UNITS.negate()

/**
 * Converts a monetary decimal to integer minor units, rounding half away from zero.
 *
 * A value that is not finite maps to `0`. Values too large for [Long] saturate instead
 * of wrapping, so a positive amount can never turn into a negative total.
 */
fun Double.toMinorUnits(): Long {
    if (!isFinite()) return 0L

    val minor = BigDecimal.valueOf(this)
        .movePointRight(2)
        .setScale(0, RoundingMode.HALF_UP)

    return when {
        minor > MAX_MINOR_UNITS -> Long.MAX_VALUE
        minor < MIN_MINOR_UNITS -> Long.MIN_VALUE
        else -> minor.toLong()
    }
}

/** Converts integer minor units back to a monetary decimal for display. */
fun Long.toMajorUnits(): Double = this.toDouble() / MINOR_UNITS_PER_UNIT

/**
 * Canonical form of a monetary decimal: the nearest whole cent.
 *
 * Use it on every value that is about to be persisted, so stored entries and the
 * running total are derived from the same rounding.
 */
fun Double.roundToCents(): Double = toMinorUnits().toMajorUnits()

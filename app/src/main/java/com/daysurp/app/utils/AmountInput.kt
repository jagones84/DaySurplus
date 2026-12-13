package com.daysurp.app.utils

import java.text.NumberFormat

/**
 * Parsing and rendering helpers for monetary text input.
 *
 * A Compose text field hands back exactly what the user typed, including the
 * decimal separator of the device locale. [String.toDoubleOrNull] only accepts
 * the dot, so "12,50" typed on an Italian, German or French keyboard would be
 * rejected as invalid even though it is the correct local notation. These
 * helpers normalise the separator and keep the field content to one
 * well-formed number.
 */

private const val DECIMAL_DOT = '.'
private const val DECIMAL_COMMA = ','

/**
 * Keeps digits and at most one decimal separator, dropping everything else
 * (extra separators, whitespace, grouping characters, signs).
 */
fun sanitizeAmountInput(raw: String): String {
    val builder = StringBuilder(raw.length)
    var separatorSeen = false
    for (character in raw) {
        when {
            character.isDigit() -> builder.append(character)
            (character == DECIMAL_DOT || character == DECIMAL_COMMA) && !separatorSeen -> {
                separatorSeen = true
                builder.append(character)
            }
        }
    }
    return builder.toString()
}

/**
 * Parses a locale-tolerant decimal amount.
 *
 * @return the parsed value when [raw] represents a finite number, otherwise null.
 */
fun parseAmount(raw: String): Double? {
    val normalised = raw.trim().replace(DECIMAL_COMMA, DECIMAL_DOT)
    if (normalised.isEmpty() || normalised == DECIMAL_DOT.toString()) {
        return null
    }
    return normalised.toDoubleOrNull()?.takeIf { it.isFinite() }
}

/**
 * Renders a monetary value for an editable amount field.
 *
 * Uses the device locale's decimal separator so an Italian keyboard round-trips
 * "12,5", and drops trailing zeros so the raw `Double.toString()` "40.0" becomes
 * "40". Grouping separators are suppressed because [sanitizeAmountInput] strips a
 * typed thousands separator anyway and a grouped field is harder to edit.
 *
 * @return the editable text, or an empty string when [value] is not finite.
 */
fun formatAmountInput(value: Double): String {
    if (!value.isFinite()) {
        return ""
    }
    val format = NumberFormat.getNumberInstance().apply {
        maximumFractionDigits = 2
        minimumFractionDigits = 0
        isGroupingUsed = false
    }
    return format.format(value.roundToCents())
}

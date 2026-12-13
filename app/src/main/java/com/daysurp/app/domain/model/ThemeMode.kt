package com.daysurp.app.domain.model

/**
 * How the app resolves its colour scheme.
 *
 * [DARK] is the default: the palette was designed dark first, and a daily surplus
 * tracker is typically opened in the evening. [SYSTEM] follows the device setting and
 * [LIGHT] overrides it.
 */
enum class ThemeMode(val storageKey: String) {
    SYSTEM("system"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        val DEFAULT: ThemeMode = DARK

        /** Resolves a persisted value; an absent or unknown key falls back to [DEFAULT]. */
        fun fromStorageKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: DEFAULT
    }
}

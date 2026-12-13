package com.daysurp.app.testing

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * In-memory [DataStore] for JVM unit tests.
 *
 * The real `PreferenceDataStoreFactory` persists by atomically renaming a
 * `*.tmp` file over the target. Java's `File.renameTo` cannot overwrite an
 * existing file on Windows, so the second and every later write throws
 * "Unable to rename ... multiple instances of DataStore for this file" — the
 * DataStore-backed tests were therefore red on Windows for reasons that have
 * nothing to do with the code under test.
 *
 * This implementation keeps the same contract (get, and atomic
 * read-modify-write through `updateData`) without touching the filesystem, so
 * the tests exercise the repository logic, the preference keys and the JSON
 * (de)serialisation deterministically on every platform.
 */
class InMemoryPreferencesDataStore : DataStore<Preferences> {

    private val state = MutableStateFlow(emptyPreferences())
    private val mutex = Mutex()

    override val data: Flow<Preferences> = state.asStateFlow()

    /**
     * Serialises the read-modify-write cycle, mirroring the atomicity guarantee the
     * real DataStore gives. Without the mutex two concurrent writers can both read
     * the same snapshot and the second write silently discards the first one.
     */
    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
        mutex.withLock {
            transform(state.value).also { state.value = it }
        }
}

/** Creates a fresh in-memory store; call once per test. */
fun createTestDataStore(): DataStore<Preferences> = InMemoryPreferencesDataStore()

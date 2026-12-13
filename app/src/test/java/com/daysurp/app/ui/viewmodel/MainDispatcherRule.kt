package com.daysurp.app.ui.viewmodel

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Swaps `Dispatchers.Main` for a test dispatcher for the duration of a test.
 *
 * The default is [UnconfinedTestDispatcher] for tests that drive coroutines through a
 * virtual clock. Tests whose code under test collects flows on real dispatchers (for
 * example a repository using `flowOn(Dispatchers.Default)`) must pass a real
 * dispatcher such as [Dispatchers.Default] instead, otherwise the work never runs
 * while the virtual clock is advanced.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: CoroutineDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {

    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

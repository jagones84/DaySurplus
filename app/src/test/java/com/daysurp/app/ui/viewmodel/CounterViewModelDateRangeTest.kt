package com.daysurp.app.ui.viewmodel

import com.daysurp.app.data.CounterDataRepository
import com.daysurp.app.domain.createNormalizedDateRange
import com.daysurp.app.domain.model.Transaction
import com.daysurp.app.domain.presetDateRange
import com.daysurp.app.testing.createTestDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit

/**
 * `CounterDataRepository` collects its flows on `Dispatchers.Default`, so the
 * view-model state converges on a real dispatcher rather than on a virtual clock.
 * These tests therefore run the main dispatcher on [Dispatchers.Default] and wait on
 * the observable state with a bounded real-time timeout.
 *
 * Dates are expressed relative to "now" on purpose: `recordTransaction` trims entries
 * older than the 900-day retention window, so hard-coded calendar dates make these
 * tests fail on their own as the clock moves past them.
 */
class CounterViewModelDateRangeTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule(Dispatchers.Default)

    @Test
    fun updateDateRangeFilter_exposesNormalizedRangeAndFiltersGroupedTransactions() = runBlocking {
        val repository = buildRepository()
        val viewModel = CounterViewModel(repository)
        val windowStart = daysAgo(20)
        val windowEnd = daysAgo(10)
        val outsideWindow = daysAgo(40)

        repository.addTransaction(Transaction(amount = -20.0, date = windowStart, description = "pizza", category = "Food"))
        repository.addTransaction(Transaction(amount = 100.0, date = windowEnd, description = "salary", category = "Salary"))
        repository.addTransaction(Transaction(amount = -50.0, date = outsideWindow, description = "old", category = "Shopping"))

        viewModel.updateDateRangeFilter(startEpochMs = windowStart, endEpochMs = windowEnd)

        val expected = createNormalizedDateRange(windowStart, windowEnd)
        val range = withTimeout(TIMEOUT_MS) {
            viewModel.dateRangeFilter.first { it == expected }
        }
        val grouped = withTimeout(TIMEOUT_MS) {
            viewModel.groupedTransactions.first { state ->
                state.incomeGroups.map { it.category } == listOf("Salary") &&
                    state.expenseGroups.map { it.category } == listOf("Food")
            }
        }

        assertEquals(expected, range)
        assertEquals(listOf("Salary"), grouped.incomeGroups.map { it.category })
        assertEquals(listOf("Food"), grouped.expenseGroups.map { it.category })
    }

    @Test
    fun applyAnalysisWindow_updatesSharedRangeAndFiltersToWindow() = runBlocking {
        val repository = buildRepository()
        val viewModel = CounterViewModel(repository)
        // The window is anchored ten days back so it differs from the default
        // "last 30 days from today" range; applying it is therefore a real state
        // change rather than a no-op that the repository never re-emits.
        val now = daysAgo(10)
        val inWindowDate = daysAgo(15)
        val outOfWindowDate = daysAgo(80)

        repository.addTransaction(Transaction(amount = -20.0, date = inWindowDate, description = "recent", category = "Food"))
        repository.addTransaction(Transaction(amount = -50.0, date = outOfWindowDate, description = "old", category = "Shopping"))

        viewModel.applyAnalysisWindow(days = 30, now = now)

        val expected = presetDateRange(days = 30, now = now)
        val range = withTimeout(TIMEOUT_MS) {
            viewModel.dateRangeFilter.first { it == expected }
        }
        val grouped = withTimeout(TIMEOUT_MS) {
            viewModel.groupedTransactions.first { state ->
                state.expenseGroups.map { it.category } == listOf("Food")
            }
        }

        assertEquals(expected, range)
        assertEquals(listOf("Food"), grouped.expenseGroups.map { it.category })
    }

    private fun buildRepository(): CounterDataRepository =
        CounterDataRepository(createTestDataStore())

    private fun daysAgo(days: Long): Long = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(days)

    private companion object {
        const val TIMEOUT_MS = 5_000L
    }
}

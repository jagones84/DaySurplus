package com.daysurp.app.data

import com.daysurp.app.domain.createNormalizedDateRange
import com.daysurp.app.testing.createTestDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DateRangeFilterRepositoryTest {

    @Test
    fun dateRange_defaultsToRecentWindowWhenUnset() = runBlocking {
        val repository = buildRepository()

        val range = repository.dateRangeFilter.first()

        assertTrue(range.endEpochMs >= range.startEpochMs)
    }

    @Test
    fun updateDateRange_persistsNormalizedBounds() = runBlocking {
        val repository = buildRepository()
        val expected = createNormalizedDateRange(
            startEpochMs = 1_718_265_600_000L,
            endEpochMs = 1_718_006_400_000L
        )

        repository.updateDateRangeFilter(
            startEpochMs = 1_718_265_600_000L,
            endEpochMs = 1_718_006_400_000L
        )

        val range = repository.dateRangeFilter.first()

        assertEquals(expected.startEpochMs, range.startEpochMs)
        assertEquals(expected.endEpochMs, range.endEpochMs)
    }

    private fun buildRepository(): CounterDataRepository =
        CounterDataRepository(createTestDataStore())
}

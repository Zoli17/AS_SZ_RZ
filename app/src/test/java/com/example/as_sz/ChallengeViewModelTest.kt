package com.example.as_sz

import java.io.IOException
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChallengeViewModelTest {
    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test
    fun newSavedGameUpdatesChallengeWithoutManualRefresh() = runTest {
        val source = FakeSource()
        val instant = Instant.parse("2026-12-07T12:00:00Z")
        val model = ChallengeViewModel(source, { instant }, { ZoneId.of("UTC") })
        runCurrent()
        assertFalse(model.uiState.value.isLoading)
        source.games.value = listOf(ChallengeGame(instant.toEpochMilli(), 10, 8))
        runCurrent()
        assertTrue(model.uiState.value.progress.qualifiedToday)
        assertEquals(1, model.uiState.value.progress.completedDays)
    }

    @Test
    fun midnightRefreshKeepsYesterdayButMissedDayResetsProgress() = runTest {
        val source = FakeSource()
        var instant = Instant.parse("2026-12-07T23:59:00Z")
        source.games.value = listOf(ChallengeGame(instant.toEpochMilli(), 10, 8))
        val model = ChallengeViewModel(source, { instant }, { ZoneId.of("UTC") })
        runCurrent()
        assertTrue(model.uiState.value.progress.qualifiedToday)
        instant = Instant.parse("2026-12-08T00:01:00Z")
        model.refreshIfNeeded()
        runCurrent()
        assertFalse(model.uiState.value.progress.qualifiedToday)
        assertEquals(1, model.uiState.value.progress.completedDays)
        instant = Instant.parse("2026-12-09T00:01:00Z")
        model.refreshIfNeeded()
        runCurrent()
        assertEquals(0, model.uiState.value.progress.completedDays)
    }

    @Test
    fun unchangedDayDoesNotResubscribeButTimeZoneChangeDoes() = runTest {
        val source = FakeSource()
        val instant = Instant.parse("2026-12-06T23:30:00Z")
        var zone = ZoneId.of("UTC")
        source.games.value = listOf(ChallengeGame(instant.toEpochMilli(), 10, 8))
        val model = ChallengeViewModel(source, { instant }, { zone })
        runCurrent()
        model.refreshIfNeeded()
        runCurrent()
        assertEquals(1, source.requests.size)
        zone = ZoneId.of("Europe/Bratislava")
        model.refreshIfNeeded()
        runCurrent()
        assertEquals(2, source.requests.size)
        assertTrue(model.uiState.value.progress.qualifiedToday)
        assertEquals(Instant.parse("2026-11-29T23:00:00Z").toEpochMilli(), source.requests.last())
    }

    @Test
    fun failedQueryCanRetry() = runTest {
        val source = FakeSource()
        source.fail = true
        val model = ChallengeViewModel(source, { Instant.parse("2026-12-07T12:00:00Z") }, { ZoneId.of("UTC") })
        runCurrent()
        assertEquals("Výzvu sa nepodarilo načítať.", model.uiState.value.error)
        source.fail = false
        model.refresh()
        runCurrent()
        assertNull(model.uiState.value.error)
        assertFalse(model.uiState.value.isLoading)
    }

    private class FakeSource : ChallengeDataSource {
        val games = MutableStateFlow<List<ChallengeGame>>(emptyList())
        val requests = mutableListOf<Long>()
        var fail = false
        override fun observeChallengeGames(sinceMillis: Long): Flow<List<ChallengeGame>> {
            requests += sinceMillis
            return if (fail) flow { throw IOException("query failed") } else games
        }
    }
}

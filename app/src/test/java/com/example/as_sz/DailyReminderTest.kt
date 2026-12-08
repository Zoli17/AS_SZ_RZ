package com.example.as_sz

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyReminderTest {
    private val zone = ZoneId.of("Europe/Bratislava")
    private val today = LocalDate.of(2026, 12, 8)
    private fun at(hour: Int) = today.atTime(hour, 0).atZone(zone).toInstant()
    private fun game(time: Instant, correct: Int = 0) = ChallengeGame(time.toEpochMilli(), 10, correct)

    @Test fun noGameInEveningNeedsReminder() {
        assertEquals(today, dailyReminderDay(at(18), zone, emptyList(), null))
        assertEquals(today, dailyReminderDay(at(21), zone, emptyList(), null))
    }

    @Test fun morningAndNightAreQuiet() {
        for (hour in listOf(0, 8, 17, 22, 23)) {
            assertNull(dailyReminderDay(at(hour), zone, emptyList(), null))
        }
    }

    @Test fun completedGameEvenWithPoorScoreSuppressesReminder() {
        assertNull(dailyReminderDay(at(19), zone, listOf(game(at(10))), null))
    }

    @Test fun yesterdayGameDoesNotSuppressToday() {
        val yesterday = today.minusDays(1).atTime(20, 0).atZone(zone).toInstant()
        assertEquals(today, dailyReminderDay(at(19), zone, listOf(game(yesterday, 10)), null))
    }

    @Test fun onlyOneReminderPerLocalDay() {
        assertNull(dailyReminderDay(at(19), zone, emptyList(), today.toString()))
        assertEquals(today, dailyReminderDay(at(19), zone, emptyList(), today.minusDays(1).toString()))
    }

    @Test fun futureGameIsIgnored() {
        assertEquals(today, dailyReminderDay(at(19), zone, listOf(game(at(20))), null))
    }

    @Test fun localDayRatherThanUtcDayDeterminesWhetherGameIsToday() {
        val shortlyAfterLocalMidnight = Instant.parse("2026-12-07T23:10:00Z")
        assertNull(dailyReminderDay(at(19), zone, listOf(game(shortlyAfterLocalMidnight)), null))
    }

    @Test fun changedTimeZoneChangesEveningWindow() {
        val instant = Instant.parse("2026-12-08T17:00:00Z")
        assertEquals(today, dailyReminderDay(instant, zone, emptyList(), null))
        assertNull(dailyReminderDay(instant, ZoneId.of("America/New_York"), emptyList(), null))
    }

    @Test fun summerTimeUsesLocalHour() {
        val instant = Instant.parse("2026-07-08T16:00:00Z")
        assertEquals(LocalDate.of(2026, 7, 8), dailyReminderDay(instant, zone, emptyList(), null))
    }
}

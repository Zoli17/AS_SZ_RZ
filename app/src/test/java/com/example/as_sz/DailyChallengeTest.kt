package com.example.as_sz

import java.time.LocalDate
import java.time.ZoneId
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyChallengeTest {
    private val zone = ZoneId.of("Europe/Bratislava")
    private val today = LocalDate.of(2026, 12, 7)

    @Test
    fun emptyHistoryHasNoProgress() {
        assertEquals(ChallengeProgress(), calculateChallengeProgress(emptyList(), today, zone))
    }

    @Test
    fun exactlyEightyPercentQualifiesButLowerScoreAndEmptyGameDoNot() {
        val qualified = calculateChallengeProgress(listOf(game(today, 4, 5)), today, zone)
        assertTrue(qualified.qualifiedToday)
        assertEquals(1, qualified.completedDays)
        val failed = calculateChallengeProgress(listOf(game(today, 79, 100), game(today, 0, 0)), today, zone)
        assertFalse(failed.qualifiedToday)
        assertTrue(failed.hasPlayedToday)
        assertEquals(0, failed.completedDays)
    }

    @Test
    fun manyGamesInOneDayCountAsOnlyOneDay() {
        val progress = calculateChallengeProgress(
            listOf(game(today, 2, 10), game(today, 8, 10), game(today, 10, 10)), today, zone
        )
        assertEquals(1, progress.completedDays)
        assertTrue(progress.qualifiedToday)
    }

    @Test
    fun yesterdayStreakIsKeptWhileTodayIsStillOpen() {
        val games = (1L..6L).map { game(today.minusDays(it)) } + game(today, 2, 10)
        val progress = calculateChallengeProgress(games, today, zone)
        assertEquals(6, progress.completedDays)
        assertFalse(progress.qualifiedToday)
        assertTrue(progress.hasPlayedToday)
    }

    @Test
    fun missingYesterdayResetsOldStreak() {
        val games = listOf(game(today.minusDays(2)), game(today.minusDays(3)))
        assertEquals(0, calculateChallengeProgress(games, today, zone).completedDays)
    }

    @Test
    fun qualifyingTodayStartsNewStreakAfterGap() {
        val games = listOf(game(today), game(today.minusDays(2)), game(today.minusDays(3)))
        assertEquals(1, calculateChallengeProgress(games, today, zone).completedDays)
    }

    @Test
    fun sevenConsecutiveDaysCompleteChallengeAndProgressIsCapped() {
        val games = (0L..10L).map { game(today.minusDays(it)) }
        val progress = calculateChallengeProgress(games, today, zone)
        assertEquals(7, progress.completedDays)
        assertTrue(progress.isCompleted)
    }

    @Test
    fun futureDayCannotCompleteToday() {
        assertEquals(ChallengeProgress(), calculateChallengeProgress(listOf(game(today.plusDays(1))), today, zone))
    }

    @Test
    fun localMidnightUsesSelectedTimeZone() {
        val nearMidnight = ChallengeGame(Instant.parse("2026-12-06T23:30:00Z").toEpochMilli(), 10, 8)
        assertTrue(calculateChallengeProgress(listOf(nearMidnight), today, zone).qualifiedToday)
        assertFalse(calculateChallengeProgress(listOf(nearMidnight), today, ZoneId.of("UTC")).qualifiedToday)
    }

    @Test
    fun consecutiveCalendarDaysWorkAcrossDaylightSavingChange() {
        val dstToday = LocalDate.of(2026, 3, 30)
        val games = (0L..2L).map { game(dstToday.minusDays(it)) }
        assertEquals(3, calculateChallengeProgress(games, dstToday, zone).completedDays)
    }

    @Test
    fun consecutiveDaysWorkAcrossYearBoundary() {
        val newYear = LocalDate.of(2027, 1, 1)
        assertEquals(2, calculateChallengeProgress(listOf(game(newYear), game(newYear.minusDays(1))), newYear, zone).completedDays)
    }

    private fun game(day: LocalDate, correct: Int = 8, total: Int = 10) = ChallengeGame(
        day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), total, correct
    )
}

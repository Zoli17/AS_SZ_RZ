package com.example.as_sz

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InactivityReminderTest {
    private val now = Instant.parse("2026-12-08T18:00:00Z")
    private val zone = ZoneId.of("Europe/Bratislava")
    private fun before(days: Long) = now.minus(Duration.ofDays(days)).toEpochMilli()
    private fun kind(activity: ReminderActivity, lastDay: String? = null, games: List<ChallengeGame> = emptyList()) =
        reminderKind(now, zone, games, lastDay, activity)

    @Test fun missingActivityIsNotAssumedToBeOld() {
        assertFalse(isAppInactive(now, ReminderActivity()))
        assertEquals(ReminderKind.DAILY, kind(ReminderActivity()))
    }

    @Test fun exactlySeventyTwoHoursQualifiesButOneMillisecondLessDoesNot() {
        assertTrue(isAppInactive(now, ReminderActivity(before(3))))
        assertFalse(isAppInactive(now, ReminderActivity(before(3) + 1)))
    }

    @Test fun recentlyOpenedAppUsesDailyReminder() {
        assertEquals(ReminderKind.DAILY, kind(ReminderActivity(before(1))))
    }

    @Test fun inactivityTakesPriorityOverDailyReminder() {
        assertEquals(ReminderKind.INACTIVITY, kind(ReminderActivity(before(3))))
    }

    @Test fun completedGameTodaySuppressesBothKindsEvenIfActivityTimestampIsOld() {
        val game = ChallengeGame(now.minusSeconds(60).toEpochMilli(), 10, 0)
        assertNull(kind(ReminderActivity(before(4)), games = listOf(game)))
    }

    @Test fun sameLocalDayAlreadyRemindedSuppressesBothKinds() {
        val today = now.atZone(zone).toLocalDate().toString()
        assertNull(kind(ReminderActivity(before(4)), today))
        assertNull(kind(ReminderActivity(before(1)), today))
    }

    @Test fun cooldownDoesNotFallBackToDailySpam() {
        assertNull(kind(ReminderActivity(before(10), before(1))))
        assertNull(kind(ReminderActivity(before(10), before(3) + 1)))
        assertEquals(ReminderKind.INACTIVITY, kind(ReminderActivity(before(10), before(3))))
    }

    @Test fun openingAppAgainStartsNewInactivityInterval() {
        assertFalse(inactivityReminderDue(now, zone, ReminderActivity(before(1), before(5))))
        assertEquals(ReminderKind.DAILY, kind(ReminderActivity(before(1), before(5))))
    }

    @Test fun futureUseOrReminderTimestampDoesNotTriggerEarly() {
        assertFalse(isAppInactive(now, ReminderActivity(now.plusSeconds(60).toEpochMilli())))
        assertFalse(inactivityReminderDue(now, zone, ReminderActivity(before(5), now.plusSeconds(60).toEpochMilli())))
    }

    @Test fun inactivityIsQuietOutsideEveningWindow() {
        val activity = ReminderActivity(before(5))
        val morning = Instant.parse("2026-12-08T08:00:00Z")
        assertNull(reminderKind(morning, zone, emptyList(), null, activity))
        val night = Instant.parse("2026-12-08T21:00:00Z")
        assertNull(reminderKind(night, zone, emptyList(), null, activity))
    }

    @Test fun eveningUsesPhoneTimeZone() {
        assertTrue(inactivityReminderDue(now, zone, ReminderActivity(before(4))))
        assertFalse(inactivityReminderDue(now, ZoneId.of("America/New_York"), ReminderActivity(before(4))))
    }

    @Test fun intervalIsElapsedSeventyTwoHoursAcrossSummerTimeChange() {
        val afterChange = Instant.parse("2026-10-25T18:00:00Z")
        val threeDaysBefore = afterChange.minus(Duration.ofHours(72)).toEpochMilli()
        assertTrue(isAppInactive(afterChange, ReminderActivity(threeDaysBefore)))
        assertFalse(isAppInactive(afterChange, ReminderActivity(threeDaysBefore + 1)))
    }
}

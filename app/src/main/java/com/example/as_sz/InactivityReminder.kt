package com.example.as_sz

import java.time.Duration
import java.time.Instant
import java.time.ZoneId

data class ReminderActivity(
    val lastAppUseMillis: Long? = null,
    val lastInactivityReminderMillis: Long? = null
)

enum class ReminderKind { DAILY, INACTIVITY }

private val INACTIVITY_INTERVAL: Duration = Duration.ofDays(3)

fun isAppInactive(now: Instant, activity: ReminderActivity): Boolean {
    val lastUse = activity.lastAppUseMillis ?: return false
    return Duration.between(Instant.ofEpochMilli(lastUse), now) >= INACTIVITY_INTERVAL
}

fun inactivityReminderDue(now: Instant, zone: ZoneId, activity: ReminderActivity): Boolean {
    if (!isAppInactive(now, activity) || now.atZone(zone).hour !in 18..21) return false
    val lastReminder = activity.lastInactivityReminderMillis ?: return true
    return Duration.between(Instant.ofEpochMilli(lastReminder), now) >= INACTIVITY_INTERVAL
}

fun reminderKind(
    now: Instant,
    zone: ZoneId,
    games: List<ChallengeGame>,
    lastReminderDay: String?,
    activity: ReminderActivity
): ReminderKind? {
    if (dailyReminderDay(now, zone, games, lastReminderDay) == null) return null
    if (isAppInactive(now, activity)) {
        return if (inactivityReminderDue(now, zone, activity)) ReminderKind.INACTIVITY else null
    }
    return ReminderKind.DAILY
}

package com.example.as_sz

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// Hodiny sú miestne: pripomíname večer, nie v noci. WorkManager nie je presný budík.
fun dailyReminderDay(
    now: Instant,
    zone: ZoneId,
    games: List<ChallengeGame>,
    lastReminderDay: String?
): LocalDate? {
    val localNow = now.atZone(zone)
    val today = localNow.toLocalDate()
    if (localNow.hour !in 18..21 || lastReminderDay == today.toString()) return null
    val playedToday = games.any {
        val finished = Instant.ofEpochMilli(it.finishedAtMillis)
        !finished.isAfter(now) && finished.atZone(zone).toLocalDate() == today
    }
    // Aj slabší výsledok je odohraný test; úspešnosť rieši samotná výzva.
    return if (playedToday) null else today
}

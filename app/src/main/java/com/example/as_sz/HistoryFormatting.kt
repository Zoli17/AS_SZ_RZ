package com.example.as_sz

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatHistoryDate(finishedAtMillis: Long): String =
    Instant.ofEpochMilli(finishedAtMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("d. M. yyyy HH:mm", Locale.forLanguageTag("sk-SK")))

fun formatHistoryDuration(durationMillis: Long): String {
    val seconds = durationMillis / 1_000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}

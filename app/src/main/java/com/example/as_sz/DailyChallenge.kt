package com.example.as_sz

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

data class ChallengeGame(
    val finishedAtMillis: Long,
    val totalQuestions: Int,
    val correctAnswers: Int
)

data class ChallengeProgress(
    val completedDays: Int = 0,
    val qualifiedToday: Boolean = false,
    val hasPlayedToday: Boolean = false
) {
    val isCompleted: Boolean
        get() = completedDays >= 7
}

data class ChallengeUiState(
    val progress: ChallengeProgress = ChallengeProgress(),
    val isLoading: Boolean = true,
    val error: String? = null
)

interface ChallengeDataSource {
    fun observeChallengeGames(sinceMillis: Long): Flow<List<ChallengeGame>>
}

fun calculateChallengeProgress(
    games: List<ChallengeGame>,
    today: LocalDate,
    zone: ZoneId
): ChallengeProgress {
    val playedDays = games.map {
        Instant.ofEpochMilli(it.finishedAtMillis).atZone(zone).toLocalDate()
    }.toSet()
    val qualifiedDays = games.filter {
        it.totalQuestions > 0 && it.correctAnswers.toLong() * 100 >= it.totalQuestions.toLong() * 80
    }.map {
        Instant.ofEpochMilli(it.finishedAtMillis).atZone(zone).toLocalDate()
    }.filter { !it.isAfter(today) }.toSet()

    val qualifiedToday = today in qualifiedDays
    var day = if (qualifiedToday) today else today.minusDays(1)
    var completedDays = 0
    while (day in qualifiedDays && completedDays < 7) {
        completedDays++
        day = day.minusDays(1)
    }
    return ChallengeProgress(completedDays, qualifiedToday, today in playedDays)
}

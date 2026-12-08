package com.example.as_sz

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

class DailyReminderWorker(context: Context, parameters: WorkerParameters) :
    CoroutineWorker(context, parameters) {

    override suspend fun doWork(): Result {
        return try {
            // Bez hotového profilu sa používateľ ešte nedostal k hraniu.
            if (ProfileRepository(applicationContext).profile.first().name.isBlank()) return Result.success()
            val now = Instant.now()
            val zone = ZoneId.systemDefault()
            val today = now.atZone(zone).toLocalDate()
            val reminders = DailyReminderRepository(applicationContext)  //poskytuje prístup k dátumu poslednej pripomienky v DataStore
            val history = QuizHistoryRepository(
                QuizHistoryDatabase.getInstance(applicationContext).quizHistoryDao()
            )  //poskytuje prístup k dokončeným hrám v Room
            val since = today.atStartOfDay(zone).toInstant().toEpochMilli()  //zaciatok dna
            val games = history.observeChallengeGames(since).first() //hry v ten den
            val day = dailyReminderDay(now, zone, games, reminders.lastReminderDay())
                ?: return Result.success()
            if (DailyReminderNotifications(applicationContext).send()) {
                reminders.markSent(day)
            }
            // Zamietnuté upozornenia nie sú chyba, kvôli ktorej treba opakovať prácu.
            Result.success()
        } catch (exception: Exception) {
            if (exception is CancellationException) throw exception
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}

package com.example.as_sz

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

object DailyReminderScheduler {
    const val WORK_NAME = "daily-challenge-reminder"

    fun schedule(context: Context, workName: String = WORK_NAME): androidx.work.Operation {
        val request = PeriodicWorkRequestBuilder<DailyReminderWorker>(1, TimeUnit.HOURS)
            .setInitialDelay(1, TimeUnit.HOURS)
            .build()
        return WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            workName, ExistingPeriodicWorkPolicy.KEEP, request
        )
    }
}

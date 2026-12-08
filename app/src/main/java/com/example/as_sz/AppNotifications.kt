package com.example.as_sz

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class AppNotifications(
    context: Context,
    private val channelId: String = RECORD_CHANNEL_ID
) : RecordNotificationSender {
    private val context = context.applicationContext
    private val manager = this.context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(NotificationChannel(
            channelId, "Rekordy maratónu", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Upozornenie pri prekonaní osobného rekordu v maratóne." })
    }

    fun hasPermission(): Boolean = ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED

    fun areRecordNotificationsEnabled(): Boolean = hasPermission() &&
        NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        manager.getNotificationChannel(channelId)?.importance != NotificationManager.IMPORTANCE_NONE

    fun recordIntent(quizId: String): Intent = Intent(context, MainActivity::class.java).apply {
        data = Uri.Builder().scheme("asquiz").authority("history").appendPath(quizId).build()
        putExtra(EXTRA_QUIZ_ID, quizId)
        flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }

    fun buildRecordNotification(quizId: String, score: Int): Notification {
        val openGame = PendingIntent.getActivity(
            context, 0, recordIntent(quizId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle("Nový rekord maratónu!")
            .setContentText("Správne odpovede: $score. Pozri si rozbor hry.")
            .setContentIntent(openGame)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .build()
    }

    @SuppressLint("MissingPermission")
    override fun notifyNewRecord(quizId: String, score: Int) {
        if (!areRecordNotificationsEnabled()) return
        try {
            NotificationManagerCompat.from(context).notify(
                quizId, RECORD_NOTIFICATION_ID, buildRecordNotification(quizId, score)
            )
        } catch (_: SecurityException) {
            // Povolenie mohlo byť odobraté medzi kontrolou a odoslaním.
        }
    }

    companion object {
        const val RECORD_CHANNEL_ID = "marathon_records"
        const val RECORD_NOTIFICATION_ID = 1001
        const val EXTRA_QUIZ_ID = "notification_quiz_id"
    }
}

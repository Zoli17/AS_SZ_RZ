package com.example.as_sz

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class DailyReminderNotifications(
    context: Context,
    private val channelId: String = CHANNEL_ID,
    private val tag: String = TAG
) {
    private val context = context.applicationContext
    private val manager = this.context.getSystemService(NotificationManager::class.java)

    init {
        manager.createNotificationChannel(NotificationChannel(
            channelId, "Denná výzva", NotificationManager.IMPORTANCE_DEFAULT
        ).apply { description = "Večerná pripomienka, ak dnes ešte nebol dokončený kvíz." })
    }

    @SuppressLint("MissingPermission")
    fun send(): Boolean {
        val compat = NotificationManagerCompat.from(context)  //správca, cez ktorého neskôr odošleme notifikáciu
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED || !compat.areNotificationsEnabled() ||
            manager.getNotificationChannel(channelId)?.importance == NotificationManager.IMPORTANCE_NONE
        ) return false //Pred odoslaním kontrolujeme povolenie aplikácie, zapnutie jej upozornení a konkrétny kanál Denná výzva.

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val openApp = PendingIntent.getActivity(
            context, NOTIFICATION_ID, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_notification_star)
            .setContentTitle("Dnešná výzva čaká")
            .setContentText("Dnes ešte nemáš dokončený kvíz. Pokračuj v 7-dňovej výzve!")
            .setContentIntent(openApp)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        return try {
            compat.notify(tag, NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    companion object {
        const val CHANNEL_ID = "daily_challenge"
        const val TAG = "daily-challenge-reminder"
        const val NOTIFICATION_ID = 1002
    }
}

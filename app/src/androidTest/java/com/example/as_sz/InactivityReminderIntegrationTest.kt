package com.example.as_sz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.core.app.ActivityScenario
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test

class InactivityReminderIntegrationTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val channel = "test-inactivity-${UUID.randomUUID()}"
    private val tag = "test-inactivity-tag-${UUID.randomUUID()}"

    @After fun cleanup() {
        manager.cancel(tag, InactivityReminderNotifications.NOTIFICATION_ID)
        manager.deleteNotificationChannel(channel)
    }

    @Test fun usageAndReminderTimestampsSurviveStoreRecreation() = runBlocking {
        val file = context.cacheDir.resolve("test-reminders-${UUID.randomUUID()}.preferences_pb")
        val firstJob = SupervisorJob()
        val secondJob = SupervisorJob()
        val day = LocalDate.of(2026, 12, 8)
        try {
            val firstStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(firstJob + Dispatchers.IO), produceFile = { file }
            )
            val first = DailyReminderRepository(firstStore)
            assertEquals(ReminderActivity(), first.activity())
            first.markAppUsed(1_000)
            first.markInactivityReminderSent(2_000, day)
            firstJob.cancelAndJoin()

            val secondStore = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(secondJob + Dispatchers.IO), produceFile = { file }
            )
            val second = DailyReminderRepository(secondStore)
            assertEquals(ReminderActivity(1_000, 2_000), second.activity())
            assertEquals(day.toString(), second.lastReminderDay())
            second.markAppUsed(3_000)
            assertEquals(ReminderActivity(3_000, 2_000), second.activity())
            assertEquals(day.toString(), second.lastReminderDay())
        } finally {
            firstJob.cancelAndJoin()
            secondJob.cancelAndJoin()
            file.delete()
        }
    }

    @Test fun resumingActivityRecordsUsage() = runBlocking {
        val startedAt = System.currentTimeMillis()
        ActivityScenario.launch<MainActivity>(Intent(context, MainActivity::class.java)).use {
            val repository = DailyReminderRepository(context)
            withTimeout(5_000) {
                while ((repository.activity().lastAppUseMillis ?: Long.MIN_VALUE) < startedAt) {
                    delay(50)
                }
            }
        }
    }

    @Test fun enabledInactivityReminderHasSeparateContentAndIdentity() {
        assumeTrue(AppNotifications(context).hasPermission())
        val notifications = InactivityReminderNotifications(context, channel, tag)
        assertTrue(notifications.send())
        val deadline = SystemClock.elapsedRealtime() + 3_000
        while (manager.activeNotifications.none { it.tag == tag } && SystemClock.elapsedRealtime() < deadline) {
            SystemClock.sleep(50)
        }
        val notification = manager.activeNotifications.single { it.tag == tag }.notification
        assertEquals(channel, notification.channelId)
        assertEquals("Ďalšie otázky čakajú", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(Notification.CATEGORY_REMINDER, notification.category)
        assertTrue(notification.contentIntent.isImmutable)
        assertEquals(context.packageName, notification.contentIntent.creatorPackage)
        assertTrue(notifications.send())
        assertEquals(1, manager.activeNotifications.count { it.tag == tag })
        assertTrue(InactivityReminderNotifications.NOTIFICATION_ID != DailyReminderNotifications.NOTIFICATION_ID)
    }

    @Test fun blockedInactivityChannelDoesNotReportDelivery() {
        manager.createNotificationChannel(NotificationChannel(channel, "Test", NotificationManager.IMPORTANCE_NONE))
        assertFalse(InactivityReminderNotifications(context, channel, tag).send())
    }

    @Test fun deniedPermissionDoesNotReportDelivery() {
        assumeFalse(AppNotifications(context).hasPermission())
        assertFalse(InactivityReminderNotifications(context, channel, tag).send())
        assertFalse(manager.activeNotifications.any { it.tag == tag })
    }
}

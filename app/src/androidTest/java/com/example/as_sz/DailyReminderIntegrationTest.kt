package com.example.as_sz

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.ListenableWorker
import androidx.work.WorkManager
import androidx.work.testing.TestListenableWorkerBuilder
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test

class DailyReminderIntegrationTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val channel = "test-daily-${UUID.randomUUID()}"
    private val tag = "test-daily-tag-${UUID.randomUUID()}"
    private val workName = "test-daily-work-${UUID.randomUUID()}"

    @After fun cleanup() {
        if (manager.activeNotifications.any { it.notification.channelId == channel }) {
            manager.cancel(tag, DailyReminderNotifications.NOTIFICATION_ID)
        }
        manager.deleteNotificationChannel(channel)
        WorkManager.getInstance(context).cancelUniqueWork(workName).result.get(10, TimeUnit.SECONDS)
    }

    @Test fun schedulingTwiceKeepsTheSamePeriodicWork() {
        DailyReminderScheduler.schedule(context, workName).result.get(10, TimeUnit.SECONDS)
        val workManager = WorkManager.getInstance(context)
        val first = workManager.getWorkInfosForUniqueWork(workName).get(10, TimeUnit.SECONDS).single()
        DailyReminderScheduler.schedule(context, workName).result.get(10, TimeUnit.SECONDS)
        val second = workManager.getWorkInfosForUniqueWork(workName).get(10, TimeUnit.SECONDS).single()
        assertEquals(first.id, second.id)
        assertFalse(second.state.isFinished)
    }

    @Test fun enabledReminderHasOwnChannelAndOpensApplication() {
        assumeTrue(AppNotifications(context).hasPermission())
        val notifications = DailyReminderNotifications(context, channel, tag)
        assertTrue(notifications.send())
        val active = manager.activeNotifications.single { it.notification.channelId == channel }
        val notification = active.notification
        assertEquals("Dnešná výzva čaká", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals(Notification.CATEGORY_REMINDER, notification.category)
        assertTrue(notification.contentIntent.isImmutable)
        assertEquals(context.packageName, notification.contentIntent.creatorPackage)
        assertEquals(tag, active.tag)
        assertEquals(DailyReminderNotifications.NOTIFICATION_ID, active.id)
        assertTrue(notifications.send())
        assertEquals(1, manager.activeNotifications.count { it.notification.channelId == channel })
    }

    @Test fun blockedChannelDoesNotReportDelivery() {
        manager.createNotificationChannel(notificationChannelForTest())
        assertFalse(DailyReminderNotifications(context, channel, tag).send())
    }

    private fun notificationChannelForTest() = android.app.NotificationChannel(
        channel, "Test vypnutého kanála", NotificationManager.IMPORTANCE_NONE
    )

    @Test fun deniedPermissionIsNotAWorkerFailure() = runBlocking {
        assumeFalse(AppNotifications(context).hasPermission())
        assertFalse(DailyReminderNotifications(context, channel, tag).send())
        val worker = TestListenableWorkerBuilder<DailyReminderWorker>(context).build()
        assertEquals(ListenableWorker.Result.success(), worker.doWork())
        assertFalse(manager.activeNotifications.any { it.notification.channelId == channel })
    }
}

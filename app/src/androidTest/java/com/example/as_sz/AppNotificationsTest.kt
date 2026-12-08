package com.example.as_sz

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Assume.assumeTrue
import org.junit.Assume.assumeFalse
import org.junit.Test

class AppNotificationsTest {
    private lateinit var context: Context
    private lateinit var manager: NotificationManager
    private lateinit var notifications: AppNotifications
    private val channelId = "test-record-${UUID.randomUUID()}"
    private val quizId = "test-quiz-${UUID.randomUUID()}"

    @Before fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        manager = context.getSystemService(NotificationManager::class.java)
        notifications = AppNotifications(context, channelId)
    }

    @After fun tearDown() {
        manager.cancel(quizId, AppNotifications.RECORD_NOTIFICATION_ID)
        manager.deleteNotificationChannel(channelId)
    }

    @Test
    fun contentAndImmutablePendingIntentReferToCorrectGame() {
        val notification = notifications.buildRecordNotification(quizId, 7)
        assertEquals(channelId, notification.channelId)
        assertEquals("Nový rekord maratónu!", notification.extras.getString(Notification.EXTRA_TITLE))
        assertTrue(notification.extras.getString(Notification.EXTRA_TEXT)!!.contains("7"))
        assertTrue(notification.contentIntent.isImmutable)
        assertTrue(notification.flags and Notification.FLAG_AUTO_CANCEL != 0)
        assertTrue(notification.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        val intent = notifications.recordIntent(quizId)
        assertEquals(MainActivity::class.java.name, intent.component!!.className)
        assertEquals(quizId, intent.getStringExtra(AppNotifications.EXTRA_QUIZ_ID))
        assertNotEquals(intent.data, notifications.recordIntent("another-game").data)
    }

    @Test
    fun grantedPermissionPostsOnlyOneNotificationForSameGame() {
        assumeTrue(notifications.hasPermission())
        assertTrue(notifications.areRecordNotificationsEnabled())
        notifications.notifyNewRecord(quizId, 7)
        notifications.notifyNewRecord(quizId, 7)
        val deadline = SystemClock.elapsedRealtime() + 3_000
        while (manager.activeNotifications.none { it.tag == quizId } && SystemClock.elapsedRealtime() < deadline) {
            SystemClock.sleep(50)
        }
        assertEquals(1, manager.activeNotifications.count { it.tag == quizId })
        assertEquals(channelId, manager.activeNotifications.first { it.tag == quizId }.notification.channelId)
    }

    @Test
    fun deniedPermissionDoesNotPostNotification() {
        assumeFalse(notifications.hasPermission())
        assertFalse(notifications.areRecordNotificationsEnabled())
        notifications.notifyNewRecord(quizId, 7)
        assertFalse(manager.activeNotifications.any { it.tag == quizId })
    }
}

package com.expensetracker.app.planner.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.media.AudioAttributes
import com.expensetracker.app.planner.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderSoundTest {

    private val app = RuntimeEnvironment.getApplication()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val task = TaskItem(id = 7, title = "להתקשר לדנה", dueAt = System.currentTimeMillis())

    private fun show(item: TaskItem = task): Notification {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        ReminderNotifier.show(app, item)
        return shadowOf(manager).allNotifications.single()
    }

    @Test
    fun ringingIsTheDefaultAndRingsLikeAnAlarmUntilTouched() {
        assertEquals(ReminderSound.RING, ReminderSoundSettings.get(app))
        val n = show()
        assertEquals("reminders_ring", n.channelId)
        assertTrue(n.flags and Notification.FLAG_INSISTENT != 0)
        assertEquals(Notification.CATEGORY_ALARM, n.category)
        val channel = manager.getNotificationChannel("reminders_ring")
        assertEquals(AudioAttributes.USAGE_ALARM, channel.audioAttributes.usage)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel.importance)
    }

    @Test
    fun normalAndSilentChoicesDoNotRing() {
        ReminderSoundSettings.set(app, ReminderSound.NORMAL)
        val normal = show()
        assertEquals("reminders", normal.channelId)
        assertEquals(0, normal.flags and Notification.FLAG_INSISTENT)

        manager.cancelAll()
        ReminderSoundSettings.set(app, ReminderSound.SILENT)
        val silent = show()
        assertEquals("reminders_silent", silent.channelId)
        assertEquals(0, silent.flags and Notification.FLAG_INSISTENT)
        assertNull(manager.getNotificationChannel("reminders_silent").sound)
        assertNotNull(manager.getNotificationChannel("reminders"))
    }

    @Test
    fun ackReminderAlwaysRingsWhateverSoundWasChosen() {
        val ackTask = task.copy(confirmUntilAck = true)
        listOf(ReminderSound.NORMAL, ReminderSound.SILENT).forEach { chosen ->
            manager.cancelAll()
            ReminderSoundSettings.set(app, chosen)
            val n = show(ackTask)
            assertEquals("reminders_ring", n.channelId)
            assertTrue(n.flags and Notification.FLAG_INSISTENT != 0)
            assertEquals(Notification.CATEGORY_ALARM, n.category)
        }
        // Once acknowledged it is a plain reminder again and follows the chosen sound.
        manager.cancelAll()
        ReminderSoundSettings.set(app, ReminderSound.SILENT)
        val acked = show(ackTask.copy(ackedAt = System.currentTimeMillis()))
        assertEquals("reminders_silent", acked.channelId)
        assertEquals(0, acked.flags and Notification.FLAG_INSISTENT)
    }
}

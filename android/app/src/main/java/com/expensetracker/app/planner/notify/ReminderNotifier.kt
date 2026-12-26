package com.expensetracker.app.planner.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.expensetracker.app.MainActivity
import com.expensetracker.app.R
import com.expensetracker.app.planner.logic.PlannerFormat
import com.expensetracker.app.planner.model.TaskItem
import java.time.ZoneId

/** Shows reminder notifications. On the lock screen only "תזכורת" is shown, not the task's text. */
object ReminderNotifier {

    const val CHANNEL_ID = "reminders"
    const val SNOOZE_MINUTES = 10
    /** "הזכר שוב בעוד שעה" on an acknowledgement reminder. */
    const val ACK_SNOOZE_MINUTES = 60
    private val VIBRATION = longArrayOf(0, 600, 400, 600, 400, 600)

    fun notificationId(taskId: Long): Int = (taskId % Int.MAX_VALUE).toInt()

    /**
     * One Android channel per [ReminderSound] (a channel's sound can't change after it is created).
     * The ringing channel plays the phone's alarm sound on the alarm stream, like an alarm clock.
     */
    fun ensureChannel(context: Context, sound: ReminderSound = ReminderSoundSettings.get(context)) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(sound.channelId) != null) return
        val channel = when (sound) {
            ReminderSound.NORMAL -> NotificationChannel(sound.channelId, "תזכורות", NotificationManager.IMPORTANCE_HIGH)
            ReminderSound.RING -> NotificationChannel(sound.channelId, "תזכורות עם צלצול", NotificationManager.IMPORTANCE_HIGH).apply {
                val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                    ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                setSound(
                    uri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                enableVibration(true)
                vibrationPattern = VIBRATION
            }
            ReminderSound.SILENT -> NotificationChannel(sound.channelId, "תזכורות בלי צליל", NotificationManager.IMPORTANCE_HIGH).apply {
                setSound(null, null)
                enableVibration(false)
            }
        }.apply {
            description = "תזכורות, משימות ופגישות שקבעת בעוזר האישי. " + sound.description
            lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
        }
        manager.createNotificationChannel(channel)
    }

    fun show(context: Context, task: TaskItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        // "הזכר עד שאאשר" always rings like an alarm, whatever sound was chosen in settings.
        // Plain reminders keep the chosen sound.
        val sound = if (com.expensetracker.app.planner.logic.ReminderRules.awaitingAck(task)) {
            ReminderSound.RING
        } else {
            ReminderSoundSettings.get(context)
        }
        ensureChannel(context, sound)
        val id = notificationId(task.id)

        val open = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_TASKS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = listOfNotNull(
            task.dueAt?.let { PlannerFormat.due(it, System.currentTimeMillis(), ZoneId.systemDefault()) },
            task.notes.lineSequence().firstOrNull()?.takeIf { it.isNotBlank() },
        ).joinToString(" · ")

        val publicVersion = NotificationCompat.Builder(context, sound.channelId)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle("תזכורת")
            .setContentText("פתח את האפליקציה כדי לראות")
            .build()

        val notification = NotificationCompat.Builder(context, sound.channelId)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(task.title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(if (sound == ReminderSound.RING) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(open)
            .setAutoCancel(true)
            .apply {
                if (com.expensetracker.app.planner.logic.ReminderRules.awaitingAck(task)) {
                    addAction(0, "אישרתי", ReminderActionReceiver.intent(context, task.id, ReminderActionReceiver.ACTION_ACK))
                    addAction(0, "הזכר שוב בעוד שעה", ReminderActionReceiver.intent(context, task.id, ReminderActionReceiver.ACTION_SNOOZE))
                } else {
                    addAction(0, "בוצע", ReminderActionReceiver.intent(context, task.id, ReminderActionReceiver.ACTION_DONE))
                    addAction(0, "הזכר שוב בעוד $SNOOZE_MINUTES דק׳", ReminderActionReceiver.intent(context, task.id, ReminderActionReceiver.ACTION_SNOOZE))
                }
            }
            .build()
        // Ringing keeps going until the user touches the notification, presses an action or swipes it away.
        if (sound == ReminderSound.RING) notification.flags = notification.flags or android.app.Notification.FLAG_INSISTENT
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun dismiss(context: Context, taskId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId(taskId))
    }
}

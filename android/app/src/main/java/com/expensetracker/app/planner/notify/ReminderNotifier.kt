package com.expensetracker.app.planner.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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

    fun notificationId(taskId: Long): Int = (taskId % Int.MAX_VALUE).toInt()

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(CHANNEL_ID, "תזכורות", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "תזכורות ומשימות שקבעת בעוזר האישי"
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun show(context: Context, task: TaskItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        ensureChannel(context)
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

        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle("תזכורת")
            .setContentText("פתח את האפליקציה כדי לראות")
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_reminder)
            .setContentTitle(task.title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(open)
            .setAutoCancel(true)
            .addAction(0, "בוצע", ReminderActionReceiver.intent(context, task.id, ReminderActionReceiver.ACTION_DONE))
            .addAction(0, "הזכר שוב בעוד $SNOOZE_MINUTES דק׳", ReminderActionReceiver.intent(context, task.id, ReminderActionReceiver.ACTION_SNOOZE))
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    fun dismiss(context: Context, taskId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationId(taskId))
    }
}

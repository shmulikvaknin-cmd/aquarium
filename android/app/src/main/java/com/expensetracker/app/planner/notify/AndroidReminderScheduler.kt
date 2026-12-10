package com.expensetracker.app.planner.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.expensetracker.app.planner.logic.ReminderRules
import com.expensetracker.app.planner.model.TaskItem
import java.time.ZoneId

/**
 * Sets reminders with Android's AlarmManager. When exact alarms are allowed they fire at the exact minute,
 * even in battery saving; otherwise Android may delay them a little.
 */
class AndroidReminderScheduler(context: Context) : ReminderScheduler {

    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    override fun schedule(task: TaskItem) {
        val at = ReminderRules.nextAlert(task, System.currentTimeMillis(), ZoneId.systemDefault())
        if (at == null) {
            cancel(task.id)
            return
        }
        val intent = alarmIntent(task.id)
        if (canScheduleExact()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent)
        }
    }

    override fun cancel(taskId: Long) {
        alarmManager.cancel(alarmIntent(taskId))
        NotificationManagerCompat.from(appContext).cancel(ReminderNotifier.notificationId(taskId))
    }

    override fun canNotify(): Boolean = NotificationManagerCompat.from(appContext).areNotificationsEnabled()

    override fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    private fun alarmIntent(taskId: Long): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java)
            .setAction(ReminderReceiver.ACTION_FIRE)
            .putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId)
        return PendingIntent.getBroadcast(
            appContext,
            ReminderNotifier.notificationId(taskId),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

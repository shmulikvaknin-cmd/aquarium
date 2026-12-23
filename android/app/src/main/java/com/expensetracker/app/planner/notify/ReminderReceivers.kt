package com.expensetracker.app.planner.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.expensetracker.app.ExpenseApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Runs [block] off the main thread and tells Android when it is finished. */
internal fun BroadcastReceiver.work(context: Context, block: suspend (ExpenseApplication) -> Unit) {
    val app = context.applicationContext as? ExpenseApplication ?: return
    val pending = goAsync()
    CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
        try {
            block(app)
        } finally {
            pending.finish()
        }
    }
}

/** A reminder's time has come: shows its notification and sets the next one (repeat, "until done"). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L)
        if (taskId < 0) return
        work(context) { app ->
            app.planner.repository.onReminderFired(taskId)?.let { ReminderNotifier.show(context, it) }
        }
    }

    companion object {
        const val ACTION_FIRE = "com.expensetracker.app.action.REMINDER"
        const val EXTRA_TASK_ID = "taskId"
    }
}

/** The "בוצע" and "הזכר שוב" buttons on a notification. */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(ReminderReceiver.EXTRA_TASK_ID, -1L)
        if (taskId < 0) return
        val action = intent.action
        if (action != ACTION_DONE && action != ACTION_SNOOZE && action != ACTION_ACK) return
        ReminderNotifier.dismiss(context, taskId)
        work(context) { app ->
            val repository = app.planner.repository
            when (action) {
                ACTION_DONE -> repository.completeFromNotification(taskId)
                ACTION_ACK -> repository.acknowledgeFromNotification(taskId)
                else -> {
                    val task = repository.realTask(taskId)
                    val minutes = if (task != null && com.expensetracker.app.planner.logic.ReminderRules.awaitingAck(task)) {
                        ReminderNotifier.ACK_SNOOZE_MINUTES
                    } else ReminderNotifier.SNOOZE_MINUTES
                    repository.snoozeFromNotification(taskId, minutes)
                }
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.expensetracker.app.action.REMINDER_DONE"
        const val ACTION_SNOOZE = "com.expensetracker.app.action.REMINDER_SNOOZE"
        const val ACTION_ACK = "com.expensetracker.app.action.REMINDER_ACK"

        fun intent(context: Context, taskId: Long, action: String): PendingIntent = PendingIntent.getBroadcast(
            context,
            ReminderNotifier.notificationId(taskId),
            Intent(context, ReminderActionReceiver::class.java).setAction(action).putExtra(ReminderReceiver.EXTRA_TASK_ID, taskId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }
}

/**
 * Android forgets alarms when the phone restarts and when the app is updated. This sets them again, and also
 * when the clock or time zone changes or exact alarms are allowed. Only system broadcasts are accepted.
 */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        work(context) { app ->
            app.planner.repository.rescheduleAll()
            DigestNotifier.schedule(context, app.planner.digestSettings.settings.value)
        }
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )
    }
}

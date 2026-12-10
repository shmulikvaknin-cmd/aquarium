package com.expensetracker.app.planner.notify

import com.expensetracker.app.planner.model.TaskItem

/** Sets and cancels the phone's alarms for reminders. Kept apart from the data so tests can use a fake. */
interface ReminderScheduler {
    /** Sets the alarm for [task]'s next notification, or cancels it when there is none. */
    fun schedule(task: TaskItem)
    fun cancel(taskId: Long)
    /** Whether the app may show notifications (the user can turn them off). */
    fun canNotify(): Boolean
    /** Whether alarms can fire at the exact minute. Without it Android may delay them by a few minutes. */
    fun canScheduleExact(): Boolean
}

/** Does nothing. Used in demo mode and in tests. */
object NoReminderScheduler : ReminderScheduler {
    override fun schedule(task: TaskItem) = Unit
    override fun cancel(taskId: Long) = Unit
    override fun canNotify() = true
    override fun canScheduleExact() = true
}

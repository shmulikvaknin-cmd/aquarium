package com.expensetracker.app.planner.logic

import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * When reminders fire, and what changes when one fires, is snoozed or is marked done.
 * Pure functions with the time passed in, so they can be tested without a phone. Times are epoch milliseconds.
 */
object ReminderRules {

    private const val MINUTE = 60_000L

    /** The [n]th occurrence after [first] (n = 0 is [first]). Months keep the original day where the month has it. */
    fun occurrence(first: Long, repeat: Repeat, n: Long, zone: ZoneId): Long {
        val start = ZonedDateTime.ofInstant(Instant.ofEpochMilli(first), zone)
        val next = when (repeat) {
            Repeat.NONE -> start
            Repeat.DAILY -> start.plusDays(n)
            Repeat.WEEKLY -> start.plusWeeks(n)
            Repeat.MONTHLY -> start.plusMonths(n)
        }
        return next.toInstant().toEpochMilli()
    }

    /** Index of the first occurrence strictly after [after] (0 when [first] itself is ahead). */
    private fun indexAfter(first: Long, repeat: Repeat, after: Long, zone: ZoneId): Long {
        if (first > after) return 0
        val approxStep = when (repeat) {
            Repeat.NONE -> return -1
            Repeat.DAILY -> 86_400_000L
            Repeat.WEEKLY -> 7 * 86_400_000L
            Repeat.MONTHLY -> 31 * 86_400_000L
        }
        // Start near the estimate, then step to the exact one (daylight saving and short months shift it a little).
        var n = ((after - first) / approxStep).coerceAtLeast(1)
        while (occurrence(first, repeat, n, zone) <= after) n++
        while (n > 1 && occurrence(first, repeat, n - 1, zone) > after) n--
        return n
    }

    /** First occurrence strictly after [after], or null when a one-time task is already past. */
    fun nextOccurrenceAfter(first: Long, repeat: Repeat, after: Long, zone: ZoneId): Long? {
        val n = indexAfter(first, repeat, after, zone)
        return if (n < 0) null else occurrence(first, repeat, n, zone)
    }

    /** Latest occurrence at or before [now], or [first] itself when it is still ahead. */
    fun latestOccurrence(first: Long, repeat: Repeat, now: Long, zone: ZoneId): Long {
        val n = indexAfter(first, repeat, now, zone)
        return if (n <= 0) first else occurrence(first, repeat, n - 1, zone)
    }

    /**
     * When the next notification for [task] should be shown, or null for none.
     * A reminder missed while the phone was off fires right away ([now]).
     */
    fun nextAlert(task: TaskItem, now: Long, zone: ZoneId): Long? {
        if (task.done) return null
        val due = task.dueAt ?: return null
        val notified = task.lastNotifiedAt
        task.snoozedUntil?.let { snooze ->
            if (snooze > now) return snooze
            if (notified == null || notified < snooze) return now
        }
        if (due > now) return due
        if (notified == null || notified < due) return now
        if (task.nagMinutes > 0) return maxOf(notified + task.nagMinutes * MINUTE, now)
        if (task.repeat != Repeat.NONE) return nextOccurrenceAfter(due, task.repeat, now, zone)
        return null
    }

    /** After a notification is shown: a repeating task moves to the occurrence that just fired. */
    fun fired(task: TaskItem, now: Long, zone: ZoneId): TaskItem {
        val due = task.dueAt
        val currentDue = if (due != null && task.repeat != Repeat.NONE) latestOccurrence(due, task.repeat, now, zone) else due
        return task.copy(dueAt = currentDue, lastNotifiedAt = now, snoozedUntil = null)
    }

    fun snoozed(task: TaskItem, now: Long, minutes: Int): TaskItem = task.copy(snoozedUntil = now + minutes * MINUTE)

    /** Marked done. A repeating task is not closed: it moves to its next occurrence. */
    fun completed(task: TaskItem, now: Long, zone: ZoneId): TaskItem {
        val due = task.dueAt
        if (task.repeat == Repeat.NONE || due == null) {
            return task.copy(done = true, completedAt = now, snoozedUntil = null)
        }
        val next = nextOccurrenceAfter(due, task.repeat, maxOf(now, due), zone) ?: due
        return task.copy(done = false, dueAt = next, completedAt = now, lastNotifiedAt = null, snoozedUntil = null)
    }

    /** Un-checked. A time already past does not fire again right away. */
    fun reopened(task: TaskItem, now: Long): TaskItem = task.copy(
        done = false,
        completedAt = null,
        lastNotifiedAt = if (task.dueAt != null && task.dueAt <= now) now else null,
        snoozedUntil = null,
    )

    /** Saved from the edit screen. A new time restarts the reminder; a time already past is not fired at once. */
    fun edited(old: TaskItem?, new: TaskItem, now: Long): TaskItem {
        if (old != null && old.dueAt == new.dueAt && old.repeat == new.repeat && old.nagMinutes == new.nagMinutes) return new
        val due = new.dueAt
        return new.copy(lastNotifiedAt = if (due != null && due <= now) now else null, snoozedUntil = null)
    }

    fun isOverdue(task: TaskItem, now: Long): Boolean = !task.done && task.dueAt != null && task.dueAt < now
}

package com.expensetracker.app.planner.logic

import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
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
    /**
     * "Remind until I acknowledge": one reminder the day before at 09:00, and on the day three
     * reminders from 08:00 until the meeting. The last is about an hour and a half before [due]
     * (rounded to the nearest half hour) and the middle one sits between 08:00 and the last, so
     * a 16:50 meeting rings at 08:00, 12:00 and 15:30. An early meeting gets as many distinct
     * times as fit from 08:00 until [due]; a meeting at or before 08:00 gets only the day-before
     * reminder. Only times before [due] are kept, with no duplicates.
     */
    fun ackSchedule(due: Long, zone: ZoneId): List<Long> {
        val at = ZonedDateTime.ofInstant(Instant.ofEpochMilli(due), zone)
        val dueTime = at.toLocalDateTime()
        val times = mutableListOf(at.toLocalDate().minusDays(1).atTime(9, 0))
        val start = at.toLocalDate().atTime(8, 0)
        if (dueTime > start) {
            // About 90 minutes before, rounded to the nearest half hour (16:50 -> 15:30).
            val last = roundToHalfHour(dueTime.minusMinutes(90))
            if (last > start) {
                val spanMinutes = Duration.between(start, last).toMinutes()
                val middleRaw = start.plusMinutes(spanMinutes / 2)
                // A long span reads better on the hour (11:45 -> 12:00 for a 16:50 meeting).
                val middle = if (spanMinutes >= 120) roundToHour(middleRaw) else middleRaw
                times += start
                times += if (middle > start && middle < last) middle else middleRaw
                times += last
            } else {
                // Early meeting: spread three times from 08:00 towards the meeting itself.
                val totalMinutes = Duration.between(start, dueTime).toMinutes()
                times += (0..2).map { start.plusMinutes(totalMinutes * it / 3) }
            }
        }
        return times.map { it.atZone(zone).toInstant().toEpochMilli() }.filter { it < due }.distinct().sorted()
    }

    private fun roundToHalfHour(time: LocalDateTime): LocalDateTime {
        val base = time.withMinute(if (time.minute < 30) 0 else 30).withSecond(0).withNano(0)
        return if (time.minute % 30 >= 15) base.plusMinutes(30) else base
    }

    private fun roundToHour(time: LocalDateTime): LocalDateTime {
        val base = time.withMinute(0).withSecond(0).withNano(0)
        return if (time.minute >= 30) base.plusHours(1) else base
    }

    /** True while an acknowledgement reminder is still waiting for "אישרתי". */
    fun awaitingAck(task: TaskItem): Boolean = task.confirmUntilAck && task.ackedAt == null && !task.done

    fun nextAlert(task: TaskItem, now: Long, zone: ZoneId): Long? {
        if (task.done) return null
        val due = task.dueAt ?: return null
        val notified = task.lastNotifiedAt
        task.snoozedUntil?.let { snooze ->
            if (snooze > now) return snooze
            if (notified == null || notified < snooze) return now
        }
        if (awaitingAck(task)) {
            val schedule = ackSchedule(due, zone)
            // A scheduled reminder missed while the phone was off fires right away, once.
            val missed = schedule.lastOrNull { it <= now && (notified == null || notified < it) }
            if (missed != null && now < due) return now
            schedule.firstOrNull { it > now }?.let { return it }
            // Only the scheduled times until the meeting: nothing rings after it, even unacknowledged.
            // An explicit "הזכר שוב בעוד שעה" snooze above is the one exception the user chose.
            return null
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

    /** "אישרתי": stops every acknowledgement reminder for this task. The task itself stays open. */
    fun acknowledged(task: TaskItem, now: Long): TaskItem = task.copy(ackedAt = now, snoozedUntil = null)

    /** Marked done. A repeating task is not closed: it moves to its next occurrence. */
    fun completed(task: TaskItem, now: Long, zone: ZoneId): TaskItem {
        val due = task.dueAt
        if (task.repeat == Repeat.NONE || due == null) {
            return task.copy(done = true, completedAt = now, snoozedUntil = null)
        }
        val next = nextOccurrenceAfter(due, task.repeat, maxOf(now, due), zone) ?: due
        return task.copy(done = false, dueAt = next, completedAt = now, lastNotifiedAt = null, snoozedUntil = null, ackedAt = null)
    }

    /** Un-checked. A time already past does not fire again right away. */
    fun reopened(task: TaskItem, now: Long): TaskItem = task.copy(
        done = false,
        completedAt = null,
        lastNotifiedAt = if (task.dueAt != null && task.dueAt <= now) now else null,
        snoozedUntil = null,
        ackedAt = null,
    )

    /** Saved from the edit screen. A new time restarts the reminder; a time already past is not fired at once. */
    fun edited(old: TaskItem?, new: TaskItem, now: Long): TaskItem {
        if (old != null && old.dueAt == new.dueAt && old.repeat == new.repeat && old.nagMinutes == new.nagMinutes &&
            old.confirmUntilAck == new.confirmUntilAck
        ) return new
        val due = new.dueAt
        // A new time (or switching the option on) asks for acknowledgement again.
        val ackedAt = if (old != null && old.dueAt == new.dueAt && old.confirmUntilAck && new.confirmUntilAck) new.ackedAt else null
        return new.copy(
            lastNotifiedAt = if (due != null && due <= now && !new.confirmUntilAck) now else null,
            snoozedUntil = null, ackedAt = ackedAt,
        )
    }

    fun isOverdue(task: TaskItem, now: Long): Boolean = !task.done && task.dueAt != null && task.dueAt < now
}

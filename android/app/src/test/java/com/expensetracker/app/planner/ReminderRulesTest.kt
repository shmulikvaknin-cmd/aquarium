package com.expensetracker.app.planner

import com.expensetracker.app.planner.logic.ReminderRules
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderRulesTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private val now = at("2026-12-10T10:00")

    @Test
    fun futureReminderFiresAtItsTime() {
        val task = TaskItem(title = "חשבונית", dueAt = at("2026-12-11T09:00"))
        assertEquals(at("2026-12-11T09:00"), ReminderRules.nextAlert(task, now, zone))
    }

    @Test
    fun noReminderForDoneTasksOrTasksWithoutTime() {
        assertNull(ReminderRules.nextAlert(TaskItem(title = "x", dueAt = at("2026-12-11T09:00"), done = true), now, zone))
        assertNull(ReminderRules.nextAlert(TaskItem(title = "x"), now, zone))
    }

    @Test
    fun reminderMissedWhilePhoneWasOffFiresRightAway() {
        val task = TaskItem(title = "x", dueAt = at("2026-12-10T08:00"))
        assertEquals(now, ReminderRules.nextAlert(task, now, zone))
    }

    @Test
    fun oneTimeReminderAlreadyShownDoesNotRepeat() {
        val task = TaskItem(title = "x", dueAt = at("2026-12-10T08:00"), lastNotifiedAt = at("2026-12-10T08:00"))
        assertNull(ReminderRules.nextAlert(task, now, zone))
    }

    @Test
    fun remindUntilDoneRepeatsEveryInterval() {
        val task = TaskItem(title = "x", dueAt = at("2026-12-10T09:30"), nagMinutes = 30, lastNotifiedAt = at("2026-12-10T09:45"))
        assertEquals(at("2026-12-10T10:15"), ReminderRules.nextAlert(task, now, zone))
        val done = ReminderRules.completed(task, now, zone)
        assertNull(ReminderRules.nextAlert(done, now, zone))
    }

    @Test
    fun snoozeFiresLater() {
        val task = TaskItem(title = "x", dueAt = at("2026-12-10T09:00"), lastNotifiedAt = at("2026-12-10T09:00"))
        val snoozed = ReminderRules.snoozed(task, now, 10)
        assertEquals(at("2026-12-10T10:10"), ReminderRules.nextAlert(snoozed, now, zone))
        val fired = ReminderRules.fired(snoozed, at("2026-12-10T10:10"), zone)
        assertNull(fired.snoozedUntil)
        assertNull(ReminderRules.nextAlert(fired, at("2026-12-10T10:11"), zone))
    }

    @Test
    fun dailyReminderIgnoredStillFiresNextDay() {
        val task = TaskItem(title = "ויטמין", dueAt = at("2026-12-09T08:00"), repeat = Repeat.DAILY, lastNotifiedAt = at("2026-12-09T08:00"))
        // Today's 08:00 is already past (now is 10:00), so the next one is tomorrow at 08:00.
        assertEquals(at("2026-12-11T08:00"), ReminderRules.nextAlert(task, now, zone))
        val fired = ReminderRules.fired(task, at("2026-12-10T08:00"), zone)
        assertEquals(at("2026-12-10T08:00"), fired.dueAt)
    }

    @Test
    fun completingRepeatingTaskMovesToNextOccurrence() {
        val weekly = TaskItem(title = "פח", dueAt = at("2026-12-10T20:00"), repeat = Repeat.WEEKLY)
        val done = ReminderRules.completed(weekly, now, zone)
        assertFalse(done.done)
        assertEquals(at("2026-12-17T20:00"), done.dueAt)
        assertEquals(now, done.completedAt)
    }

    @Test
    fun monthlyKeepsTheDayWhereTheMonthHasIt() {
        val first = at("2026-01-31T09:00")
        assertEquals(at("2026-02-28T09:00"), ReminderRules.occurrence(first, Repeat.MONTHLY, 1, zone))
        assertEquals(at("2026-03-31T09:00"), ReminderRules.occurrence(first, Repeat.MONTHLY, 2, zone))
    }

    @Test
    fun dailyKeepsLocalTimeAcrossDaylightSaving() {
        // Israel moves clocks in late March and late October.
        val first = at("2026-03-20T08:00")
        val next = ReminderRules.nextOccurrenceAfter(first, Repeat.DAILY, at("2026-03-30T07:00"), zone)
        assertEquals(at("2026-03-30T08:00"), next)
    }

    @Test
    fun reopenedOldTaskDoesNotFireImmediately() {
        val task = TaskItem(title = "x", dueAt = at("2026-12-09T08:00"), done = true, completedAt = at("2026-12-09T09:00"))
        val reopened = ReminderRules.reopened(task, now)
        assertFalse(reopened.done)
        assertNull(ReminderRules.nextAlert(reopened, now, zone))
    }

    @Test
    fun editingTheTimeRestartsTheReminder() {
        val old = TaskItem(id = 1, title = "x", dueAt = at("2026-12-10T08:00"), lastNotifiedAt = at("2026-12-10T08:00"))
        val moved = ReminderRules.edited(old, old.copy(dueAt = at("2026-12-12T08:00")), now)
        assertNull(moved.lastNotifiedAt)
        assertEquals(at("2026-12-12T08:00"), ReminderRules.nextAlert(moved, now, zone))
        val renamed = ReminderRules.edited(old, old.copy(title = "y"), now)
        assertEquals(old.lastNotifiedAt, renamed.lastNotifiedAt)
    }

    @Test
    fun overdueOnlyForOpenTasksWithPastTime() {
        assertTrue(ReminderRules.isOverdue(TaskItem(title = "x", dueAt = at("2026-12-10T09:00")), now))
        assertFalse(ReminderRules.isOverdue(TaskItem(title = "x", dueAt = at("2026-12-10T11:00")), now))
        assertFalse(ReminderRules.isOverdue(TaskItem(title = "x", dueAt = at("2026-12-10T09:00"), done = true), now))
    }
}

package com.expensetracker.app.planner

import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import com.expensetracker.app.bridge.SpendingRecord
import com.expensetracker.app.planner.logic.DailyDigest
import com.expensetracker.app.planner.logic.DayMode
import com.expensetracker.app.planner.logic.DayModes
import com.expensetracker.app.planner.logic.PersonalSearch
import com.expensetracker.app.planner.logic.ResultSource
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DailyDigestTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private val now = at("2026-12-10T10:00")

    private val tasks = listOf(
        TaskItem(1, "לשלוח חשבונית", dueAt = at("2026-12-10T09:00"), category = "עבודה"),
        TaskItem(2, "להתקשר לאינסטלטור", dueAt = at("2026-12-10T17:00")),
        TaskItem(3, "לחדש ביטוח", dueAt = at("2026-12-08T10:00")),
        TaskItem(4, "לקנות מתנה", dueAt = at("2026-12-11T12:00"), category = "סידורים"),
        TaskItem(5, "לתקן מדף"),
        TaskItem(6, "לסדר מסמכים", done = true, completedAt = at("2026-12-10T08:00")),
        TaskItem(7, "לקבוע תור", done = true, completedAt = at("2026-12-09T12:00")),
        // A repeating task done this morning moved on to tomorrow; it counts as done today.
        TaskItem(8, "להשקות עציצים", dueAt = at("2026-12-11T08:00"), repeat = Repeat.DAILY, completedAt = at("2026-12-10T08:30")),
    )

    @Test
    fun morningCountsTodayOverdueAndNext() {
        val d = DailyDigest.morning(tasks, eventCount = 2, now, zone)
        assertEquals(listOf(1L, 2L), d.today.map { it.id })
        assertEquals(listOf(3L), d.overdue.map { it.id })
        assertEquals(2L, d.next?.id)
        assertEquals(1, d.upcomingReminders)
        assertEquals(
            "2 משימות להיום · אחת באיחור · 2 אירועים ביומן. הבאה: להתקשר לאינסטלטור (היום 17:00).",
            DailyDigest.morningText(d, now, zone),
        )
    }

    @Test
    fun morningWithoutCalendarOrTasks() {
        val d = DailyDigest.morning(emptyList(), eventCount = null, now, zone)
        assertEquals("אין משימות להיום.", DailyDigest.morningText(d, now, zone))
    }

    @Test
    fun eveningShowsDoneOpenAndTomorrow() {
        val r = DailyDigest.evening(tasks, at("2026-12-10T21:00"), zone)
        assertEquals(listOf(8L, 6L), r.doneToday.map { it.id })
        assertEquals(listOf(3L, 1L, 2L), r.stillOpen.map { it.id })
        assertEquals(listOf(8L, 4L), r.tomorrow.map { it.id })
        assertEquals("השלמת 2 משימות היום · 3 משימות עדיין פתוחות. מחר: 2.", DailyDigest.eveningText(r))
    }

    @Test
    fun nextNotificationTimeIsTodayOrTomorrow() {
        assertEquals(at("2026-12-10T21:00"), DailyDigest.nextAt(21 * 60, now, zone))
        assertEquals(at("2026-12-11T07:30"), DailyDigest.nextAt(7 * 60 + 30, now, zone))
        // Exactly now: the next one is tomorrow, so a notification never repeats at once.
        assertEquals(at("2026-12-11T10:00"), DailyDigest.nextAt(10 * 60, now, zone))
    }

    @Test
    fun dayModesFilterByCategoryOrTitleWithoutChangingTasks() {
        assertEquals(listOf(1L), DayModes.openTasks(DayMode.WORK, tasks).map { it.id })
        assertEquals(listOf(4L), DayModes.openTasks(DayMode.ERRANDS, tasks).map { it.id })
        val lists = listOf(PersonalList(1, "קניות"), PersonalList(2, "עבודה"), PersonalList(3, "שיחות"))
        assertEquals(listOf(1L), lists.filter { DayModes.listFits(DayMode.ERRANDS, it) }.map { it.id })
        assertEquals(listOf(2L), lists.filter { DayModes.listFits(DayMode.WORK, it) }.map { it.id })
        assertEquals(8, tasks.size)
    }

    @Test
    fun personalSearchLabelsEverySource() {
        val lists = listOf(PersonalList(1, "קניות"))
        val items = listOf(ListItem(1, 1, "חשבונית מס לחנות"))
        val expenses = listOf(SpendingRecord(1, 12000, "חשבונות", "חשבונית חשמל", "2026-12-01"))
        val events = listOf(
            CalendarEvent("e1", "פגישה על חשבונית", java.time.Instant.ofEpochMilli(at("2026-12-10T14:00")),
                java.time.Instant.ofEpochMilli(at("2026-12-10T15:00")), source = CalendarSource.GOOGLE),
        )
        val results = PersonalSearch.search("חשבונית", tasks, lists, items, expenses, events, now, zone)
        assertEquals(
            listOf(ResultSource.TASK, ResultSource.LIST, ResultSource.EXPENSE, ResultSource.CALENDAR),
            results.map { it.source },
        )
        assertEquals("ברשימת קניות", results[1].subtitle)
        assertEquals("120.00 ש״ח · חשבונות · 2026-12-01", results[2].subtitle)
        assertEquals(CalendarSource.GOOGLE.label, results[3].sourceDetail)
    }

    @Test
    fun personalSearchSkipsUnconnectedCalendarAndBlankQuery() {
        val noCalendar = PersonalSearch.search("פגישה", tasks, emptyList(), emptyList(), emptyList(), null, now, zone)
        assertTrue(noCalendar.none { it.source == ResultSource.CALENDAR })
        assertTrue(PersonalSearch.search("  ", tasks, emptyList(), emptyList(), emptyList(), null, now, zone).isEmpty())
    }
}

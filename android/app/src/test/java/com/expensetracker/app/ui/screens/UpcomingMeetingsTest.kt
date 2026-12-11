package com.expensetracker.app.ui.screens

import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.model.TaskKind
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class UpcomingMeetingsTest {
    private val now = 1_800_000_000_000L
    private val hour = 3_600_000L

    private fun meeting(id: Long, title: String, at: Long, done: Boolean = false) =
        TaskItem(id = id, title = title, dueAt = at, endAt = at + hour, kind = TaskKind.MEETING, done = done)

    private fun event(title: String, at: Long, allDay: Boolean = false) =
        CalendarEvent("e-$title", title, Instant.ofEpochMilli(at), Instant.ofEpochMilli(at + hour), allDay, null, CalendarSource.GOOGLE)

    @Test
    fun localAndCalendarMeetingsAreMergedAndLabelled() {
        val tasks = listOf(
            meeting(1, "פגישה עם יוסי", now + 3 * hour),
            meeting(2, "בוצעה", now + hour, done = true),
            meeting(3, "בעוד שבועיים", now + 14 * 24 * hour),
            TaskItem(id = 4, title = "משימה רגילה", dueAt = now + hour),
        )
        val events = listOf(event("רופא", now + 2 * hour), event("חג", now + hour, allDay = true), event("עבר", now - 2 * hour))
        val list = upcomingMeetings(tasks, events, now)
        assertEquals(listOf("רופא", "פגישה עם יוסי"), list.map { it.title })
        assertEquals(listOf(HomeSource.CALENDAR, HomeSource.LOCAL), list.map { it.source })
        assertEquals(1L, list[1].taskId)
        // No calendar connected: only the app's own meetings.
        assertEquals(listOf("פגישה עם יוסי"), upcomingMeetings(tasks, null, now).map { it.title })
    }
}

package com.expensetracker.app.assistant.agent

import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class EventQueriesTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private val today = LocalDate.of(2026, 12, 10)

    private fun at(day: Long, hour: Int, minute: Int = 0) =
        LocalDateTime.of(today.plusDays(day), java.time.LocalTime.of(hour, minute)).atZone(zone).toInstant()

    private fun event(id: String, startDay: Long, startHour: Int, endHour: Int, title: String = id, location: String? = null) =
        CalendarEvent(id, title, at(startDay, startHour), at(startDay, endHour), false, location, CalendarSource.DEMO)

    private fun allDay(id: String, day: Long, days: Long = 1) = CalendarEvent(
        id, id,
        today.plusDays(day).atStartOfDay(zone).toInstant(),
        today.plusDays(day + days).atStartOfDay(zone).toInstant(),
        true, null, CalendarSource.DEMO,
    )

    @Test
    fun sortedByStartWithAllDayFirstAndDuplicatesRemoved() {
        val events = listOf(
            event("b", 0, 14, 15),
            event("a", 0, 9, 10),
            allDay("holiday", 0),
            event("short", 0, 9, 9),
            event("a", 0, 9, 10), // same source + id: duplicate
        )
        assertEquals(listOf("holiday", "short", "a", "b"), EventQueries.sorted(events).map { it.id })
    }

    @Test
    fun onDayIncludesAllDayAndMultiDayEventsButNotOtherDays() {
        val events = listOf(
            event("today", 0, 9, 10),
            event("tomorrow", 1, 9, 10),
            allDay("trip", -1, days = 3), // yesterday to tomorrow
            allDay("yesterday-only", -1),
        )
        assertEquals(listOf("trip", "today"), EventQueries.onDay(events, today, zone).map { it.id })
        assertEquals(listOf("trip", "tomorrow"), EventQueries.onDay(events, today.plusDays(1), zone).map { it.id })
    }

    @Test
    fun eventEndingExactlyAtMidnightIsNotOnNextDay() {
        val late = CalendarEvent("late", "late", at(0, 22), today.plusDays(1).atStartOfDay(zone).toInstant(), false, null, CalendarSource.DEMO)
        assertEquals(listOf("late"), EventQueries.onDay(listOf(late), today, zone).map { it.id })
        assertEquals(emptyList<String>(), EventQueries.onDay(listOf(late), today.plusDays(1), zone).map { it.id })
    }

    @Test
    fun nextSkipsPastOngoingAndAllDayEvents() {
        val now = at(0, 10, 30)
        val events = listOf(
            event("past", 0, 8, 9),
            event("ongoing", 0, 10, 11),
            allDay("allday-tomorrow", 1),
            event("later", 0, 15, 16),
            event("soon", 0, 12, 13),
        )
        assertEquals("soon", EventQueries.next(events, now)?.id)
        assertNull(EventQueries.next(listOf(event("past", 0, 8, 9)), now))
    }

    @Test
    fun upcomingAndHappeningNow() {
        val now = at(0, 10, 30)
        val events = listOf(event("past", 0, 8, 9), event("ongoing", 0, 10, 11), event("later", 0, 15, 16), allDay("allday", 0))
        assertEquals(listOf("allday", "ongoing", "later"), EventQueries.upcoming(events, now).map { it.id })
        assertEquals(listOf("ongoing"), EventQueries.happeningNow(events, now).map { it.id })
    }

    @Test
    fun searchMatchesTitleOrLocationCaseInsensitive() {
        val events = listOf(
            event("1", 0, 9, 10, title = "פגישה עם דנה"),
            event("2", 1, 9, 10, title = "Zoom call", location = "Office"),
            event("3", 2, 9, 10, title = "רופא", location = "מרכז רפואי"),
        )
        assertEquals(listOf("1"), EventQueries.search(events, listOf("דנה")).map { it.id })
        assertEquals(listOf("2"), EventQueries.search(events, listOf("office")).map { it.id })
        assertEquals(listOf("3"), EventQueries.search(events, listOf("רפואי")).map { it.id })
        assertEquals(emptyList<String>(), EventQueries.search(events, listOf("דנה", "zoom")).map { it.id })
        assertEquals(emptyList<String>(), EventQueries.search(events, emptyList()).map { it.id })
    }
}

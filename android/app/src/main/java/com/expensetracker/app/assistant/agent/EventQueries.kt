package com.expensetracker.app.assistant.agent

import com.expensetracker.app.assistant.model.CalendarEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Sorting and filtering of calendar events. Pure Kotlin, runs only on the device. */
object EventQueries {

    /** By start time; at the same start, all-day events first, then shorter events, then by title. */
    val chronological: Comparator<CalendarEvent> = compareBy<CalendarEvent> { it.start }
        .thenByDescending { it.isAllDay }
        .thenBy { it.end }
        .thenBy { it.title }
        .thenBy { it.id }

    fun sorted(events: List<CalendarEvent>): List<CalendarEvent> =
        events.distinctBy { it.source to it.id }.sortedWith(chronological)

    /** Events that overlap [from, to). */
    fun between(events: List<CalendarEvent>, from: Instant, to: Instant): List<CalendarEvent> =
        sorted(events.filter { it.start < to && it.end > from })

    /** Events on [date] in [zone], including ones that started earlier and are still going. */
    fun onDay(events: List<CalendarEvent>, date: LocalDate, zone: ZoneId): List<CalendarEvent> =
        between(events, date.atStartOfDay(zone).toInstant(), date.plusDays(1).atStartOfDay(zone).toInstant())

    /** Events that have not ended yet: happening now or later. */
    fun upcoming(events: List<CalendarEvent>, now: Instant): List<CalendarEvent> =
        sorted(events.filter { it.end > now })

    /** Timed events happening right now (all-day events are left out). */
    fun happeningNow(events: List<CalendarEvent>, now: Instant): List<CalendarEvent> =
        sorted(events.filter { !it.isAllDay && it.start <= now && it.end > now })

    /** The next timed event that starts after [now]. All-day events are not "meetings". */
    fun next(events: List<CalendarEvent>, now: Instant): CalendarEvent? =
        sorted(events.filter { !it.isAllDay && it.start > now }).firstOrNull()

    /** Events whose title or location contains every word of [words] (case-insensitive). */
    fun search(events: List<CalendarEvent>, words: List<String>): List<CalendarEvent> {
        val needles = words.map { it.lowercase() }.filter { it.isNotBlank() }
        if (needles.isEmpty()) return emptyList()
        return sorted(
            events.filter { event ->
                val haystack = (event.title + " " + (event.location ?: "")).lowercase()
                needles.all { haystack.contains(it) }
            }
        )
    }
}

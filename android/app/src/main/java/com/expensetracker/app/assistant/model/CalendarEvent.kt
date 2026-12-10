package com.expensetracker.app.assistant.model

import java.time.Instant

/** Where an event came from. Microsoft is planned for a later stage and is not connected yet. */
enum class CalendarSource(val label: String) {
    DEMO("נתוני הדגמה"),
    GOOGLE("Google Calendar"),
    MICROSOFT("Outlook Calendar"),
}

/**
 * One calendar event, as read from a calendar (read-only).
 *
 * [start] is inclusive and [end] is exclusive. For all-day events both are midnight in the
 * device's time zone, and [end] is the start of the day after the last day.
 */
data class CalendarEvent(
    val id: String,
    val title: String,
    val start: Instant,
    val end: Instant,
    val isAllDay: Boolean = false,
    val location: String? = null,
    val source: CalendarSource,
) {
    /** Text shown when the calendar has no title for the event. */
    val displayTitle: String get() = title.ifBlank { "(ללא כותרת)" }
}

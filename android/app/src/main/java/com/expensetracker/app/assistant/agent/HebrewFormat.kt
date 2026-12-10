package com.expensetracker.app.assistant.agent

import com.expensetracker.app.assistant.model.CalendarEvent
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Hebrew text for dates, times and events. Written out by hand so it does not depend on the phone's locale data. */
object HebrewFormat {

    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    private val months = listOf(
        "ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני",
        "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר",
    )

    fun dayName(day: DayOfWeek): String = when (day) {
        DayOfWeek.SUNDAY -> "ראשון"
        DayOfWeek.MONDAY -> "שני"
        DayOfWeek.TUESDAY -> "שלישי"
        DayOfWeek.WEDNESDAY -> "רביעי"
        DayOfWeek.THURSDAY -> "חמישי"
        DayOfWeek.FRIDAY -> "שישי"
        DayOfWeek.SATURDAY -> "שבת"
    }

    /** "יום שלישי, 15 בדצמבר" (Saturday is "שבת", not "יום שבת"). */
    fun date(date: LocalDate): String {
        val day = if (date.dayOfWeek == DayOfWeek.SATURDAY) "שבת" else "יום ${dayName(date.dayOfWeek)}"
        return "$day, ${date.dayOfMonth} ב${months[date.monthValue - 1]}"
    }

    /** "היום", "מחר", or the full date. */
    fun relativeDay(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "היום"
        today.plusDays(1) -> "מחר"
        today.plusDays(2) -> "מחרתיים"
        else -> date(date)
    }

    fun time(instant: Instant, zone: ZoneId): String = instant.atZone(zone).format(timeFormatter)

    /** "09:00–10:30", "כל היום", or with dates when the event spans days. */
    fun timeRange(event: CalendarEvent, zone: ZoneId): String {
        if (event.isAllDay) {
            val first = event.start.atZone(zone).toLocalDate()
            val last = event.end.atZone(zone).toLocalDate().minusDays(1)
            return if (last <= first) "כל היום" else "כל היום, עד ${date(last)}"
        }
        val startDay = event.start.atZone(zone).toLocalDate()
        val endDay = event.end.atZone(zone).toLocalDate()
        return if (startDay == endDay || event.end == event.start) {
            "${time(event.start, zone)}–${time(event.end, zone)}"
        } else {
            "${time(event.start, zone)} עד ${date(endDay)} ${time(event.end, zone)}"
        }
    }

    /** One line for a list: "09:00–10:00 · פגישת צוות · חדר 3". */
    fun eventLine(event: CalendarEvent, zone: ZoneId): String = buildString {
        append(timeRange(event, zone))
        append(" · ")
        append(event.displayTitle)
        event.location?.takeIf { it.isNotBlank() }?.let { append(" · ").append(it) }
    }

    /** "בעוד 5 דקות", "בעוד שעתיים ו-10 דקות". Null when it is a day or more away. */
    fun timeUntil(from: Instant, to: Instant): String? {
        val minutes = Duration.between(from, to).toMinutes()
        if (minutes < 0 || minutes >= 24 * 60) return null
        if (minutes < 1) return "עכשיו"
        val hours = minutes / 60
        val rest = minutes % 60
        val hoursText = when (hours) {
            0L -> null
            1L -> "שעה"
            2L -> "שעתיים"
            else -> "$hours שעות"
        }
        val minutesText = when (rest) {
            0L -> null
            1L -> "דקה"
            else -> "$rest דקות"
        }
        return "בעוד " + listOfNotNull(hoursText, minutesText).joinToString(" ו-")
    }

    /** "אירוע אחד", "3 אירועים". */
    fun eventCount(count: Int): String = if (count == 1) "אירוע אחד" else "$count אירועים"
}

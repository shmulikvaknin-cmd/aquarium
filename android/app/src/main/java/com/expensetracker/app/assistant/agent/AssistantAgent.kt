package com.expensetracker.app.assistant.agent

import com.expensetracker.app.assistant.model.CalendarEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The period of time whose events were read, so answers can say what they cover. */
data class EventWindow(val from: Instant, val to: Instant)

/** The summary at the top of the assistant screen. */
data class DailyBrief(
    val greeting: String,
    val dateText: String,
    val headline: String,
    val today: List<CalendarEvent>,
    val next: CalendarEvent?,
    val nextText: String?,
    val tomorrowCount: Int,
)

data class AssistantAnswer(val text: String, val events: List<CalendarEvent> = emptyList())

/**
 * The assistant's "brain" for version 1: answers questions about events that were already read,
 * entirely on the device. Nothing here sends data anywhere.
 */
class AssistantAgent(private val zone: ZoneId) {

    fun brief(events: List<CalendarEvent>, now: Instant): DailyBrief {
        val local = now.atZone(zone)
        val today = local.toLocalDate()
        val todayEvents = EventQueries.onDay(events, today, zone)
        val remaining = todayEvents.filter { it.end > now }
        val next = EventQueries.next(events, now)
        val tomorrowCount = EventQueries.onDay(events, today.plusDays(1), zone).size

        val greeting = when (local.hour) {
            in 5..11 -> "בוקר טוב"
            in 12..16 -> "צהריים טובים"
            in 17..20 -> "ערב טוב"
            else -> "לילה טוב"
        }
        val headline = when {
            todayEvents.isEmpty() -> "אין לך אירועים היום."
            remaining.isEmpty() -> "כל האירועים של היום הסתיימו."
            remaining.size == todayEvents.size -> "היום יש לך ${HebrewFormat.eventCount(todayEvents.size)}."
            remaining.size == 1 -> "היום יש לך ${HebrewFormat.eventCount(todayEvents.size)}, ונשאר עוד אחד."
            else -> "היום יש לך ${HebrewFormat.eventCount(todayEvents.size)}, ונשארו עוד ${remaining.size}."
        }
        return DailyBrief(
            greeting = greeting,
            dateText = HebrewFormat.date(today),
            headline = headline,
            today = todayEvents,
            next = next,
            nextText = next?.let { describeNext(it, now, today) },
            tomorrowCount = tomorrowCount,
        )
    }

    fun answer(question: String, events: List<CalendarEvent>, now: Instant, window: EventWindow): AssistantAnswer {
        val today = now.atZone(zone).toLocalDate()
        return when (val q = QuestionParser.parse(question, today)) {
            Question.Today -> dayAnswer(events, today, today)
            Question.Tomorrow -> dayAnswer(events, today.plusDays(1), today)
            is Question.OnDay -> {
                if (q.date.atStartOfDay(zone).toInstant() >= window.to) outsideWindow(window)
                else dayAnswer(events, q.date, today)
            }
            Question.ThisWeek -> weekAnswer(events, today, window)
            Question.Now -> nowAnswer(events, now, today)
            Question.Next -> nextAnswer(events, now, today, window)
            is Question.Search -> searchAnswer(events, q.words, now, window)
            Question.Help -> AssistantAnswer(HELP_TEXT)
        }
    }

    private fun dayAnswer(events: List<CalendarEvent>, date: LocalDate, today: LocalDate): AssistantAnswer {
        val dayEvents = EventQueries.onDay(events, date, zone)
        val dayText = HebrewFormat.relativeDay(date, today)
        if (dayEvents.isEmpty()) {
            val text = if (date == today || date == today.plusDays(1) || date == today.plusDays(2)) {
                "אין לך אירועים $dayText."
            } else {
                "אין לך אירועים ב$dayText."
            }
            return AssistantAnswer(text)
        }
        val intro = when (date) {
            today, today.plusDays(1), today.plusDays(2) -> "$dayText יש לך ${HebrewFormat.eventCount(dayEvents.size)}:"
            else -> "ב$dayText יש לך ${HebrewFormat.eventCount(dayEvents.size)}:"
        }
        return AssistantAnswer(intro + "\n" + lines(dayEvents), dayEvents)
    }

    private fun weekAnswer(events: List<CalendarEvent>, today: LocalDate, window: EventWindow): AssistantAnswer {
        val days = (0L until 7L).map { today.plusDays(it) }
            .filter { it.atStartOfDay(zone).toInstant() < window.to }
        val parts = days.mapNotNull { day ->
            val dayEvents = EventQueries.onDay(events, day, zone)
            if (dayEvents.isEmpty()) null else HebrewFormat.relativeDay(day, today) + ":\n" + lines(dayEvents)
        }
        if (parts.isEmpty()) return AssistantAnswer("אין לך אירועים בשבעת הימים הקרובים.")
        val all = EventQueries.between(events, today.atStartOfDay(zone).toInstant(), today.plusDays(7).atStartOfDay(zone).toInstant())
        return AssistantAnswer("בשבעת הימים הקרובים יש לך ${HebrewFormat.eventCount(all.size)}:\n\n" + parts.joinToString("\n\n"), all)
    }

    private fun nowAnswer(events: List<CalendarEvent>, now: Instant, today: LocalDate): AssistantAnswer {
        val current = EventQueries.happeningNow(events, now)
        val next = EventQueries.next(events, now)
        val nextLine = next?.let { "\nהבא בתור: " + describeNext(it, now, today) } ?: ""
        if (current.isEmpty()) return AssistantAnswer("אין לך אירוע כרגע.$nextLine", listOfNotNull(next))
        val text = current.joinToString("\n") { "כרגע: ${it.displayTitle} (עד ${HebrewFormat.time(it.end, zone)})" }
        return AssistantAnswer(text + nextLine, current + listOfNotNull(next))
    }

    private fun nextAnswer(events: List<CalendarEvent>, now: Instant, today: LocalDate, window: EventWindow): AssistantAnswer {
        val next = EventQueries.next(events, now)
            ?: return AssistantAnswer("לא מצאתי פגישות נוספות עד ${HebrewFormat.date(lastDay(window))}.")
        return AssistantAnswer("הפגישה הבאה: " + describeNext(next, now, today), listOf(next))
    }

    private fun searchAnswer(events: List<CalendarEvent>, words: List<String>, now: Instant, window: EventWindow): AssistantAnswer {
        val found = EventQueries.search(EventQueries.upcoming(events, now), words)
        val query = words.joinToString(" ")
        if (found.isEmpty()) {
            return AssistantAnswer(
                "לא מצאתי אירועים עם \"$query\" עד ${HebrewFormat.date(lastDay(window))}.\n\n$HELP_TEXT"
            )
        }
        val today = now.atZone(zone).toLocalDate()
        val text = found.joinToString("\n") { event ->
            val day = HebrewFormat.relativeDay(event.start.atZone(zone).toLocalDate(), today)
            "$day, ${HebrewFormat.eventLine(event, zone)}"
        }
        return AssistantAnswer("מצאתי ${HebrewFormat.eventCount(found.size)} עם \"$query\":\n$text", found)
    }

    private fun outsideWindow(window: EventWindow) =
        AssistantAnswer("קראתי רק את האירועים עד ${HebrewFormat.date(lastDay(window))}, אז אין לי מידע על היום הזה.")

    /** "פגישת צוות, היום בשעה 14:00 (בעוד שעתיים)" */
    private fun describeNext(event: CalendarEvent, now: Instant, today: LocalDate): String {
        val day = HebrewFormat.relativeDay(event.start.atZone(zone).toLocalDate(), today)
        val until = HebrewFormat.timeUntil(now, event.start)?.let { " ($it)" } ?: ""
        val place = event.location?.takeIf { it.isNotBlank() }?.let { ", מיקום: $it" } ?: ""
        return "${event.displayTitle}, $day בשעה ${HebrewFormat.time(event.start, zone)}$until$place."
    }

    private fun lines(events: List<CalendarEvent>) = events.joinToString("\n") { "• " + HebrewFormat.eventLine(it, zone) }

    private fun lastDay(window: EventWindow): LocalDate = window.to.minusNanos(1).atZone(zone).toLocalDate()

    companion object {
        const val HELP_TEXT = "אפשר לשאול למשל:\n" +
            "• מה יש לי היום?\n" +
            "• מה יש לי מחר?\n" +
            "• מתי הפגישה הבאה?\n" +
            "• מה יש לי עכשיו?\n" +
            "• מה יש לי השבוע?\n" +
            "• מה יש לי ביום שלישי?\n" +
            "• מתי הפגישה עם דנה? (חיפוש לפי מילה מהכותרת או מהמיקום)"
    }
}

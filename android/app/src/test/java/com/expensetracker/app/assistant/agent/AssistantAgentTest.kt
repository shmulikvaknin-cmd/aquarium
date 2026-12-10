package com.expensetracker.app.assistant.agent

import com.expensetracker.app.assistant.data.DemoEvents
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

class AssistantAgentTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private val today = LocalDate.of(2026, 12, 10)
    private val now = LocalDateTime.of(today, LocalTime.of(12, 0)).atZone(zone).toInstant()
    private val window = EventWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(8).atStartOfDay(zone).toInstant())
    private val agent = AssistantAgent(zone)
    private val demo = DemoEvents.create(now, zone)

    @Test
    fun todayListsAllOfTodaysEventsInOrder() {
        val answer = agent.answer("מה יש לי היום?", demo, now, window)
        assertEquals(6, answer.events.size)
        assertTrue(answer.text, answer.text.startsWith("היום יש לך 6 אירועים:"))
        assertEquals("יום הולדת לנועה", answer.events.first().title)
        assertTrue(answer.text.contains("09:30–10:30 · פגישת צוות שבועית · חדר ישיבות 3"))
    }

    @Test
    fun nextMeetingIsTheNextTimedEvent() {
        val answer = agent.answer("מתי הפגישה הבאה?", demo, now, window)
        assertEquals("שיחה עם דנה", answer.events.single().title)
        assertEquals("הפגישה הבאה: שיחה עם דנה, היום בשעה 13:00 (בעוד שעה).", answer.text)
    }

    @Test
    fun nextMeetingWithLocation() {
        val later = LocalDateTime.of(today, LocalTime.of(14, 0)).atZone(zone).toInstant()
        assertEquals(
            "הפגישה הבאה: רופא שיניים, היום בשעה 17:15 (בעוד 3 שעות ו-15 דקות), מיקום: מרכז רפואי.",
            agent.answer("מתי הפגישה הבאה?", demo, later, window).text,
        )
    }

    @Test
    fun emptyCalendarGivesClearAnswers() {
        assertEquals("אין לך אירועים היום.", agent.answer("מה יש לי היום", emptyList(), now, window).text)
        assertTrue(agent.answer("מתי הפגישה הבאה", emptyList(), now, window).text.startsWith("לא מצאתי פגישות נוספות"))
    }

    @Test
    fun searchFindsUpcomingEventsOnly() {
        val answer = agent.answer("מתי הפגישה עם דנה?", demo, now, window)
        assertEquals(listOf("שיחה עם דנה", "סקירת פרויקט עם דנה"), answer.events.map { it.title })
    }

    @Test
    fun dayOutsideTheReadWindowIsNotGuessed() {
        val shortWindow = EventWindow(window.from, today.plusDays(2).atStartOfDay(zone).toInstant())
        // Tuesday 15.12 is after the window.
        val answer = agent.answer("מה יש לי ביום שלישי?", demo, now, shortWindow)
        assertTrue(answer.text, answer.text.startsWith("קראתי רק את האירועים עד"))
    }

    @Test
    fun briefCountsTodayAndTomorrow() {
        val brief = agent.brief(demo, now)
        assertEquals("צהריים טובים", brief.greeting)
        assertEquals("יום חמישי, 10 בדצמבר", brief.dateText)
        assertEquals("היום יש לך 6 אירועים, ונשארו עוד 4.", brief.headline)
        assertEquals("שיחה עם דנה", brief.next?.title)
        assertEquals(2, brief.tomorrowCount)
    }

    @Test
    fun briefWhenTheDayIsOver() {
        val event = CalendarEvent("x", "x", today.atTime(8, 0).atZone(zone).toInstant(), today.atTime(9, 0).atZone(zone).toInstant(), false, null, CalendarSource.DEMO)
        assertEquals("כל האירועים של היום הסתיימו.", agent.brief(listOf(event), now).headline)
        assertEquals("אין לך אירועים היום.", agent.brief(emptyList(), now).headline)
    }

    @Test
    fun timeUntilInHebrew() {
        val t = now
        assertEquals("בעוד 5 דקות", HebrewFormat.timeUntil(t, t.plusSeconds(5 * 60)))
        assertEquals("בעוד שעתיים ו-10 דקות", HebrewFormat.timeUntil(t, t.plusSeconds(130 * 60)))
        assertEquals(null, HebrewFormat.timeUntil(t, t.plusSeconds(25 * 3600)))
    }
}

package com.expensetracker.app.assistant.api

import com.expensetracker.app.assistant.model.CalendarSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Uses Robolectric only because org.json is part of Android. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MicrosoftEventParserTest {

    private val zone = ZoneId.of("Asia/Jerusalem")

    @Test
    fun parsesTimedAllDayAndSkipsCancelledOrBroken() {
        val json = """
            {
              "value": [
                {"id": "1", "subject": "סקירה רבעונית", "isAllDay": false, "isCancelled": false,
                 "start": {"dateTime": "2026-12-10T07:30:00.0000000", "timeZone": "UTC"},
                 "end": {"dateTime": "2026-12-10T08:30:00.0000000", "timeZone": "UTC"},
                 "location": {"displayName": "Teams"}},
                {"id": "2", "subject": "חופשה", "isAllDay": true,
                 "start": {"dateTime": "2026-12-11T00:00:00.0000000", "timeZone": "UTC"},
                 "end": {"dateTime": "2026-12-13T00:00:00.0000000", "timeZone": "UTC"},
                 "location": {"displayName": ""}},
                {"id": "3", "subject": "בוטל", "isCancelled": true,
                 "start": {"dateTime": "2026-12-10T10:00:00.0000000", "timeZone": "UTC"},
                 "end": {"dateTime": "2026-12-10T11:00:00.0000000", "timeZone": "UTC"}},
                {"id": "4", "subject": "שבור", "start": {"dateTime": "not a date", "timeZone": "UTC"}},
                {"id": "5", "start": {"dateTime": "2026-12-10T12:00:00", "timeZone": "UTC"},
                 "end": {"dateTime": "2026-12-10T12:30:00", "timeZone": "UTC"}}
              ],
              "@odata.nextLink": "https://graph.microsoft.com/v1.0/me/calendarView?${'$'}skip=100"
            }
        """.trimIndent()

        val page = MicrosoftEventParser.parse(json, zone)
        assertEquals(listOf("1", "2", "5"), page.events.map { it.id })
        assertTrue(page.events.all { it.source == CalendarSource.MICROSOFT })
        assertEquals("https://graph.microsoft.com/v1.0/me/calendarView?\$skip=100", page.nextLink)

        val meeting = page.events[0]
        assertEquals("סקירה רבעונית", meeting.title)
        assertEquals("Teams", meeting.location)
        assertFalse(meeting.isAllDay)
        assertEquals(Instant.parse("2026-12-10T07:30:00Z"), meeting.start)
        assertEquals(Instant.parse("2026-12-10T08:30:00Z"), meeting.end)

        val holiday = page.events[1]
        assertTrue(holiday.isAllDay)
        assertNull(holiday.location)
        assertEquals(LocalDate.of(2026, 12, 11).atStartOfDay(zone).toInstant(), holiday.start)
        assertEquals(LocalDate.of(2026, 12, 13).atStartOfDay(zone).toInstant(), holiday.end)

        assertEquals("(ללא כותרת)", page.events[2].displayTitle)
    }

    @Test
    fun lastPageHasNoNextLink() {
        val page = MicrosoftEventParser.parse("""{"value": []}""", zone)
        assertTrue(page.events.isEmpty())
        assertNull(page.nextLink)
    }

    @Test
    fun nextLinkMustPointToGraph() {
        assertTrue(MicrosoftCalendarApi.isGraphUrl("https://graph.microsoft.com/v1.0/me/calendarView?\$skip=10"))
        assertFalse(MicrosoftCalendarApi.isGraphUrl("https://graph.microsoft.com.example.org/steal"))
        assertFalse(MicrosoftCalendarApi.isGraphUrl("http://graph.microsoft.com/v1.0/me"))
    }
}

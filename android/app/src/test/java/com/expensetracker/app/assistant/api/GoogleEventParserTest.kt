package com.expensetracker.app.assistant.api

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
class GoogleEventParserTest {

    private val zone = ZoneId.of("Asia/Jerusalem")

    @Test
    fun parsesTimedAllDayAndSkipsCancelledOrBroken() {
        val json = """
            {
              "items": [
                {"id": "1", "status": "confirmed", "summary": "פגישת צוות", "location": "חדר 3",
                 "start": {"dateTime": "2026-12-10T09:30:00+02:00"}, "end": {"dateTime": "2026-12-10T10:30:00+02:00"}},
                {"id": "2", "summary": "חופש", "start": {"date": "2026-12-11"}, "end": {"date": "2026-12-13"}},
                {"id": "3", "status": "cancelled", "start": {"dateTime": "2026-12-10T12:00:00Z"}},
                {"id": "4", "summary": "broken", "start": {"dateTime": "not a date"}},
                {"id": "5", "start": {"dateTime": "2026-12-10T12:00:00Z"}, "end": {"dateTime": "2026-12-10T13:00:00Z"}}
              ],
              "nextPageToken": "abc"
            }
        """.trimIndent()

        val page = GoogleEventParser.parse(json, zone)
        assertEquals(listOf("1", "2", "5"), page.events.map { it.id })
        assertEquals("abc", page.nextPageToken)

        val meeting = page.events[0]
        assertEquals("פגישת צוות", meeting.title)
        assertEquals("חדר 3", meeting.location)
        assertFalse(meeting.isAllDay)
        assertEquals(Instant.parse("2026-12-10T07:30:00Z"), meeting.start)

        val holiday = page.events[1]
        assertTrue(holiday.isAllDay)
        assertEquals(LocalDate.of(2026, 12, 11).atStartOfDay(zone).toInstant(), holiday.start)
        assertEquals(LocalDate.of(2026, 12, 13).atStartOfDay(zone).toInstant(), holiday.end)

        assertEquals("", page.events[2].title)
        assertEquals("(ללא כותרת)", page.events[2].displayTitle)
        assertNull(page.events[2].location)
    }

    @Test
    fun emptyAnswerHasNoEvents() {
        val page = GoogleEventParser.parse("{}", zone)
        assertTrue(page.events.isEmpty())
        assertNull(page.nextPageToken)
    }
}

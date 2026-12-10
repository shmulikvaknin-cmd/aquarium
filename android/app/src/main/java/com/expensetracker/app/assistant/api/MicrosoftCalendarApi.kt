package com.expensetracker.app.assistant.api

import com.expensetracker.app.assistant.model.CalendarEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Reads events from the signed-in user's default Outlook calendar with Microsoft Graph, read-only
 * (delegated permission Calendars.Read). Only GET requests are made.
 */
class MicrosoftCalendarApi(private val baseUrl: String = GRAPH_BASE) {

    suspend fun listEvents(accessToken: String, from: Instant, to: Instant, zone: ZoneId): List<CalendarEvent> =
        withContext(Dispatchers.IO) {
            val all = mutableListOf<CalendarEvent>()
            var url: String? = firstUrl(from, to)
            var pages = 0
            while (url != null && pages < MAX_PAGES) {
                val page = MicrosoftEventParser.parse(
                    httpGetWithBearer(url, accessToken, mapOf("Prefer" to "outlook.timezone=\"UTC\"")),
                    zone,
                )
                all += page.events
                // Follow the next page only if it points back to Microsoft Graph, so the token never goes elsewhere.
                url = page.nextLink?.takeIf { isGraphUrl(it) }
                pages++
            }
            all
        }

    private fun firstUrl(from: Instant, to: Instant): String {
        val format = DateTimeFormatter.ISO_LOCAL_DATE_TIME.withZone(ZoneOffset.UTC)
        val params = listOf(
            "startDateTime" to format.format(from),
            "endDateTime" to format.format(to),
            // Only the fields the assistant uses: no attendees, body, organizer or attachments.
            "\$select" to "id,subject,start,end,location,isAllDay,isCancelled",
            "\$orderby" to "start/dateTime",
            "\$top" to "100",
        )
        val query = params.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        return "$baseUrl/me/calendarView?$query"
    }

    companion object {
        const val GRAPH_BASE = "https://graph.microsoft.com/v1.0"
        private const val MAX_PAGES = 5

        fun isGraphUrl(url: String): Boolean = url.startsWith("https://graph.microsoft.com/")
    }
}

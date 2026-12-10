package com.expensetracker.app.assistant.api

import com.expensetracker.app.assistant.model.CalendarEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId

/** Why a calendar request failed. Messages never include tokens or event content. */
sealed class CalendarApiException(message: String) : Exception(message) {
    /** 401: the access token was rejected (expired or revoked). */
    class Unauthorized : CalendarApiException("unauthorized")
    /** 403: permission missing, API not enabled in the Cloud project, or blocked by an organisation admin. */
    class Forbidden : CalendarApiException("forbidden")
    class Http(val code: Int) : CalendarApiException("http $code")
    class Network(cause: IOException) : CalendarApiException("network") { init { initCause(cause) } }
}

/**
 * Reads events from the user's primary Google calendar with Google Calendar API v3, read-only.
 * Only GET requests are made; this class cannot create, change or delete anything.
 */
class GoogleCalendarApi(private val baseUrl: String = "https://www.googleapis.com/calendar/v3") {

    suspend fun listEvents(accessToken: String, from: Instant, to: Instant, zone: ZoneId): List<CalendarEvent> =
        withContext(Dispatchers.IO) {
            val all = mutableListOf<CalendarEvent>()
            var pageToken: String? = null
            var pages = 0
            do {
                val page = GoogleEventParser.parse(httpGetWithBearer(url(from, to, pageToken), accessToken), zone)
                all += page.events
                pageToken = page.nextPageToken
                pages++
            } while (pageToken != null && pages < MAX_PAGES)
            all
        }

    private fun url(from: Instant, to: Instant, pageToken: String?): String {
        val params = buildList {
            add("timeMin" to GoogleEventParser.rfc3339(from))
            add("timeMax" to GoogleEventParser.rfc3339(to))
            add("singleEvents" to "true") // expand recurring events into single occurrences
            add("orderBy" to "startTime")
            add("maxResults" to "250")
            // Ask only for the fields the assistant uses (no attendees, descriptions or attachments).
            add("fields" to "items(id,status,summary,location,start,end),nextPageToken")
            if (pageToken != null) add("pageToken" to pageToken)
        }
        val query = params.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }
        return "$baseUrl/calendars/primary/events?$query"
    }

    private companion object {
        const val MAX_PAGES = 5
    }
}

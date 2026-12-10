package com.expensetracker.app.assistant.api

import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

/** One page of the Google Calendar API "events.list" answer. */
data class GoogleEventsPage(val events: List<CalendarEvent>, val nextPageToken: String?)

/**
 * Reads the JSON of Google Calendar API events.list:
 * https://developers.google.com/calendar/api/v3/reference/events/list
 * Cancelled events and events that can't be read are skipped.
 */
object GoogleEventParser {

    fun parse(json: String, zone: ZoneId): GoogleEventsPage {
        val root = JSONObject(json)
        val items = root.optJSONArray("items")
        val events = buildList {
            if (items != null) {
                for (i in 0 until items.length()) {
                    items.optJSONObject(i)?.let { parseEvent(it, zone) }?.let(::add)
                }
            }
        }
        val next = root.optString("nextPageToken").takeIf { it.isNotEmpty() }
        return GoogleEventsPage(events, next)
    }

    private fun parseEvent(item: JSONObject, zone: ZoneId): CalendarEvent? {
        if (item.optString("status") == "cancelled") return null
        val id = item.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val startObj = item.optJSONObject("start") ?: return null
        val endObj = item.optJSONObject("end") ?: startObj

        val startDateTime = startObj.optString("dateTime")
        return runCatching {
            if (startDateTime.isNotEmpty()) {
                val start = OffsetDateTime.parse(startDateTime).toInstant()
                val end = endObj.optString("dateTime").takeIf { it.isNotEmpty() }
                    ?.let { OffsetDateTime.parse(it).toInstant() } ?: start
                CalendarEvent(id, item.optString("summary"), start, maxOf(start, end), false, location(item), CalendarSource.GOOGLE)
            } else {
                // All-day: "date" fields, end date is exclusive.
                val startDate = LocalDate.parse(startObj.getString("date"))
                val endDate = endObj.optString("date").takeIf { it.isNotEmpty() }?.let(LocalDate::parse)
                    ?.takeIf { it > startDate } ?: startDate.plusDays(1)
                CalendarEvent(
                    id, item.optString("summary"),
                    startDate.atStartOfDay(zone).toInstant(), endDate.atStartOfDay(zone).toInstant(),
                    true, location(item), CalendarSource.GOOGLE,
                )
            }
        }.getOrNull()
    }

    private fun location(item: JSONObject): String? = item.optString("location").takeIf { it.isNotBlank() }

    /** Instant -> RFC 3339 text for the timeMin/timeMax parameters. */
    fun rfc3339(instant: Instant): String = instant.toString()
}

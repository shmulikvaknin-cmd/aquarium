package com.expensetracker.app.assistant.api

import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** One page of the Microsoft Graph "calendarView" answer. */
data class MicrosoftEventsPage(val events: List<CalendarEvent>, val nextLink: String?)

/**
 * Reads the JSON of Microsoft Graph GET /me/calendarView:
 * https://learn.microsoft.com/graph/api/user-list-calendarview
 * Times are requested in UTC (header Prefer: outlook.timezone="UTC"). Cancelled and unreadable events are skipped.
 */
object MicrosoftEventParser {

    fun parse(json: String, zone: ZoneId): MicrosoftEventsPage {
        val root = JSONObject(json)
        val items = root.optJSONArray("value")
        val events = buildList {
            if (items != null) {
                for (i in 0 until items.length()) {
                    items.optJSONObject(i)?.let { parseEvent(it, zone) }?.let(::add)
                }
            }
        }
        val next = root.optString("@odata.nextLink").takeIf { it.isNotEmpty() }
        return MicrosoftEventsPage(events, next)
    }

    private fun parseEvent(item: JSONObject, zone: ZoneId): CalendarEvent? {
        if (item.optBoolean("isCancelled", false)) return null
        val id = item.optString("id").takeIf { it.isNotEmpty() } ?: return null
        val startObj = item.optJSONObject("start") ?: return null
        val endObj = item.optJSONObject("end") ?: startObj
        val title = item.optString("subject")
        val location = item.optJSONObject("location")?.optString("displayName")?.takeIf { it.isNotBlank() }

        return runCatching {
            val start = LocalDateTime.parse(startObj.getString("dateTime"))
            val end = LocalDateTime.parse(endObj.getString("dateTime"))
            if (item.optBoolean("isAllDay", false)) {
                // All-day events are whole dates; the end date is exclusive, like Google's.
                val firstDay = start.toLocalDate()
                val endDay: LocalDate = end.toLocalDate().takeIf { it > firstDay } ?: firstDay.plusDays(1)
                CalendarEvent(
                    id, title, firstDay.atStartOfDay(zone).toInstant(), endDay.atStartOfDay(zone).toInstant(),
                    true, location, CalendarSource.MICROSOFT,
                )
            } else {
                val startInstant = start.atZone(zoneOf(startObj)).toInstant()
                val endInstant = end.atZone(zoneOf(endObj)).toInstant()
                CalendarEvent(id, title, startInstant, maxOf(startInstant, endInstant), false, location, CalendarSource.MICROSOFT)
            }
        }.getOrNull()
    }

    /** Graph sends the zone we asked for ("UTC"). Anything unexpected is treated as UTC as well. */
    private fun zoneOf(obj: JSONObject): ZoneId =
        runCatching { ZoneId.of(obj.optString("timeZone", "UTC")) }.getOrDefault(ZoneOffset.UTC)
}

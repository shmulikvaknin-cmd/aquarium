package com.expensetracker.app.assistant.data

import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Made-up events around today, so the assistant screen can be tried without connecting an account. */
object DemoEvents {

    fun create(now: Instant, zone: ZoneId): List<CalendarEvent> {
        val today = now.atZone(zone).toLocalDate()
        fun at(dayOffset: Long, hour: Int, minute: Int = 0): Instant =
            today.plusDays(dayOffset).atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant()
        fun allDay(dayOffset: Long, days: Long = 1): Pair<Instant, Instant> =
            today.plusDays(dayOffset).atStartOfDay(zone).toInstant() to
                today.plusDays(dayOffset + days).atStartOfDay(zone).toInstant()

        var id = 0
        fun event(title: String, start: Instant, end: Instant, location: String? = null, allDay: Boolean = false) =
            CalendarEvent("demo-${id++}", title, start, end, allDay, location, CalendarSource.DEMO)

        val birthday = allDay(0)
        val trip = allDay(4, days = 2)
        return listOf(
            event("יום הולדת לנועה", birthday.first, birthday.second, allDay = true),
            event("ריצת בוקר", at(0, 7), at(0, 7, 45), "הפארק"),
            event("פגישת צוות שבועית", at(0, 9, 30), at(0, 10, 30), "חדר ישיבות 3"),
            event("שיחה עם דנה", at(0, 13), at(0, 13, 30)),
            event("רופא שיניים", at(0, 17, 15), at(0, 18), "מרכז רפואי"),
            event("ארוחת ערב משפחתית", at(0, 19, 30), at(0, 21)),
            event("סקירת פרויקט עם דנה", at(1, 11), at(1, 12), "זום"),
            event("איסוף מהגן", at(1, 16), at(1, 16, 30)),
            event("חוג יוגה", at(2, 18), at(2, 19), "סטודיו שקד"),
            event("טיול בצפון", trip.first, trip.second, allDay = true),
            event("פגישה עם רואה החשבון", at(6, 10), at(6, 11), "רחוב הרצל 12, תל אביב"),
        )
    }
}

package com.expensetracker.app.planner.logic

import com.expensetracker.app.planner.model.TaskItem
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** What the morning brief shows: today's tasks, what is late, and what comes next. */
data class MorningDigest(
    /** Open tasks due today (earlier today included), soonest first. */
    val today: List<TaskItem>,
    /** Open tasks from before today. */
    val overdue: List<TaskItem>,
    /** The next open task from now on, or the oldest late one. */
    val next: TaskItem?,
    /** Today's reminders still ahead. */
    val upcomingReminders: Int,
    /** Calendar events today; null when no calendar is connected. */
    val eventCount: Int?,
)

/** What the evening review shows. */
data class EveningReview(
    /** Marked done today (a repeating task counts for the occurrence done). */
    val doneToday: List<TaskItem>,
    /** Still open from today and from before. */
    val stillOpen: List<TaskItem>,
    /** Open tasks due tomorrow. */
    val tomorrow: List<TaskItem>,
)

/** Builds the morning brief and the evening review on the phone, from tasks (and the number of calendar events). */
object DailyDigest {

    private fun dayBounds(now: Long, zone: ZoneId, plusDays: Long = 0): LongRange {
        val day = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(plusDays)
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start until end
    }

    private val bySoonest = compareBy<TaskItem>({ it.dueAt ?: Long.MAX_VALUE }, { -it.priority.ordinal }, { it.id })

    fun morning(tasks: List<TaskItem>, eventCount: Int?, now: Long, zone: ZoneId): MorningDigest {
        val today = dayBounds(now, zone)
        val open = tasks.filter { !it.done && it.dueAt != null }
        val todays = open.filter { it.dueAt!! in today }.sortedWith(bySoonest)
        val overdue = open.filter { it.dueAt!! < today.first }.sortedWith(bySoonest)
        val next = open.filter { it.dueAt!! >= now }.minWithOrNull(bySoonest) ?: overdue.firstOrNull()
        return MorningDigest(
            today = todays,
            overdue = overdue,
            next = next,
            upcomingReminders = todays.count { it.dueAt!! >= now },
            eventCount = eventCount,
        )
    }

    fun evening(tasks: List<TaskItem>, now: Long, zone: ZoneId): EveningReview {
        val today = dayBounds(now, zone)
        val tomorrow = dayBounds(now, zone, plusDays = 1)
        return EveningReview(
            doneToday = tasks.filter { it.completedAt != null && it.completedAt in today }
                .sortedByDescending { it.completedAt },
            stillOpen = tasks.filter { !it.done && it.dueAt != null && it.dueAt < today.last + 1 }.sortedWith(bySoonest),
            tomorrow = tasks.filter { !it.done && it.dueAt != null && it.dueAt in tomorrow }.sortedWith(bySoonest),
        )
    }

    /** One short line for the morning notification and the top of the brief. */
    fun morningText(d: MorningDigest, now: Long, zone: ZoneId): String {
        val parts = mutableListOf<String>()
        parts += when (d.today.size) {
            0 -> "אין משימות להיום"
            1 -> "משימה אחת להיום"
            else -> "${d.today.size} משימות להיום"
        }
        if (d.overdue.isNotEmpty()) parts += if (d.overdue.size == 1) "אחת באיחור" else "${d.overdue.size} באיחור"
        d.eventCount?.let { parts += if (it == 0) "אין אירועים ביומן" else if (it == 1) "אירוע אחד ביומן" else "$it אירועים ביומן" }
        val next = d.next?.let { task -> " הבאה: ${task.title}" + (task.dueAt?.let { " (${PlannerFormat.due(it, now, zone)})" } ?: "") + "." }
        return parts.joinToString(" · ") + "." + (next ?: "")
    }

    fun eveningText(r: EveningReview): String {
        val done = when (r.doneToday.size) { 0 -> "לא סומנו משימות היום"; 1 -> "השלמת משימה אחת היום"; else -> "השלמת ${r.doneToday.size} משימות היום" }
        val open = when (r.stillOpen.size) { 0 -> "הכול סגור"; 1 -> "משימה אחת עדיין פתוחה"; else -> "${r.stillOpen.size} משימות עדיין פתוחות" }
        val tomorrow = if (r.tomorrow.isEmpty()) "" else " מחר: ${r.tomorrow.size}."
        return "$done · $open.$tomorrow"
    }

    /** Next time a daily notification at [minuteOfDay] should fire, strictly after [now]. */
    fun nextAt(minuteOfDay: Int, now: Long, zone: ZoneId): Long {
        val current = Instant.ofEpochMilli(now).atZone(zone)
        val time = LocalTime.of(minuteOfDay / 60, minuteOfDay % 60)
        var candidate = current.toLocalDate().atTime(time).atZone(zone)
        if (!candidate.toInstant().isAfter(current.toInstant())) candidate = current.toLocalDate().plusDays(1).atTime(time).atZone(zone)
        return candidate.toInstant().toEpochMilli()
    }
}

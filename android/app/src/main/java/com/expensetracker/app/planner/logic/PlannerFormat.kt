package com.expensetracker.app.planner.logic

import com.expensetracker.app.assistant.agent.HebrewFormat
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import java.time.Instant
import java.time.ZoneId

/** Hebrew text for tasks and reminders. */
object PlannerFormat {

    /** "היום 09:00", "מחר 21:30", "יום שלישי, 15 בדצמבר 08:00". */
    fun due(dueAt: Long, now: Long, zone: ZoneId): String {
        val instant = Instant.ofEpochMilli(dueAt)
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val day = instant.atZone(zone).toLocalDate()
        val dayText = HebrewFormat.relativeDay(day, today)
        val year = if (day.year != today.year) " ${day.year}" else ""
        return "$dayText$year ${HebrewFormat.time(instant, zone)}"
    }

    fun nag(minutes: Int): String = when (minutes) {
        0 -> "כבוי"
        60 -> "כל שעה"
        else -> "כל $minutes דקות"
    }

    /** One line under a task's title: due time, repeat, importance, category. */
    fun details(task: TaskItem, now: Long, zone: ZoneId): String = listOfNotNull(
        // Meetings are saved only in the app; the label says so, so they are not mistaken for calendar events.
        if (task.isMeeting) "פגישה · מקומי" else null,
        task.dueAt?.let { start ->
            due(start, now, zone) + (task.endAt?.takeIf { task.isMeeting }?.let {
                "–" + com.expensetracker.app.assistant.agent.HebrewFormat.time(Instant.ofEpochMilli(it), zone)
            } ?: "")
        },
        task.repeat.takeIf { it != Repeat.NONE }?.label,
        if (task.priority == Priority.HIGH) "חשוב" else null,
        task.category.takeIf { it.isNotBlank() },
    ).joinToString(" · ")

    /** What a new task will be, shown before it is saved. */
    fun taskSummary(task: TaskItem, now: Long, zone: ZoneId): String = buildString {
        append(if (task.dueAt != null) "תזכורת: " else "משימה: ")
        append(task.title)
        task.dueAt?.let { append("\nמתי: ").append(due(it, now, zone)) }
        if (task.repeat != Repeat.NONE) append("\nחזרה: ").append(task.repeat.label)
        if (task.priority != Priority.NORMAL) append("\nחשיבות: ").append(task.priority.label)
        if (task.dueAt == null) append("\nבלי מועד ובלי התראה.")
    }
}

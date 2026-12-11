package com.expensetracker.app.planner.logic

import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.planner.command.CommandAgent
import com.expensetracker.app.planner.model.TaskItem

/** What overlaps a planned meeting. Pure Kotlin; reads only what is already on the phone. */
object MeetingConflicts {

    /** A meeting's end, or an hour after its start when no end was saved. */
    fun endOf(task: TaskItem): Long? = task.dueAt?.let { task.endAt ?: (it + CommandAgent.MEETING_MINUTES * 60_000L) }

    /** Open meetings saved in the app that overlap [startAt, endAt). */
    fun local(tasks: List<TaskItem>, startAt: Long, endAt: Long, exceptId: Long? = null): List<TaskItem> =
        tasks.filter { t ->
            t.isMeeting && !t.done && t.id != exceptId && t.dueAt != null &&
                t.dueAt < endAt && endOf(t)!! > startAt
        }.sortedBy { it.dueAt }

    /** Calendar events that overlap. All-day events (birthdays, holidays) are not counted as a clash. */
    fun calendar(events: List<CalendarEvent>, startAt: Long, endAt: Long): List<CalendarEvent> =
        events.filter { !it.isAllDay && it.start.toEpochMilli() < endAt && it.end.toEpochMilli() > startAt }
            .sortedBy { it.start }
}

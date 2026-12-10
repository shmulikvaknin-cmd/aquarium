package com.expensetracker.app.planner.data

import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Sample tasks and lists for demo mode. Made up; never saved and never scheduled. */
object DemoPlannerData {

    fun create(now: Long, zone: ZoneId): InMemoryPlannerStore {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun at(daysFromToday: Long, hour: Int, minute: Int = 0) =
            today.plusDays(daysFromToday).atTime(LocalTime.of(hour, minute)).atZone(zone).toInstant().toEpochMilli()

        val tasks = listOf(
            TaskItem(id = 1, title = "לשלוח חשבונית ללקוח", dueAt = at(0, 9), priority = Priority.HIGH, category = "עבודה", createdAt = now, lastNotifiedAt = minOf(now, at(0, 9))),
            TaskItem(id = 2, title = "להתקשר לאינסטלטור", dueAt = at(0, 17, 30), category = "בית", phone = "03-0000000", notes = "לשאול על הברז במטבח", createdAt = now),
            TaskItem(id = 3, title = "לקחת ויטמינים", dueAt = at(1, 8), repeat = Repeat.DAILY, category = "אישי", createdAt = now),
            TaskItem(id = 4, title = "לחדש ביטוח רכב", dueAt = at(3, 10), priority = Priority.HIGH, category = "חשבונות", createdAt = now),
            TaskItem(id = 5, title = "לאסוף חבילה מהדואר", category = "סידורים", address = "רחוב הדוגמה 1", createdAt = now),
            TaskItem(id = 6, title = "להזמין תור לרופא שיניים", done = true, completedAt = now, createdAt = now),
        )
        val lists = listOf(
            PersonalList(id = 101, name = "קניות", createdAt = now),
            PersonalList(id = 102, name = "סידורים", createdAt = now),
            PersonalList(id = 103, name = "עבודה", createdAt = now),
            PersonalList(id = 104, name = "שיחות", createdAt = now),
        )
        val items = listOf(
            ListItem(id = 201, listId = 101, text = "חלב", createdAt = now),
            ListItem(id = 202, listId = 101, text = "לחם", createdAt = now),
            ListItem(id = 203, listId = 101, text = "עגבניות", done = true, createdAt = now),
            ListItem(id = 204, listId = 102, text = "להחזיר ספר לספרייה", createdAt = now),
            ListItem(id = 205, listId = 103, text = "להכין מצגת לישיבה", createdAt = now),
            ListItem(id = 206, listId = 104, text = "לחזור לדנה", createdAt = now),
        )
        return InMemoryPlannerStore(tasks, lists, items)
    }

    /** Sample "ממתין לתשובה" items for demo mode. */
    fun waiting(now: Long, zone: ZoneId): List<com.expensetracker.app.planner.waiting.WaitingItem> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun at(days: Long) = today.plusDays(days).atTime(LocalTime.of(9, 0)).atZone(zone).toInstant().toEpochMilli()
        return listOf(
            com.expensetracker.app.planner.waiting.WaitingItem(1, "רואה החשבון", "אישור על הדוח השנתי", checkAt = at(0), createdAt = now),
            com.expensetracker.app.planner.waiting.WaitingItem(2, "חברת הביטוח", "הצעת מחיר", checkAt = at(3), createdAt = now),
            com.expensetracker.app.planner.waiting.WaitingItem(3, "", "תוצאות בדיקת דם", checkAt = at(5), createdAt = now),
        )
    }
}

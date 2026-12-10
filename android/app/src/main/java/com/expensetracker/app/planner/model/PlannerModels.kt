package com.expensetracker.app.planner.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class Priority(val label: String) { LOW("נמוכה"), NORMAL("רגילה"), HIGH("גבוהה") }

enum class Repeat(val label: String) { NONE("ללא חזרה"), DAILY("כל יום"), WEEKLY("כל שבוע"), MONTHLY("כל חודש") }

/**
 * A task or reminder, stored only on the phone. A task with [dueAt] is a reminder: a notification is shown then.
 * Times are epoch milliseconds.
 */
@Entity(tableName = "tasks")
data class TaskItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val notes: String = "",
    /** When the task is due and the reminder fires. Null: a task with no date and no notification. */
    val dueAt: Long? = null,
    val priority: Priority = Priority.NORMAL,
    val category: String = "",
    val repeat: Repeat = Repeat.NONE,
    /** Remind again every this many minutes until the task is marked done. 0 = off. */
    val nagMinutes: Int = 0,
    /** Context kept with the reminder. Nothing is dialed or looked up automatically. */
    val phone: String = "",
    val address: String = "",
    val done: Boolean = false,
    /** Last time it was marked done (for a repeating task, the last occurrence done). */
    val completedAt: Long? = null,
    /** Last time a notification was shown for it. */
    val lastNotifiedAt: Long? = null,
    /** "Remind me again later" from the notification. */
    val snoozedUntil: Long? = null,
    val createdAt: Long = 0,
)

/** A personal list, such as shopping or errands. */
@Entity(tableName = "personal_lists")
data class PersonalList(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = 0,
)

@Entity(tableName = "list_items", indices = [Index("listId")])
data class ListItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val listId: Long,
    val text: String,
    val done: Boolean = false,
    val createdAt: Long = 0,
)

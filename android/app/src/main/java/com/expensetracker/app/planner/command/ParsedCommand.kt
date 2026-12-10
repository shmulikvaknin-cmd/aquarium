package com.expensetracker.app.planner.command

import com.expensetracker.app.planner.logic.ExpensePeriod
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.Repeat
import java.time.LocalDate
import java.time.LocalDateTime

enum class DayPart(val label: String) {
    MORNING("בבוקר"), NOON("בצהריים"), AFTERNOON("אחר הצהריים"), EVENING("בערב"), NIGHT("בלילה")
}

/** The date and time words found in a command, before deciding whether they are clear enough. */
data class WhenWords(
    val date: LocalDate? = null,
    /** Hour as written (0–23). */
    val hour: Int? = null,
    val minute: Int = 0,
    /** True when the hour can only mean one time of day ("21:00", "08:30", "13"). */
    val hourIsExact: Boolean = false,
    val dayPart: DayPart? = null,
    /** A complete moment, from "בעוד חצי שעה". */
    val exact: LocalDateTime? = null,
    val repeat: Repeat = Repeat.NONE,
    /** "בלי מועד": a task with no date and no notification. */
    val noDate: Boolean = false,
    /** A day word said "today" explicitly ("היום", "הערב"). */
    val saidToday: Boolean = false,
)

/** What a command asked for, recognised locally with Hebrew word rules. No AI service is used. */
sealed interface ParsedCommand {
    data class CreateTask(
        val title: String,
        val reminder: Boolean,
        val whenWords: WhenWords,
        val priority: Priority,
    ) : ParsedCommand

    data class AddToList(val items: List<String>, val listName: String?) : ParsedCommand

    data class ExpenseQuestion(val period: ExpensePeriod?, val category: String?) : ParsedCommand

    data class TaskQuestion(val scope: TaskScope) : ParsedCommand

    /** "אני מחכה לתשובה מדני על ההצעה". [who] is empty for a result ("מחכה לתוצאות בדיקה"). */
    data class Waiting(val who: String, val what: String) : ParsedCommand

    /** "מה מצב התקציב?" */
    data object BudgetQuestion : ParsedCommand

    data object Unknown : ParsedCommand
}

enum class TaskScope { TODAY, TOMORROW, OVERDUE, OPEN }

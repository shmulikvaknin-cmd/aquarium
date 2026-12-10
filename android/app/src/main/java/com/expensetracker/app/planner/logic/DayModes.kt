package com.expensetracker.app.planner.logic

import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.TaskItem

/** A view of the day that shows only what fits it. It only filters: nothing is changed or hidden for good. */
enum class DayMode(val label: String) { ALL("הכול"), WORK("יום עבודה"), ERRANDS("סידורים"), CLOSING("סגירת יום") }

object DayModes {
    private val workWords = listOf("עבודה", "משרד", "לקוח", "פגישה", "פרויקט", "דוח", "work")
    private val errandWords = listOf("סידורים", "סידור", "קניות", "קנייה", "לקנות", "דואר", "בנק", "סופר", "איסוף", "לאסוף")

    private fun words(mode: DayMode) = when (mode) {
        DayMode.WORK -> workWords
        DayMode.ERRANDS -> errandWords
        else -> emptyList()
    }

    private fun hits(mode: DayMode, vararg text: String): Boolean {
        val haystack = text.joinToString(" ") { PlannerSearch.normalize(it) }
        return words(mode).any { haystack.contains(it) }
    }

    /** The task fits the mode by its category, or by a word in its title. */
    fun taskFits(mode: DayMode, task: TaskItem): Boolean = when (mode) {
        DayMode.ALL, DayMode.CLOSING -> true
        else -> hits(mode, task.category) || hits(mode, task.title)
    }

    fun listFits(mode: DayMode, list: PersonalList): Boolean = when (mode) {
        DayMode.WORK, DayMode.ERRANDS -> hits(mode, list.name)
        else -> false
    }

    /** Open tasks of the mode, overdue and soonest first, undated last. */
    fun openTasks(mode: DayMode, tasks: List<TaskItem>): List<TaskItem> =
        tasks.filter { !it.done && taskFits(mode, it) }.sortedWith(PlannerSearch.taskOrder)
}

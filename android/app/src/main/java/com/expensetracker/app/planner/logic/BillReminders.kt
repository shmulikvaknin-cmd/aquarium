package com.expensetracker.app.planner.logic

import com.expensetracker.app.planner.model.TaskItem

/** Reminders of recurring bills (חשמל, ארנונה...): the assistant's tasks in one category. Nothing is paid. */
object BillReminders {

    /** The category reminders of recurring bills are saved under. */
    const val CATEGORY = "חשבונות"

    private fun key(category: String) = category.trim().lowercase()

    /** Tasks in the [CATEGORY] category, open ones first, soonest first. */
    fun of(tasks: List<TaskItem>): List<TaskItem> =
        tasks.filter { key(it.category) == key(CATEGORY) }.sortedWith(compareBy({ it.done }, { it.dueAt ?: Long.MAX_VALUE }))
}

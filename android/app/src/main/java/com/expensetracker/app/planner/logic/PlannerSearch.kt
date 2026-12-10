package com.expensetracker.app.planner.logic

import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.TaskItem
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

enum class TaskFilter(val label: String) { OPEN("פתוחות"), TODAY("להיום"), DONE("בוצעו"), ALL("הכול") }

enum class ItemFilter(val label: String) { ALL("הכול"), OPEN("לא סומנו"), DONE("סומנו") }

/** Local search and filtering of tasks and lists. Nothing leaves the phone. */
object PlannerSearch {

    private val niqqud = Regex("[\\u0591-\\u05C7]")
    private val spaces = Regex("\\s+")

    fun normalize(text: String): String =
        text.replace(niqqud, "").replace("״", "").replace("׳", "").lowercase().replace(spaces, " ").trim()

    /** Every word of [query] appears in [fields] (in any order). A blank query matches everything. */
    fun matches(query: String, vararg fields: String): Boolean {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val haystack = fields.joinToString(" ") { normalize(it) }
        return words.all { word -> haystack.contains(word) || (word.length > 2 && word.startsWith("ה") && haystack.contains(word.drop(1))) }
    }

    fun isDueBy(task: TaskItem, day: LocalDate, zone: ZoneId): Boolean {
        val due = task.dueAt ?: return false
        return !Instant.ofEpochMilli(due).atZone(zone).toLocalDate().isAfter(day)
    }

    /**
     * Tasks matching [query] and [filter]. Open tasks: overdue and soonest first, then by importance; tasks with
     * no date last. Done tasks: most recently done first.
     */
    fun filterTasks(tasks: List<TaskItem>, query: String, filter: TaskFilter, now: Long, zone: ZoneId): List<TaskItem> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val filtered = tasks.filter { task ->
            val byFilter = when (filter) {
                TaskFilter.OPEN -> !task.done
                TaskFilter.TODAY -> !task.done && isDueBy(task, today, zone)
                TaskFilter.DONE -> task.done
                TaskFilter.ALL -> true
            }
            byFilter && matches(query, task.title, task.notes, task.category, task.phone, task.address)
        }
        return filtered.sortedWith(taskOrder)
    }

    val taskOrder: Comparator<TaskItem> = compareBy<TaskItem> { it.done }
        .thenBy { if (it.done) -(it.completedAt ?: 0) else (it.dueAt ?: Long.MAX_VALUE) }
        .thenByDescending { it.priority.ordinal }
        .thenBy { it.createdAt }
        .thenBy { it.id }

    /** Items of one list: unchecked first, each group in the order added. */
    fun filterItems(items: List<ListItem>, query: String, filter: ItemFilter): List<ListItem> =
        items.filter { item ->
            val byFilter = when (filter) {
                ItemFilter.ALL -> true
                ItemFilter.OPEN -> !item.done
                ItemFilter.DONE -> item.done
            }
            byFilter && matches(query, item.text)
        }.sortedWith(compareBy<ListItem> { it.done }.thenBy { it.createdAt }.thenBy { it.id })

    /** "הקניות", "רשימת קניות" and "קניות" all name the list "קניות". */
    fun listKey(name: String): String {
        var key = normalize(name).removePrefix("רשימת ").removePrefix("רשימה ").trim()
        if (key.length > 2 && key.startsWith("ה")) key = key.drop(1)
        return key
    }

    fun findList(lists: List<PersonalList>, name: String): PersonalList? {
        val key = listKey(name)
        if (key.isEmpty()) return null
        return lists.firstOrNull { listKey(it.name) == key }
    }
}

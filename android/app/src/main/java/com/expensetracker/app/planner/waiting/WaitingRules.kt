package com.expensetracker.app.planner.waiting

import com.expensetracker.app.planner.logic.PlannerSearch
import com.expensetracker.app.planner.model.TaskItem
import java.time.Instant
import java.time.ZoneId

/** Pure rules for the waiting list: order, what needs checking, and turning an item into a reminder. */
object WaitingRules {

    /** Open first; among them those to check soonest (overdue first), undated last; then done, latest first. */
    val order: Comparator<WaitingItem> = compareBy<WaitingItem> { it.done }
        .thenBy { if (it.done) -(it.doneAt ?: 0) else (it.checkAt ?: Long.MAX_VALUE) }
        .thenBy { it.id }

    /** Open items whose check date is today or earlier. */
    fun dueForCheck(items: List<WaitingItem>, now: Long, zone: ZoneId): List<WaitingItem> {
        val endOfToday = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return items.filter { !it.done && it.checkAt != null && it.checkAt < endOfToday }.sortedWith(order)
    }

    fun filter(items: List<WaitingItem>, query: String, showDone: Boolean): List<WaitingItem> =
        items.filter { (showDone || !it.done) && PlannerSearch.matches(query, it.who, it.what, it.notes) }.sortedWith(order)

    /** A reminder draft to check on [item]. It is only saved after the user approves it in the editor. */
    fun toReminder(item: WaitingItem, fallbackAt: Long): TaskItem = TaskItem(
        title = "לבדוק: " + item.title,
        notes = item.notes,
        dueAt = item.checkAt ?: fallbackAt,
        category = "מעקב",
    )
}

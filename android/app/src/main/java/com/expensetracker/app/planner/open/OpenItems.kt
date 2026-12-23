package com.expensetracker.app.planner.open

import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.waiting.WaitingItem

/** The three groups of the "מה פתוח" screen. */
enum class OpenGroup(val label: String) {
    NEEDS_ME("צריך אותי"), WAITING("ממתין לתשובה"), CLOSED("נסגר")
}

enum class OpenSource { TASK, WAITING }

/**
 * One row of "מה פתוח". It is a view over data that already exists: an open task needs the user,
 * an open waiting item is waiting for a reply, and anything done is closed. Nothing is duplicated.
 */
data class OpenEntry(
    val source: OpenSource,
    val id: Long,
    val title: String,
    val group: OpenGroup,
    val dueAt: Long?,
    val amountAgorot: Long?,
    val nextStep: String,
    val task: TaskItem? = null,
    val waiting: WaitingItem? = null,
)

/** What the add/edit form of "מה פתוח" returns. [dueAt] is epoch milliseconds, or null. */
data class OpenDraft(
    val title: String,
    val group: OpenGroup,
    val dueAt: Long?,
    val amountAgorot: Long?,
    val nextStep: String,
)

object OpenRules {

    fun entries(tasks: List<TaskItem>, waiting: List<WaitingItem>): List<OpenEntry> {
        val fromTasks = tasks.map { task ->
            OpenEntry(
                source = OpenSource.TASK, id = task.id, title = task.title,
                group = if (task.done) OpenGroup.CLOSED else OpenGroup.NEEDS_ME,
                dueAt = task.dueAt, amountAgorot = task.amountAgorot, nextStep = task.nextStep, task = task,
            )
        }
        val fromWaiting = waiting.map { item ->
            OpenEntry(
                source = OpenSource.WAITING, id = item.id, title = item.title,
                group = if (item.done) OpenGroup.CLOSED else OpenGroup.WAITING,
                dueAt = item.checkAt, amountAgorot = item.amountAgorot, nextStep = item.nextStep, waiting = item,
            )
        }
        return (fromTasks + fromWaiting).sortedWith(
            compareBy<OpenEntry> { it.group.ordinal }
                .thenBy { it.dueAt ?: Long.MAX_VALUE }
                .thenBy { it.title }
        )
    }

    fun inGroup(entries: List<OpenEntry>, group: OpenGroup): List<OpenEntry> = entries.filter { it.group == group }

    /** The home-screen banner count. */
    fun needsMeCount(tasks: List<TaskItem>): Int = tasks.count { !it.done }
}

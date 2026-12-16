package com.expensetracker.app.planner.logic

import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.bridge.SpendingRecord
import com.expensetracker.app.bridge.Shekels
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.TaskItem
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Where a search result came from. Shown on every result. */
enum class ResultSource(val label: String) { TASK("משימה"), LIST("רשימה"), WAITING("ממתין"), EXPENSE("הוצאה"), CALENDAR("יומן"), GMAIL("Gmail") }

data class SearchResult(
    val source: ResultSource,
    val title: String,
    val subtitle: String,
    /** Extra detail on the source, e.g. "Google" for a calendar event. */
    val sourceDetail: String? = null,
    val taskId: Long? = null,
    val listId: Long? = null,
    val expenseId: Long? = null,
    /** A "ממתין לתשובה" item: opens that tab. */
    val waiting: Boolean = false,
)

/**
 * One search across tasks, lists, expenses and calendar events. It runs on the phone over data already on it.
 * Calendar events are searched only when [events] is given, i.e. when a calendar is connected (or in demo mode).
 */
object PersonalSearch {
    private const val PER_SOURCE = 30
    private val eventTime = DateTimeFormatter.ofPattern("d.M HH:mm")
    private val eventDay = DateTimeFormatter.ofPattern("d.M")

    fun search(
        query: String,
        tasks: List<TaskItem>,
        lists: List<PersonalList>,
        items: List<ListItem>,
        expenses: List<SpendingRecord>,
        events: List<CalendarEvent>?,
        now: Long,
        zone: ZoneId,
        waiting: List<com.expensetracker.app.planner.waiting.WaitingItem> = emptyList(),
        /** Gmail messages read in this session (only when Gmail is connected and the user scanned). */
        mail: List<com.expensetracker.app.gmail.MailMessage> = emptyList(),
    ): List<SearchResult> {
        if (PlannerSearch.normalize(query).isEmpty()) return emptyList()
        fun hit(vararg fields: String) = PlannerSearch.matches(query, *fields)

        val taskResults = tasks.filter { hit(it.title, it.notes, it.category, it.phone, it.address) }
            .sortedWith(PlannerSearch.taskOrder).take(PER_SOURCE).map { task ->
                SearchResult(
                    ResultSource.TASK, task.title,
                    listOfNotNull(
                        if (task.done) "בוצעה" else null,
                        task.dueAt?.let { PlannerFormat.due(it, now, zone) },
                        task.category.ifBlank { null },
                    ).joinToString(" · ").ifEmpty { "ללא תאריך" },
                    taskId = task.id,
                )
            }

        val listNames = lists.associate { it.id to it.name }
        val listResults = lists.filter { hit(it.name) }.map {
            SearchResult(ResultSource.LIST, it.name, "רשימה", listId = it.id)
        } + items.filter { it.listId in listNames && hit(it.text) }.sortedBy { it.done }.map { item ->
            SearchResult(
                ResultSource.LIST, item.text,
                "ברשימת ${listNames.getValue(item.listId)}" + if (item.done) " · סומן" else "",
                listId = item.listId,
            )
        }

        val expenseResults = expenses
            .filter { hit(it.description, it.category, Shekels.formatNumber(it.amountAgorot), it.date) }
            .sortedByDescending { it.date }.take(PER_SOURCE).map {
                SearchResult(
                    ResultSource.EXPENSE, it.description.ifBlank { it.category },
                    "${Shekels.format(it.amountAgorot)} · ${it.category} · ${it.date}",
                    expenseId = it.id,
                )
            }

        val eventResults = events.orEmpty().filter { hit(it.title, it.location.orEmpty()) }
            .sortedBy { it.start }.take(PER_SOURCE).map {
                val start = it.start.atZone(zone)
                SearchResult(
                    ResultSource.CALENDAR, it.displayTitle,
                    listOfNotNull(
                        if (it.isAllDay) start.format(eventDay) + " (כל היום)" else start.format(eventTime),
                        it.location?.takeIf { l -> l.isNotBlank() },
                    ).joinToString(" · "),
                    sourceDetail = it.source.label,
                )
            }

        val waitingResults = waiting.filter { hit(it.who, it.what, it.notes) }
            .sortedWith(com.expensetracker.app.planner.waiting.WaitingRules.order).take(PER_SOURCE).map {
                SearchResult(
                    ResultSource.WAITING, it.title,
                    if (it.done) "התקבל" else it.checkAt?.let { at -> "לבדוק: " + PlannerFormat.due(at, now, zone) } ?: "ממתין",
                    waiting = true,
                )
            }

        val mailResults = mail.filter { hit(it.subject, it.from, it.snippet) }.sortedByDescending { it.date }.take(PER_SOURCE).map {
            SearchResult(ResultSource.GMAIL, it.subject, "מאת ${it.from} · ${it.date.atZone(zone).format(eventDay)}")
        }

        return taskResults + listResults.take(PER_SOURCE) + waitingResults + expenseResults + eventResults + mailResults
    }
}

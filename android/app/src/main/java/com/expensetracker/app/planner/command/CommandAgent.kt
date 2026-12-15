package com.expensetracker.app.planner.command

import com.expensetracker.app.assistant.agent.AssistantAgent
import com.expensetracker.app.assistant.agent.EventWindow
import com.expensetracker.app.assistant.agent.HebrewFormat
import com.expensetracker.app.assistant.agent.Question
import com.expensetracker.app.assistant.agent.QuestionParser
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.bridge.FinanceSnapshot
import com.expensetracker.app.bridge.SpendingRecord
import com.expensetracker.app.planner.logic.ExpensePeriod
import com.expensetracker.app.planner.logic.MeetingConflicts
import com.expensetracker.app.planner.logic.ExpenseQuestions
import com.expensetracker.app.planner.logic.PlannerFormat
import com.expensetracker.app.planner.logic.PlannerSearch
import com.expensetracker.app.planner.logic.ReminderRules
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskKind
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.model.ListItem
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** Calendar events already read (or demo events), when a calendar is available. */
data class CalendarSnapshot(val events: List<CalendarEvent>, val window: EventWindow)

/** Everything a command may read. All of it is already on the phone. */
data class CommandContext(
    val now: Long,
    val tasks: List<TaskItem> = emptyList(),
    val lists: List<PersonalList> = emptyList(),
    val items: List<ListItem> = emptyList(),
    val expenses: List<SpendingRecord> = emptyList(),
    val calendar: CalendarSnapshot? = null,
    /** "מה מצב התקציב?" is answered by the expense tracker, through the bridge. Null: not available. */
    val budgetAnswer: ((java.time.YearMonth) -> String)? = null,
)

/** Something that changes saved data. It is only done after the user presses "אישור". */
sealed interface PlannedAction {
    data class AddTask(val task: TaskItem) : PlannedAction
    /** [listId] null: the list does not exist yet and will be created with [listName]. */
    data class AddListItems(val listId: Long?, val listName: String, val items: List<String>) : PlannedAction
    data class AddWaiting(val item: com.expensetracker.app.planner.waiting.WaitingItem) : PlannedAction
}

data class ClarifyOption(val label: String, val followUp: String)

sealed interface CommandOutcome {
    /** A read-only answer. Nothing was changed. */
    data class Answer(val text: String) : CommandOutcome
    /** What was understood, waiting for the user to approve, edit or cancel. */
    data class Confirm(val action: PlannedAction, val summary: String) : CommandOutcome
    /**
     * A question back instead of a guess. Each option is a complete follow-up command; a typed answer is
     * appended to the original command after [freeTextPrefix].
     */
    data class Clarify(val question: String, val options: List<ClarifyOption>, val freeTextPrefix: String) : CommandOutcome
    data class NotUnderstood(val text: String) : CommandOutcome
}

/**
 * Decides what to do with a typed command: answer a question, ask for what is missing, or describe an action for
 * the user to approve. Runs entirely on the phone. It never saves anything itself.
 */
class CommandAgent(private val zone: ZoneId) {

    fun handle(text: String, ctx: CommandContext): CommandOutcome {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return CommandOutcome.NotUnderstood(HELP)
        val now = LocalDateTime.ofInstant(Instant.ofEpochMilli(ctx.now), zone)
        return when (val parsed = CommandParser.parse(trimmed, now.toLocalDate(), now)) {
            is ParsedCommand.CreateTask -> resolveTask(trimmed, parsed, ctx, now)
            is ParsedCommand.AddToList -> resolveList(trimmed, parsed, ctx)
            is ParsedCommand.ExpenseQuestion -> resolveExpense(trimmed, parsed, ctx, now.toLocalDate())
            is ParsedCommand.TaskQuestion -> CommandOutcome.Answer(taskAnswer(parsed.scope, ctx, now.toLocalDate()))
            is ParsedCommand.Waiting -> resolveWaiting(parsed, now)
            ParsedCommand.BudgetQuestion -> CommandOutcome.Answer(
                ctx.budgetAnswer?.invoke(java.time.YearMonth.from(now.toLocalDate())) ?: FinanceSnapshot.NO_BUDGET_DATA
            )
            ParsedCommand.Unknown -> fallback(trimmed, ctx, now.toLocalDate())
        }
    }

    // ---- Tasks ----

    private fun resolveTask(text: String, p: ParsedCommand.CreateTask, ctx: CommandContext, now: LocalDateTime): CommandOutcome {
        val w = p.whenWords
        if (p.title.isBlank()) {
            return CommandOutcome.Clarify(if (p.reminder) "על מה להזכיר לך?" else "מה המשימה?", emptyList(), " ")
        }
        val today = now.toLocalDate()
        if (w.dateOptions.size == 2) return askWhichDay(text, w.dateOptions, today)
        var note: String? = null
        val due: LocalDateTime? = when {
            w.noDate && !p.meeting -> null
            w.exact != null -> w.exact
            else -> {
                var hour = w.hour
                if (hour != null && !w.hourIsExact) {
                    val part = w.dayPart ?: return askDayPart(text, hour, w.minute)
                    hour = applyDayPart(part, hour)
                }
                when {
                    hour != null -> {
                        val time = LocalTime.of(hour, w.minute)
                        val date = w.date
                        if (date == null) {
                            val candidate = today.atTime(time)
                            if (candidate.isAfter(now)) candidate else {
                                note = "השעה ${HebrewFormat.time(candidate.atZone(zone).toInstant(), zone)} היום כבר עברה, לכן זה למחר."
                                candidate.plusDays(1)
                            }
                        } else {
                            val candidate = date.atTime(time)
                            if (!candidate.isAfter(now)) {
                                if (date == today && w.repeat == Repeat.NONE) {
                                    note = "השעה הזו היום כבר עברה, לכן זה למחר."
                                    candidate.plusDays(1)
                                } else if (w.repeat != Repeat.NONE) {
                                    candidate
                                } else {
                                    return CommandOutcome.Answer("המועד ${HebrewFormat.date(date)} כבר עבר. נסה מועד אחר.")
                                }
                            } else candidate
                        }
                    }
                    w.dayPart != null -> return askTimeIn(text, w.dayPart, w.date, today)
                    w.date != null || w.repeat != Repeat.NONE -> return askTimeIn(text, null, w.date, today)
                    p.meeting -> return CommandOutcome.Clarify("מתי הפגישה? למשל: \"מחר בשעה 16:00\"", emptyList(), " ")
                    p.reminder -> return askWhen(text, now)
                    else -> null
                }
            }
        }
        if (p.meeting && due != null) return resolveMeeting(p, due, ctx, note)
        val task = TaskItem(
            title = p.title,
            dueAt = due?.atZone(zone)?.toInstant()?.toEpochMilli(),
            priority = p.priority,
            repeat = if (due == null) Repeat.NONE else w.repeat,
            createdAt = ctx.now,
        ).let { ReminderRules.edited(null, it, ctx.now) }
        val summary = PlannerFormat.taskSummary(task, ctx.now, zone) + (note?.let { "\n$it" } ?: "")
        return CommandOutcome.Confirm(PlannedAction.AddTask(task), summary)
    }

    /** A meeting is kept only on the phone. Overlaps with the calendar and with other local meetings are shown. */
    private fun resolveMeeting(p: ParsedCommand.CreateTask, start: LocalDateTime, ctx: CommandContext, note: String?): CommandOutcome {
        val startAt = start.atZone(zone).toInstant().toEpochMilli()
        val endAt = startAt + MEETING_MINUTES * 60_000L
        val meeting = TaskItem(
            title = p.title,
            dueAt = startAt,
            endAt = endAt,
            kind = TaskKind.MEETING,
            priority = p.priority,
            repeat = p.whenWords.repeat,
            createdAt = ctx.now,
        ).let { ReminderRules.edited(null, it, ctx.now) }
        val summary = buildString {
            append("פגישה: ").append(p.title)
            append("\nמתי: ").append(PlannerFormat.due(startAt, ctx.now, zone))
            append("–").append(HebrewFormat.time(Instant.ofEpochMilli(endAt), zone))
            if (meeting.repeat != Repeat.NONE) append("\nחזרה: ").append(meeting.repeat.label)
            append("\nנשמרת באפליקציה בלבד, לא ביומן Google. תקבל התראה בתחילת הפגישה.")
            note?.let { append("\n").append(it) }
            append("\n").append(conflictText(startAt, endAt, ctx))
        }
        return CommandOutcome.Confirm(PlannedAction.AddTask(meeting), summary)
    }

    /** What else is planned at the same time. Says plainly when the calendar could not be checked. */
    fun conflictText(startAt: Long, endAt: Long, ctx: CommandContext): String {
        val local = MeetingConflicts.local(ctx.tasks, startAt, endAt)
        val calendar = ctx.calendar?.let { MeetingConflicts.calendar(it.events, startAt, endAt) }
        val lines = local.map { "• ${it.title} (באפליקציה, ${HebrewFormat.time(Instant.ofEpochMilli(it.dueAt!!), zone)})" } +
            calendar.orEmpty().map { "• ${it.title} (ביומן, ${HebrewFormat.timeRange(it, zone)})" }
        val calendarChecked = ctx.calendar != null
        val head = when {
            lines.isNotEmpty() -> "⚠ התנגשות עם:\n" + lines.joinToString("\n")
            calendarChecked -> "אין התנגשות ביומן ובאפליקציה."
            else -> "אין התנגשות עם פגישות באפליקציה."
        }
        return if (calendarChecked) head else "$head\n(היומן לא מחובר, לכן לא בדקתי התנגשויות ביומן.)"
    }

    /** "חמישי הבא" or a weekday said on that day: two dates, the user picks. */
    private fun askWhichDay(text: String, options: List<LocalDate>, today: LocalDate): CommandOutcome.Clarify {
        val (first, second) = options
        val dayName = HebrewFormat.dayName(first.dayOfWeek)
        fun dm(d: LocalDate) = "%d/%d".format(d.dayOfMonth, d.monthValue)
        val question = if (first == today) {
            "התכוונת להיום (${dm(first)}) או ליום $dayName הבא (${dm(second)})?"
        } else {
            "התכוונת ליום $dayName הקרוב (${dm(first)}) או לזה שאחריו (${dm(second)})?"
        }
        val labels = if (first == today) listOf("היום (${dm(first)})", "$dayName הבא (${dm(second)})")
        else listOf("$dayName הקרוב (${dm(first)})", "זה שאחריו (${dm(second)})")
        val clarifyOptions = options.zip(labels).map { (d, label) ->
            ClarifyOption(label, "$text ב-${"%02d/%02d/%d".format(d.dayOfMonth, d.monthValue, d.year)}")
        }
        return CommandOutcome.Clarify(question, clarifyOptions, " ")
    }

    private fun applyDayPart(part: DayPart, hour: Int): Int = when (part) {
        DayPart.MORNING -> if (hour == 12) 0 else hour
        DayPart.NOON -> if (hour in 1..5) hour + 12 else hour
        DayPart.AFTERNOON, DayPart.EVENING -> if (hour < 12) hour + 12 else hour
        DayPart.NIGHT -> when (hour) { 12 -> 0; in 6..11 -> hour + 12; else -> hour }
    }

    private fun hhmm(hour: Int, minute: Int) = "%02d:%02d".format(hour, minute)

    /** "בתשע" could be 09:00 or 21:00. */
    private fun askDayPart(text: String, hour: Int, minute: Int): CommandOutcome.Clarify {
        val (first, second) = when (hour) {
            12 -> DayPart.NOON to DayPart.NIGHT
            in 1..5 -> DayPart.NIGHT to DayPart.AFTERNOON
            else -> DayPart.MORNING to DayPart.EVENING
        }
        val options = listOf(first, second).map { part ->
            ClarifyOption("${part.label} (${hhmm(applyDayPart(part, hour), minute)})", "$text ${part.label}")
        }
        return CommandOutcome.Clarify("בשעה ${hhmm(hour, minute).removePrefix("0")} – ${first.label} או ${second.label}?", options, " ")
    }

    private fun askTimeIn(text: String, part: DayPart?, date: LocalDate?, today: LocalDate): CommandOutcome.Clarify {
        val hours = when (part) {
            DayPart.MORNING -> listOf(7, 8, 9, 10)
            DayPart.NOON -> listOf(12, 13, 14)
            DayPart.AFTERNOON -> listOf(14, 15, 16, 17)
            DayPart.EVENING -> listOf(18, 19, 20, 21)
            DayPart.NIGHT -> listOf(21, 22, 23)
            null -> listOf(8, 9, 12, 18, 20)
        }
        val dayText = date?.let { " " + HebrewFormat.relativeDay(it, today).let { d -> if (d.startsWith("יום") || d.startsWith("שבת")) "ב$d" else d } } ?: ""
        val question = "באיזו שעה$dayText${part?.let { " " + it.label } ?: ""}?"
        return CommandOutcome.Clarify(question, hours.map { ClarifyOption(hhmm(it, 0), "$text בשעה ${hhmm(it, 0)}") }, " בשעה ")
    }

    private fun askWhen(text: String, now: LocalDateTime): CommandOutcome.Clarify {
        val options = buildList {
            if (now.hour < 17) add(ClarifyOption("היום ב-18:00", "$text היום בשעה 18:00"))
            add(ClarifyOption("מחר ב-09:00", "$text מחר בשעה 09:00"))
            add(ClarifyOption("בלי מועד (משימה בלבד)", "$text בלי מועד"))
        }
        return CommandOutcome.Clarify("מתי להזכיר לך?", options, " ")
    }

    // ---- Lists ----

    private fun resolveList(text: String, p: ParsedCommand.AddToList, ctx: CommandContext): CommandOutcome {
        if (p.items.isEmpty()) return CommandOutcome.Clarify("מה להוסיף?", emptyList(), " ")
        val itemsText = p.items.joinToString(", ")
        val name = p.listName
        if (name == null) {
            val options = ctx.lists.map { ClarifyOption(it.name, "הוסף $itemsText לרשימת ${it.name}") }
            return CommandOutcome.Clarify("לאיזו רשימה להוסיף את $itemsText?", options, " לרשימת ")
        }
        val list = PlannerSearch.findList(ctx.lists, name)
        if (list == null) {
            val newName = PlannerSearch.listKey(name)
            return CommandOutcome.Confirm(
                PlannedAction.AddListItems(null, newName, p.items),
                "אין עדיין רשימה בשם \"$newName\". אצור אותה ואוסיף:\n" + p.items.joinToString("\n") { "• $it" },
            )
        }
        val open = ctx.items.filter { it.listId == list.id && !it.done }.map { PlannerSearch.normalize(it.text) }.toSet()
        val (already, fresh) = p.items.partition { PlannerSearch.normalize(it) in open }
        if (fresh.isEmpty()) return CommandOutcome.Answer("כבר ברשימת ${list.name}: ${already.joinToString(", ")}.")
        val note = if (already.isNotEmpty()) "\n(כבר ברשימה: ${already.joinToString(", ")})" else ""
        return CommandOutcome.Confirm(
            PlannedAction.AddListItems(list.id, list.name, fresh),
            "להוסיף לרשימת ${list.name}:\n" + fresh.joinToString("\n") { "• $it" } + note,
        )
    }

    // ---- Expenses (read only) ----

    /** Adds to "ממתין לתשובה", to check again in 3 days at 09:00 (editable in the list). */
    private fun resolveWaiting(p: ParsedCommand.Waiting, now: LocalDateTime): CommandOutcome {
        if (p.who.isBlank() && p.what.isBlank()) {
            return CommandOutcome.Clarify("ממי או למה אתה מחכה? למשל: \"לתשובה מדני על ההצעה\"", emptyList(), " ")
        }
        val checkAt = now.toLocalDate().plusDays(3).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val item = com.expensetracker.app.planner.waiting.WaitingItem(who = p.who, what = p.what.ifBlank { "תשובה" }, checkAt = checkAt)
        val summary = "להוסיף ל\"ממתין לתשובה\":\n" +
            (if (p.who.isNotBlank()) "• ממי: ${p.who}\n" else "") +
            "• מה: ${item.what}\n" +
            "• לבדוק שוב: ${PlannerFormat.due(checkAt, now.atZone(zone).toInstant().toEpochMilli(), zone)}"
        return CommandOutcome.Confirm(PlannedAction.AddWaiting(item), summary)
    }

    private fun resolveExpense(text: String, p: ParsedCommand.ExpenseQuestion, ctx: CommandContext, today: LocalDate): CommandOutcome {
        val period = p.period ?: return CommandOutcome.Clarify(
            "על איזו תקופה?",
            listOf(ExpensePeriod.THIS_WEEK, ExpensePeriod.THIS_MONTH, ExpensePeriod.THIS_YEAR).map {
                ClarifyOption(it.label, "$text ${it.label}")
            },
            " ",
        )
        return CommandOutcome.Answer(ExpenseQuestions.answer(ctx.expenses, period, p.category, today))
    }

    // ---- Task questions (read only) ----

    fun taskAnswer(scope: TaskScope, ctx: CommandContext, today: LocalDate): String {
        val open = ctx.tasks.filter { !it.done }.sortedWith(PlannerSearch.taskOrder)
        fun dayOf(t: TaskItem) = t.dueAt?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        val (selected, title, empty) = when (scope) {
            TaskScope.TODAY -> Triple(open.filter { PlannerSearch.isDueBy(it, today, zone) }, "להיום", "אין לך משימות פתוחות להיום.")
            TaskScope.TOMORROW -> Triple(open.filter { dayOf(it) == today.plusDays(1) }, "למחר", "אין לך משימות למחר.")
            TaskScope.OVERDUE -> Triple(open.filter { ReminderRules.isOverdue(it, ctx.now) }, "באיחור", "אין משימות באיחור.")
            TaskScope.OPEN -> Triple(open, "פתוחות", "אין לך משימות פתוחות.")
        }
        if (selected.isEmpty()) return empty
        val count = if (selected.size == 1) "משימה אחת" else "${selected.size} משימות"
        val header = when (scope) {
            TaskScope.OPEN -> "יש לך $count פתוחות:"
            TaskScope.OVERDUE -> "יש לך $count באיחור:"
            else -> "$title יש לך $count:"
        }
        val shown = selected.take(MAX_LINES)
        val more = if (selected.size > MAX_LINES) "\nועוד ${selected.size - MAX_LINES}." else ""
        return header + "\n" + shown.joinToString("\n") { taskLine(it, ctx.now) } + more
    }

    private fun taskLine(task: TaskItem, now: Long): String {
        val due = task.dueAt?.let { PlannerFormat.due(it, now, zone) }
        val late = if (ReminderRules.isOverdue(task, now)) " (באיחור)" else ""
        return "• " + task.title + (due?.let { " – $it" } ?: "") + late
    }

    // ---- Anything else: calendar questions, or help ----

    private fun fallback(text: String, ctx: CommandContext, today: LocalDate): CommandOutcome {
        val question = QuestionParser.parse(text, today)
        val normalized = QuestionParser.normalize(text)
        val looksLikeQuestion = text.contains('?') ||
            listOf("מה", "מתי", "איפה", "האם", "יש", "עם מי", "איזה", "אילו").any { normalized.startsWith("$it ") || normalized == it }
        if (question == Question.Help || (question is Question.Search && !looksLikeQuestion)) {
            return CommandOutcome.NotUnderstood(HELP)
        }
        val tasksPart = when (question) {
            Question.Today -> TaskScope.TODAY
            Question.Tomorrow -> TaskScope.TOMORROW
            else -> null
        }?.let { scope ->
            val open = ctx.tasks.any { !it.done }
            if (!open) null else taskAnswer(scope, ctx, today).takeIf { !it.startsWith("אין") }
        }
        val calendar = ctx.calendar
        val calendarPart = if (calendar != null) {
            AssistantAgent(zone).answer(text, calendar.events, Instant.ofEpochMilli(ctx.now), calendar.window).text
        } else {
            "היומן לא מחובר, ולכן אין לי אירועים לענות עליהם. אפשר לחבר יומן בהגדרות העוזר (⚙)."
        }
        return CommandOutcome.Answer(listOfNotNull(calendarPart, tasksPart).joinToString("\n\n"))
    }

    companion object {
        private const val MAX_LINES = 10
        /** A new meeting lasts an hour; the end can be changed in the editor. */
        const val MEETING_MINUTES = 60

        const val HELP = "לא הבנתי את הבקשה. אפשר לכתוב, למשל:\n" +
            "• תזכיר לי מחר ב-9 בבוקר לשלוח חשבונית\n" +
            "• הוסף חלב לרשימת הקניות\n" +
            "• כמה הוצאתי השבוע על אוכל?\n" +
            "• מה פתוח לי היום?\n" +
            "• מה יש לי היום ביומן?"
    }
}

package com.expensetracker.app.planner

import com.expensetracker.app.bridge.SpendingRecord
import com.expensetracker.app.planner.command.CommandAgent
import com.expensetracker.app.planner.command.CommandContext
import com.expensetracker.app.planner.command.CommandOutcome
import com.expensetracker.app.planner.command.CommandParser
import com.expensetracker.app.planner.command.PlannedAction
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class CommandAgentTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    // Thursday, 10 December 2026, 10:00.
    private val now = at("2026-12-10T10:00")
    private val lists = listOf(PersonalList(1, "קניות"), PersonalList(2, "סידורים"))
    private val agent = CommandAgent(zone)

    private fun handle(text: String, ctx: CommandContext = CommandContext(now = now, lists = lists)) = agent.handle(text, ctx)

    private fun confirmedTask(text: String): TaskItem {
        val outcome = handle(text)
        assertTrue("expected a task to confirm for \"$text\", got $outcome", outcome is CommandOutcome.Confirm)
        return ((outcome as CommandOutcome.Confirm).action as PlannedAction.AddTask).task
    }

    @Test
    fun ambiguousHourAsksMorningOrEvening() {
        val outcome = handle("תזכיר לי מחר בתשע לשלוח חשבונית")
        assertTrue(outcome is CommandOutcome.Clarify)
        val clarify = outcome as CommandOutcome.Clarify
        assertEquals(listOf("בבוקר (09:00)", "בערב (21:00)"), clarify.options.map { it.label })

        // Choosing "בבוקר" completes the same command.
        val task = confirmedTask(clarify.options.first().followUp)
        assertEquals("לשלוח חשבונית", task.title)
        assertEquals(at("2026-12-11T09:00"), task.dueAt)
    }

    @Test
    fun clearTimesNeedNoQuestion() {
        assertEquals(at("2026-12-11T21:30"), confirmedTask("תזכיר לי מחר ב-21:30 להתקשר לאמא").dueAt)
        assertEquals(at("2026-12-11T09:00"), confirmedTask("תזכיר לי מחר בתשע בבוקר לשלוח חשבונית").dueAt)
        assertEquals(at("2026-12-10T19:30"), confirmedTask("תזכיר לי בשבע וחצי בערב לקנות מתנה").dueAt)
        assertEquals(at("2026-12-10T10:30"), confirmedTask("תזכיר לי בעוד חצי שעה להוציא כביסה").dueAt)
        assertEquals(at("2026-12-24T08:00"), confirmedTask("תזכיר לי ב-24/12 ב-08:00 לחדש דרכון").dueAt)
    }

    @Test
    fun weekdayAndRepeat() {
        val sunday = confirmedTask("תזכיר לי ביום ראשון בשעה 16:00 לאסוף את הילדים")
        assertEquals(at("2026-12-13T16:00"), sunday.dueAt)

        val daily = confirmedTask("תזכיר לי כל בוקר בשמונה לקחת ויטמין")
        assertEquals(Repeat.DAILY, daily.repeat)
        assertEquals(at("2026-12-11T08:00"), daily.dueAt) // 08:00 today already passed
        assertEquals("לקחת ויטמין", daily.title)
    }

    @Test
    fun importantWordSetsPriority() {
        val task = confirmedTask("תזכיר לי מחר ב-10:00 דחוף לשלם ארנונה")
        assertEquals(Priority.HIGH, task.priority)
        assertEquals("לשלם ארנונה", task.title)
    }

    @Test
    fun missingTimeAsks() {
        val noWhen = handle("תזכיר לי לשלוח חשבונית") as CommandOutcome.Clarify
        assertEquals("מתי להזכיר לך?", noWhen.question)

        val noHour = handle("תזכיר לי מחר לשלוח חשבונית") as CommandOutcome.Clarify
        assertTrue(noHour.question.startsWith("באיזו שעה"))
        assertEquals(at("2026-12-11T12:00"), confirmedTask(noHour.options.first { it.label == "12:00" }.followUp).dueAt)

        val noTitle = handle("תזכיר לי מחר ב-09:00") as CommandOutcome.Clarify
        assertEquals("על מה להזכיר לך?", noTitle.question)
    }

    @Test
    fun taskWithoutDateNeedsNoTime() {
        val task = confirmedTask("הוסף משימה לתקן את המדף")
        assertEquals("לתקן את המדף", task.title)
        assertNull(task.dueAt)
    }

    @Test
    fun pastTimeTodayMovesToTomorrowAndSaysSo() {
        val outcome = handle("תזכיר לי ב-08:00 לשתות מים") as CommandOutcome.Confirm
        assertEquals(at("2026-12-11T08:00"), (outcome.action as PlannedAction.AddTask).task.dueAt)
        assertTrue(outcome.summary.contains("כבר עברה"))
    }

    @Test
    fun addToExistingList() {
        val outcome = handle("הוסף חלב לרשימת הקניות") as CommandOutcome.Confirm
        assertEquals(PlannedAction.AddListItems(1, "קניות", listOf("חלב")), outcome.action)

        val several = handle("הוסף לרשימת קניות חלב, לחם וביצים") as CommandOutcome.Confirm
        assertEquals(listOf("חלב", "לחם", "ביצים"), (several.action as PlannedAction.AddListItems).items)
    }

    @Test
    fun unknownListIsCreatedOnlyAfterApproval() {
        val outcome = handle("הוסף מברג לרשימת כלים") as CommandOutcome.Confirm
        assertEquals(PlannedAction.AddListItems(null, "כלים", listOf("מברג")), outcome.action)
        assertTrue(outcome.summary.contains("אצור"))
    }

    @Test
    fun noListNamedAsksWhichList() {
        val outcome = handle("הוסף חלב") as CommandOutcome.Clarify
        assertEquals(listOf("קניות", "סידורים"), outcome.options.map { it.label })
        // A typed answer is appended to the original command.
        val answered = handle("הוסף חלב" + outcome.freeTextPrefix + "סידורים") as CommandOutcome.Confirm
        assertEquals(2L, (answered.action as PlannedAction.AddListItems).listId)
    }

    @Test
    fun itemAlreadyOnTheListIsNotAddedTwice() {
        val ctx = CommandContext(now = now, lists = lists, items = listOf(ListItem(10, 1, "חלב")))
        val outcome = handle("הוסף חלב לרשימת הקניות", ctx)
        assertTrue(outcome is CommandOutcome.Answer)
    }

    @Test
    fun expenseQuestionIsAnsweredFromLocalExpenses() {
        val expenses = listOf(
            SpendingRecord(1, 4500, "אוכל", "סופר", "2026-12-07"),
            SpendingRecord(2, 3000, "אוכל", "פיצה", "2026-12-09"),
            SpendingRecord(3, 9900, "דלק", "תחנה", "2026-12-08"),
            SpendingRecord(4, 1200, "אוכל", "קפה", "2026-12-05"), // previous week (Saturday)
        )
        val outcome = handle("כמה הוצאתי השבוע על אוכל?", CommandContext(now = now, expenses = expenses))
        assertTrue(outcome is CommandOutcome.Answer)
        val text = (outcome as CommandOutcome.Answer).text
        assertTrue(text, text.contains("75.00 ש״ח"))
        assertTrue(text, text.contains("ב-2 הוצאות"))
    }

    @Test
    fun expenseQuestionWithoutPeriodAsks() {
        val outcome = handle("כמה הוצאתי על דלק?") as CommandOutcome.Clarify
        assertEquals(listOf("השבוע", "החודש", "השנה"), outcome.options.map { it.label })
    }

    @Test
    fun taskQuestionListsTodaysOpenTasks() {
        val tasks = listOf(
            TaskItem(1, "לשלוח חשבונית", dueAt = at("2026-12-10T09:00")),
            TaskItem(2, "לקנות מתנה", dueAt = at("2026-12-10T18:00")),
            TaskItem(3, "בשבוע הבא", dueAt = at("2026-12-15T18:00")),
            TaskItem(4, "כבר בוצע", dueAt = at("2026-12-10T08:00"), done = true),
        )
        val text = (handle("מה פתוח לי היום?", CommandContext(now = now, tasks = tasks)) as CommandOutcome.Answer).text
        assertTrue(text, text.startsWith("להיום יש לך 2 משימות:"))
        assertTrue(text, text.contains("לשלוח חשבונית") && text.contains("(באיחור)"))
        assertTrue(!text.contains("כבר בוצע"))
    }

    @Test
    fun calendarQuestionWithoutCalendarSaysSo() {
        val text = (handle("מה יש לי היום?") as CommandOutcome.Answer).text
        assertTrue(text, text.contains("היומן לא מחובר"))
    }

    @Test
    fun gibberishGetsHelpInsteadOfAGuess() {
        assertTrue(handle("בננה כחולה") is CommandOutcome.NotUnderstood)
    }

    @Test
    fun splitItems() {
        assertEquals(listOf("חלב", "לחם"), CommandParser.splitItems("חלב ולחם"))
        assertEquals(listOf("שמן זית ולחם"), CommandParser.splitItems("שמן זית ולחם"))
        assertEquals(listOf("חלב", "שמן זית", "לחם"), CommandParser.splitItems("חלב, שמן זית ולחם"))
    }

    @Test
    fun suggestionChipsAreAllUnderstood() {
        // Every chip shown under the command field leads to an answer, a confirmation or a question back.
        listOf(
            "מה המשימות שלי היום?", "מתי הפגישה הבאה?", "תזכיר לי מחר להתקשר", "הוסף חלב לרשימה",
            "מה יש לי היום?", "תזכיר לי מחר בתשע לשלוח חשבונית", "הוסף חלב לרשימת הקניות",
            "כמה הוצאתי השבוע על אוכל?", "איך אני עומד בתקציב?",
        ).forEach { text ->
            val outcome = handle(text)
            assertTrue("$text -> $outcome", outcome !is CommandOutcome.NotUnderstood)
        }
    }

    @Test
    fun relativeTimeAcceptsSpokenNumberWords() {
        // Speech recognition writes numbers as words.
        assertEquals(at("2026-12-10T10:02"), confirmedTask("תזכיר לי בעוד שתי דקות לבדוק צלצול").dueAt)
        assertEquals(at("2026-12-10T10:05"), confirmedTask("תזכיר לי בעוד חמש דקות לבדוק").dueAt)
        assertEquals(at("2026-12-10T10:15"), confirmedTask("תזכיר לי בעוד חמש עשרה דקות לבדוק").dueAt)
        assertEquals(at("2026-12-10T10:25"), confirmedTask("תזכיר לי בעוד עשרים וחמש דקות לבדוק").dueAt)
        assertEquals(at("2026-12-10T13:00"), confirmedTask("תזכיר לי בעוד שלוש שעות להתקשר").dueAt)
        assertEquals(at("2026-12-10T10:02"), confirmedTask("תזכיר לי בעוד 2 דקות לבדוק צלצול").dueAt)
    }
}

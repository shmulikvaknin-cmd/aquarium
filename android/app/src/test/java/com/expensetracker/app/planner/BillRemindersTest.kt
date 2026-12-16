package com.expensetracker.app.planner

import com.expensetracker.app.bridge.FinanceSnapshot
import com.expensetracker.app.planner.command.CommandAgent
import com.expensetracker.app.planner.command.CommandContext
import com.expensetracker.app.planner.command.CommandOutcome
import com.expensetracker.app.planner.command.CommandParser
import com.expensetracker.app.planner.command.ParsedCommand
import com.expensetracker.app.planner.logic.BillReminders
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class BillRemindersTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private val now = LocalDateTime.of(2026, 12, 10, 10, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun billsAreTasksInTheBillsCategory() {
        val tasks = listOf(
            TaskItem(1, "חשמל", dueAt = 20, category = "חשבונות", repeat = Repeat.MONTHLY),
            TaskItem(2, "ארנונה", dueAt = 10, category = "חשבונות", repeat = Repeat.MONTHLY),
            TaskItem(3, "לקנות חלב", dueAt = 5),
        )
        assertEquals(listOf(2L, 1L), BillReminders.of(tasks).map { it.id })
    }

    @Test
    fun budgetQuestionIsAnsweredByTheExpenseTracker() {
        assertEquals(ParsedCommand.BudgetQuestion, CommandParser.parse("מה מצב התקציב?", LocalDate.of(2026, 12, 10)))
        var asked: YearMonth? = null
        val outcome = CommandAgent(zone).handle(
            "מה מצב התקציב?",
            CommandContext(now = now, budgetAnswer = { month -> asked = month; "יש חריגה מהתקציב החודש." }),
        )
        assertEquals("יש חריגה מהתקציב החודש.", (outcome as CommandOutcome.Answer).text)
        assertEquals(YearMonth.of(2026, 12), asked)
    }

    @Test
    fun budgetQuestionWithoutTheExpenseTrackerSaysSo() {
        val outcome = CommandAgent(zone).handle("מה מצב התקציב?", CommandContext(now = now))
        assertEquals(FinanceSnapshot.NO_BUDGET_DATA, (outcome as CommandOutcome.Answer).text)
    }
}

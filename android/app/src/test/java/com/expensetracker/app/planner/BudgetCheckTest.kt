package com.expensetracker.app.planner

import com.expensetracker.app.data.Expense
import com.expensetracker.app.finance.Budget
import com.expensetracker.app.finance.BudgetCheck
import com.expensetracker.app.finance.BudgetLevel
import com.expensetracker.app.planner.command.CommandAgent
import com.expensetracker.app.planner.command.CommandContext
import com.expensetracker.app.planner.command.CommandOutcome
import com.expensetracker.app.planner.command.CommandParser
import com.expensetracker.app.planner.command.ParsedCommand
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class BudgetCheckTest {

    private val month = YearMonth.of(2026, 12)
    private val expenses = listOf(
        Expense(1, 90_000, "אוכל", "סופר", "2026-12-02"),
        Expense(2, 30_000, "אוכל", "מסעדה", "2026-12-05"),
        Expense(3, 25_000, "דלק", "תחנה", "2026-12-06"),
        // Last month: not counted.
        Expense(4, 500_000, "אוכל", "סופר", "2026-11-28"),
    )

    @Test
    fun linesCompareThisMonthOnly() {
        val lines = BudgetCheck.lines(
            listOf(Budget(Budget.TOTAL, 200_000), Budget("אוכל", 100_000), Budget("דלק", 30_000)), expenses, month,
        )
        assertEquals(listOf("", "אוכל", "דלק"), lines.map { it.category })
        assertEquals(listOf(145_000L, 120_000L, 25_000L), lines.map { it.spentAgorot })
        assertEquals(listOf(BudgetLevel.OK, BudgetLevel.OVER, BudgetLevel.NEAR), lines.map { it.level })
        assertEquals(listOf("אוכל", "דלק"), BudgetCheck.alerts(lines).map { it.category })
        assertEquals("אוכל: חריגה של 200.00 ש״ח (הוצאת 1,200.00 ש״ח מתוך 1,000.00 ש״ח)", BudgetCheck.lineText(lines[1]))
    }

    @Test
    fun categoryMatchIgnoresCaseAndSpaces() {
        val lines = BudgetCheck.lines(listOf(Budget(" אוכל ", 200_000)), expenses, month)
        assertEquals(120_000L, lines.single().spentAgorot)
    }

    @Test
    fun answerWithoutBudgetsExplainsWhereToSetOne() {
        assertTrue(BudgetCheck.answer(emptyList()).startsWith("עוד לא הגדרת תקציב"))
    }

    @Test
    fun billsAreTasksInTheBillsCategory() {
        val tasks = listOf(
            TaskItem(1, "חשמל", dueAt = 20, category = "חשבונות", repeat = Repeat.MONTHLY),
            TaskItem(2, "ארנונה", dueAt = 10, category = "חשבונות", repeat = Repeat.MONTHLY),
            TaskItem(3, "לקנות חלב", dueAt = 5),
        )
        assertEquals(listOf(2L, 1L), BudgetCheck.bills(tasks).map { it.id })
    }

    @Test
    fun budgetQuestionIsAnsweredLocally() {
        val today = LocalDate.of(2026, 12, 10)
        assertEquals(ParsedCommand.BudgetQuestion, CommandParser.parse("מה מצב התקציב?", today))
        val zone = ZoneId.of("Asia/Jerusalem")
        val now = LocalDateTime.of(2026, 12, 10, 10, 0).atZone(zone).toInstant().toEpochMilli()
        val outcome = CommandAgent(zone).handle(
            "מה מצב התקציב?",
            CommandContext(now = now, expenses = expenses, budgets = listOf(Budget("אוכל", 100_000))),
        )
        assertEquals("יש חריגה מהתקציב החודש.", (outcome as CommandOutcome.Answer).text.lineSequence().first())
    }
}

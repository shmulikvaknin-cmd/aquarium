package com.expensetracker.app.finance

import com.expensetracker.app.data.Expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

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
    fun exportGivesTheAssistantPlainRecordsAndTheBudgetAnswer() {
        val snapshot = FinanceExport.snapshot(expenses, listOf(Budget("אוכל", 100_000)))
        assertEquals(expenses.map { it.id }, snapshot.records.map { it.id })
        assertEquals(expenses.map { it.amountAgorot }, snapshot.records.map { it.amountAgorot })
        assertEquals("2026-12-02", snapshot.records.first().date)
        assertEquals("יש חריגה מהתקציב החודש.", snapshot.budgetAnswer!!(month).lineSequence().first())
    }
}

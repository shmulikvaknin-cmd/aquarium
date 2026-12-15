package com.expensetracker.app.planner

import com.expensetracker.app.bridge.SpendingRecord
import com.expensetracker.app.planner.logic.ExpensePeriod
import com.expensetracker.app.planner.logic.ExpenseQuestions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ExpenseQuestionsTest {

    // Thursday.
    private val today = LocalDate.of(2026, 12, 10)

    private val expenses = listOf(
        SpendingRecord(1, 10000, "אוכל", "סופר", "2026-12-06"), // Sunday: first day of this week
        SpendingRecord(2, 2550, "אוכל בחוץ", "פיצה", "2026-12-10"),
        SpendingRecord(3, 20000, "דלק", "", "2026-12-08"),
        SpendingRecord(4, 5000, "אוכל", "", "2026-12-05"), // Saturday: last week
        SpendingRecord(5, 7000, "חשבונות", "חשמל", "2026-11-20"),
    )

    @Test
    fun weekStartsOnSunday() {
        assertEquals(LocalDate.of(2026, 12, 6) to today, ExpenseQuestions.range(ExpensePeriod.THIS_WEEK, today))
        assertEquals(LocalDate.of(2026, 11, 29) to LocalDate.of(2026, 12, 5), ExpenseQuestions.range(ExpensePeriod.LAST_WEEK, today))
        assertEquals(LocalDate.of(2026, 11, 1) to LocalDate.of(2026, 11, 30), ExpenseQuestions.range(ExpensePeriod.LAST_MONTH, today))
    }

    @Test
    fun categoryTotalsForThePeriod() {
        val food = ExpenseQuestions.summarize(expenses, ExpensePeriod.THIS_WEEK, "אוכל", today)
        assertEquals(12550, food.totalAgorot)
        assertEquals(2, food.count)
        assertEquals(listOf("אוכל", "אוכל בחוץ"), food.matchedCategories)

        val all = ExpenseQuestions.summarize(expenses, ExpensePeriod.THIS_MONTH, null, today)
        assertEquals(37550, all.totalAgorot)
        assertEquals(5000, ExpenseQuestions.summarize(expenses, ExpensePeriod.LAST_WEEK, null, today).totalAgorot)
    }

    @Test
    fun answerTextAndUnknownCategory() {
        val text = ExpenseQuestions.answer(expenses, ExpensePeriod.THIS_WEEK, "דלק", today)
        assertEquals("השבוע (6.12–10.12) הוצאת 200.00 ש״ח על דלק, בהוצאה אחת.", text)

        val unknown = ExpenseQuestions.answer(expenses, ExpensePeriod.THIS_WEEK, "בגדים", today)
        assertTrue(unknown, unknown.contains("לא מצאתי קטגוריה בשם \"בגדים\""))
        assertTrue(unknown, unknown.contains("אוכל, אוכל בחוץ, דלק, חשבונות"))
    }
}

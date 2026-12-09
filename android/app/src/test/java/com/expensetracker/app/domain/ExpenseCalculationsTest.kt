package com.expensetracker.app.domain

import com.expensetracker.app.data.Expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class ExpenseCalculationsTest {

    private val coffee = Expense(id = 1, amountAgorot = 1200, category = "אוכל", description = "קפה", date = "2026-12-01")
    private val coat = Expense(id = 2, amountAgorot = 15000, category = "ביגוד", description = "מעיל", date = "2026-12-02")
    private val pizza = Expense(id = 3, amountAgorot = 3050, category = "אוכל", description = "Pizza Margherita", date = "2026-12-02")
    private val train = Expense(id = 4, amountAgorot = 999, category = "תחבורה", description = "רכבת", date = "2026-11-10")
    private val all = listOf(coffee, coat, pizza, train)

    @Test
    fun totalAddsAgorotExactly() {
        assertEquals(1200L + 15000 + 3050 + 999, ExpenseCalculations.total(all))
        assertEquals(0L, ExpenseCalculations.total(emptyList()))
        // 0.10 + 0.20 must be exactly 0.30, unlike with floating point.
        val small = listOf(coffee.copy(amountAgorot = 10), coffee.copy(amountAgorot = 20))
        assertEquals(30L, ExpenseCalculations.total(small))
    }

    @Test
    fun newestFirstSortsByDateThenByLatestAdded() {
        val sorted = ExpenseCalculations.newestFirst(listOf(train, coffee, coat, pizza))
        assertEquals(listOf(3L, 2L, 1L, 4L), sorted.map { it.id })
    }

    @Test
    fun searchMatchesDescriptionOrCategoryIgnoringCase() {
        assertEquals(listOf(coffee, pizza), ExpenseCalculations.search(all, "אוכל"))
        assertEquals(listOf(coat), ExpenseCalculations.search(all, "מעיל"))
        assertEquals(listOf(pizza), ExpenseCalculations.search(all, "pizza"))
        assertEquals(listOf(pizza), ExpenseCalculations.search(all, "  MARGH "))
        assertTrue(ExpenseCalculations.search(all, "לא קיים").isEmpty())
    }

    @Test
    fun blankSearchReturnsEverything() {
        assertEquals(all, ExpenseCalculations.search(all, ""))
        assertEquals(all, ExpenseCalculations.search(all, "   "))
    }

    @Test
    fun inMonthKeepsOnlyThatMonth() {
        assertEquals(listOf(coffee, coat, pizza), ExpenseCalculations.inMonth(all, YearMonth.of(2026, 12)))
        assertEquals(listOf(train), ExpenseCalculations.inMonth(all, YearMonth.of(2026, 11)))
        assertTrue(ExpenseCalculations.inMonth(all, YearMonth.of(2025, 12)).isEmpty())
    }

    @Test
    fun totalsByCategoryAreSummedAndSortedHighestFirst() {
        val totals = ExpenseCalculations.totalsByCategory(all)
        assertEquals(
            listOf(
                CategoryTotal("ביגוד", 15000, 1),
                CategoryTotal("אוכל", 4250, 2),
                CategoryTotal("תחבורה", 999, 1),
            ),
            totals,
        )
        assertEquals(ExpenseCalculations.total(all), totals.sumOf { it.totalAgorot })
    }

    @Test
    fun totalsByMonthAreSummedAndSortedNewestFirst() {
        val totals = ExpenseCalculations.totalsByMonth(all)
        assertEquals(
            listOf(
                MonthTotal(YearMonth.of(2026, 12), 19250, 3),
                MonthTotal(YearMonth.of(2026, 11), 999, 1),
            ),
            totals,
        )
    }

    @Test
    fun knownCategoriesAreOrderedByUse() {
        assertEquals(listOf("אוכל", "ביגוד", "תחבורה"), ExpenseCalculations.knownCategories(all))
    }
}

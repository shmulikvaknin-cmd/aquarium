package com.expensetracker.app.domain

import com.expensetracker.app.data.Expense
import java.time.YearMonth

data class CategoryTotal(val category: String, val totalAgorot: Long, val count: Int)

data class MonthTotal(val month: YearMonth, val totalAgorot: Long, val count: Int)

/** Pure functions over a list of expenses. No Android code, so they are easy to test. */
object ExpenseCalculations {

    fun total(expenses: List<Expense>): Long = expenses.sumOf { it.amountAgorot }

    /** Newest first; for the same date, the one added last comes first. */
    fun newestFirst(expenses: List<Expense>): List<Expense> =
        expenses.sortedWith(compareByDescending<Expense> { it.date }.thenByDescending { it.id })

    /** Case-insensitive match on description or category. A blank query returns everything. */
    fun search(expenses: List<Expense>, query: String): List<Expense> {
        val needle = query.trim()
        if (needle.isEmpty()) return expenses
        return expenses.filter {
            it.description.contains(needle, ignoreCase = true) ||
                it.category.contains(needle, ignoreCase = true)
        }
    }

    fun inMonth(expenses: List<Expense>, month: YearMonth): List<Expense> {
        val prefix = month.toString() // "2026-12"
        return expenses.filter { it.date.startsWith(prefix) }
    }

    /** Totals per category, highest first; ties ordered by name. */
    fun totalsByCategory(expenses: List<Expense>): List<CategoryTotal> =
        expenses.groupBy { it.category }
            .map { (category, items) -> CategoryTotal(category, total(items), items.size) }
            .sortedWith(compareByDescending<CategoryTotal> { it.totalAgorot }.thenBy { it.category })

    /** Totals per month, newest month first. Expenses with an unreadable date are skipped. */
    fun totalsByMonth(expenses: List<Expense>): List<MonthTotal> =
        expenses.mapNotNull { expense -> monthOf(expense)?.let { it to expense } }
            .groupBy({ it.first }, { it.second })
            .map { (month, items) -> MonthTotal(month, total(items), items.size) }
            .sortedByDescending { it.month }

    fun monthOf(expense: Expense): YearMonth? =
        runCatching { YearMonth.parse(expense.date.take(7)) }.getOrNull()

    /** Existing category names, for suggestions in the form. Most used first. */
    fun knownCategories(expenses: List<Expense>): List<String> =
        expenses.groupingBy { it.category }.eachCount()
            .entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
}

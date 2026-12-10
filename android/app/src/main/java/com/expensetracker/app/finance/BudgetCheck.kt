package com.expensetracker.app.finance

import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.Money
import com.expensetracker.app.planner.model.TaskItem
import java.time.YearMonth

enum class BudgetLevel { OK, NEAR, OVER }

/** How one budget stands this month. */
data class BudgetLine(val category: String, val limitAgorot: Long, val spentAgorot: Long) {
    val isTotal get() = category == Budget.TOTAL
    val label get() = if (isTotal) "כל ההוצאות" else category
    val ratio: Float get() = if (limitAgorot <= 0) 0f else spentAgorot.toFloat() / limitAgorot
    val level: BudgetLevel get() = when {
        spentAgorot > limitAgorot -> BudgetLevel.OVER
        ratio >= NEAR_RATIO -> BudgetLevel.NEAR
        else -> BudgetLevel.OK
    }
    val leftAgorot get() = limitAgorot - spentAgorot

    companion object {
        const val NEAR_RATIO = 0.8f
    }
}

/** Compares this month's expenses with the budgets, on the phone. Read-only: nothing is paid or changed. */
object BudgetCheck {

    /** The category reminders of recurring bills are saved under. */
    const val BILLS_CATEGORY = "חשבונות"

    private fun key(category: String) = category.trim().lowercase()

    /** The total budget first, then categories, most used first. */
    fun lines(budgets: List<Budget>, expenses: List<Expense>, month: YearMonth): List<BudgetLine> {
        val inMonth = ExpenseCalculations.inMonth(expenses, month)
        return budgets.filter { it.monthlyAgorot > 0 }.map { budget ->
            val spent = if (budget.category == Budget.TOTAL) ExpenseCalculations.total(inMonth)
            else inMonth.filter { key(it.category) == key(budget.category) }.sumOf { it.amountAgorot }
            BudgetLine(budget.category, budget.monthlyAgorot, spent)
        }.sortedWith(compareBy<BudgetLine> { !it.isTotal }.thenByDescending { it.ratio })
    }

    /** Budgets at 80% or more, worst first. */
    fun alerts(lines: List<BudgetLine>): List<BudgetLine> =
        lines.filter { it.level != BudgetLevel.OK }.sortedByDescending { it.ratio }

    fun lineText(line: BudgetLine): String = when (line.level) {
        BudgetLevel.OVER -> "${line.label}: חריגה של ${Money.format(-line.leftAgorot)} (הוצאת ${Money.format(line.spentAgorot)} מתוך ${Money.format(line.limitAgorot)})"
        BudgetLevel.NEAR -> "${line.label}: ${(line.ratio * 100).toInt()}% מהתקציב (נשארו ${Money.format(line.leftAgorot)})"
        BudgetLevel.OK -> "${line.label}: הוצאת ${Money.format(line.spentAgorot)} מתוך ${Money.format(line.limitAgorot)}"
    }

    /** The answer to "מה מצב התקציב?". */
    fun answer(lines: List<BudgetLine>): String {
        if (lines.isEmpty()) return "עוד לא הגדרת תקציב. אפשר להגדיר תקציב חודשי במסך \"תקציב וחשבונות\" (בלשונית סיכומים)."
        val head = when {
            lines.any { it.level == BudgetLevel.OVER } -> "יש חריגה מהתקציב החודש."
            lines.any { it.level == BudgetLevel.NEAR } -> "מתקרבים לגבול התקציב."
            else -> "החודש אתה בתוך התקציב."
        }
        return head + "\n" + lines.joinToString("\n") { "• " + lineText(it) }
    }

    /** Reminders of recurring bills: tasks in the [BILLS_CATEGORY] category, soonest first. */
    fun bills(tasks: List<TaskItem>): List<TaskItem> =
        tasks.filter { key(it.category) == key(BILLS_CATEGORY) }.sortedWith(compareBy({ it.done }, { it.dueAt ?: Long.MAX_VALUE }))
}

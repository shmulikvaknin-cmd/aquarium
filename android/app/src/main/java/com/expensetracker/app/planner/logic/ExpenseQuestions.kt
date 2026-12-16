package com.expensetracker.app.planner.logic

import com.expensetracker.app.bridge.SpendingRecord
import com.expensetracker.app.bridge.Shekels
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class ExpensePeriod(val label: String) {
    TODAY("היום"),
    YESTERDAY("אתמול"),
    THIS_WEEK("השבוע"),
    LAST_WEEK("בשבוע שעבר"),
    THIS_MONTH("החודש"),
    LAST_MONTH("בחודש שעבר"),
    THIS_YEAR("השנה"),
}

data class ExpenseSummary(
    val period: ExpensePeriod,
    val from: LocalDate,
    val to: LocalDate,
    val category: String?,
    val totalAgorot: Long,
    val count: Int,
    /** Category names that matched, as the user wrote them in the expenses. */
    val matchedCategories: List<String>,
)

/** Read-only answers from the expenses already stored on the phone. Nothing is changed and nothing is sent. */
object ExpenseQuestions {

    /** The days a period covers. Weeks start on Sunday, as in Israel. */
    fun range(period: ExpensePeriod, today: LocalDate): Pair<LocalDate, LocalDate> = when (period) {
        ExpensePeriod.TODAY -> today to today
        ExpensePeriod.YESTERDAY -> today.minusDays(1) to today.minusDays(1)
        ExpensePeriod.THIS_WEEK -> today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)) to today
        ExpensePeriod.LAST_WEEK -> {
            val start = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY)).minusWeeks(1)
            start to start.plusDays(6)
        }
        ExpensePeriod.THIS_MONTH -> today.withDayOfMonth(1) to today
        ExpensePeriod.LAST_MONTH -> {
            val start = today.withDayOfMonth(1).minusMonths(1)
            start to start.with(TemporalAdjusters.lastDayOfMonth())
        }
        ExpensePeriod.THIS_YEAR -> today.withDayOfYear(1) to today
    }

    /** Whether an expense belongs to [category] ("אוכל" matches "אוכל", "האוכל" or "אוכל בחוץ"). */
    fun matchesCategory(expense: SpendingRecord, category: String): Boolean {
        val key = PlannerSearch.listKey(category)
        if (key.isEmpty()) return true
        val name = PlannerSearch.normalize(expense.category)
        return name == key || name.contains(key) || PlannerSearch.listKey(name) == key
    }

    fun summarize(expenses: List<SpendingRecord>, period: ExpensePeriod, category: String?, today: LocalDate): ExpenseSummary {
        val (from, to) = range(period, today)
        val fromText = from.toString()
        val toText = to.toString()
        val inRange = expenses.filter { it.date >= fromText && it.date <= toText }
        val matching = if (category.isNullOrBlank()) inRange else inRange.filter { matchesCategory(it, category) }
        return ExpenseSummary(
            period = period,
            from = from,
            to = to,
            category = category?.takeIf { it.isNotBlank() },
            totalAgorot = matching.sumOf { it.amountAgorot },
            count = matching.size,
            matchedCategories = matching.map { it.category }.distinct(),
        )
    }

    /** "השבוע (6.12–10.12) הוצאת 245.00 ש״ח על אוכל, ב-3 הוצאות." */
    fun answer(expenses: List<SpendingRecord>, period: ExpensePeriod, category: String?, today: LocalDate): String {
        val s = summarize(expenses, period, category, today)
        val dates = if (s.from == s.to) "${s.from.dayOfMonth}.${s.from.monthValue}" else
            "${s.from.dayOfMonth}.${s.from.monthValue}–${s.to.dayOfMonth}.${s.to.monthValue}"
        val what = s.category?.let { " על ${PlannerSearch.listKey(it)}" } ?: ""
        if (s.count == 0) {
            val known = expenses.map { it.category }.distinct().sorted()
            val categoryExists = s.category == null || expenses.any { matchesCategory(it, s.category) }
            return buildString {
                append("${s.period.label} ($dates) לא נרשמו הוצאות$what.")
                if (!categoryExists && known.isNotEmpty()) {
                    append("\nלא מצאתי קטגוריה בשם \"${PlannerSearch.listKey(s.category!!)}\". הקטגוריות שלך: ${known.joinToString(", ")}.")
                }
            }
        }
        val countText = if (s.count == 1) "בהוצאה אחת" else "ב-${s.count} הוצאות"
        val categories = if (s.category != null && s.matchedCategories.size > 1) "\n(קטגוריות: ${s.matchedCategories.joinToString(", ")})" else ""
        return "${s.period.label} ($dates) הוצאת ${Shekels.format(s.totalAgorot)}$what, $countText.$categories"
    }
}

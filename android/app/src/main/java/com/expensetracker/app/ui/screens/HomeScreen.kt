package com.expensetracker.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.Money
import com.expensetracker.app.ui.components.DateFormats
import com.expensetracker.app.ui.components.EmptyState
import com.expensetracker.app.ui.components.ExpenseRow
import java.time.YearMonth
import java.time.LocalDate
import androidx.compose.material.icons.Icons
import androidx.compose.ui.unit.sp
import com.expensetracker.app.ui.components.BarChartIcon
import com.expensetracker.app.ui.components.TrendIcon
import com.expensetracker.app.ui.components.WalletIcon
import com.expensetracker.app.ui.theme.AmountTextStyle
import com.expensetracker.app.ui.theme.GlassCard
import com.expensetracker.app.ui.theme.GradientCard
import com.expensetracker.app.ui.theme.Gradients
import com.expensetracker.app.ui.theme.KpiCard
import com.expensetracker.app.ui.theme.LinkPill

private const val RECENT_COUNT = 5

/** This month so far against the same days of last month. */
internal data class MonthComparison(val thisMonth: Long, val lastMonthSamePeriod: Long) {
    /** Percent change, or null when last month had nothing to compare with. */
    val percent: Int? get() = if (lastMonthSamePeriod <= 0) null
        else (((thisMonth - lastMonthSamePeriod) * 100.0) / lastMonthSamePeriod).let { kotlin.math.round(it).toInt() }
}

internal fun monthComparison(expenses: List<Expense>, today: LocalDate): MonthComparison {
    val month = YearMonth.from(today)
    val last = month.minusMonths(1)
    val lastEnd = last.atDay(minOf(today.dayOfMonth, last.lengthOfMonth()))
    fun dateOf(e: Expense) = runCatching { LocalDate.parse(e.date) }.getOrNull()
    val now = expenses.filter { dateOf(it)?.let { d -> YearMonth.from(d) == month && !d.isAfter(today) } == true }
    val before = expenses.filter { dateOf(it)?.let { d -> YearMonth.from(d) == last && !d.isAfter(lastEnd) } == true }
    return MonthComparison(ExpenseCalculations.total(now), ExpenseCalculations.total(before))
}

/** Average spending per day this month, up to today. */
internal fun dailyAverage(monthTotal: Long, today: LocalDate): Long = monthTotal / today.dayOfMonth.coerceAtLeast(1)

@Composable
fun HomeScreen(
    expenses: List<Expense>,
    onExpenseClick: (Expense) -> Unit,
    onShowAllClick: () -> Unit,
    budgetAlerts: List<String> = emptyList(),
    onOpenBudget: () -> Unit = {},
) {
    val today = remember { LocalDate.now() }
    val thisMonth = remember { YearMonth.now() }
    val total = remember(expenses) { ExpenseCalculations.total(expenses) }
    val monthExpenses = remember(expenses) { ExpenseCalculations.inMonth(expenses, thisMonth) }
    val monthTotal = remember(monthExpenses) { ExpenseCalculations.total(monthExpenses) }
    val comparison = remember(expenses) { monthComparison(expenses, today) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp + com.expensetracker.app.ui.theme.LocalDockInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            KpiCard(
                label = "החודש (${DateFormats.month(thisMonth)})",
                value = Money.format(monthTotal),
                detail = if (monthExpenses.size == 1) "הוצאה אחת" else "${monthExpenses.size} הוצאות",
                brush = Gradients.sapphire,
                icon = Icons.Filled.WalletIcon,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiCard(
                    label = "ממוצע ליום",
                    value = Money.format(dailyAverage(comparison.thisMonth, today)),
                    detail = "מתחילת החודש",
                    brush = Gradients.emerald,
                    icon = Icons.Filled.BarChartIcon,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenBudget,
                )
                val pct = comparison.percent
                KpiCard(
                    label = "לעומת החודש שעבר",
                    value = when {
                        pct == null -> "—"
                        pct > 0 -> "+$pct%"
                        else -> "$pct%"
                    },
                    detail = if (pct == null) "אין נתונים לחודש שעבר" else "אותם ימים: ${Money.format(comparison.lastMonthSamePeriod)}",
                    brush = Gradients.violet,
                    icon = Icons.Filled.TrendIcon,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        item {
            GlassCard(contentPadding = 14.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("סך כל ההוצאות", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Money.format(total), style = AmountTextStyle.copy(fontSize = 22.sp))
                    }
                    Text(
                        if (expenses.size == 1) "הוצאה אחת" else "${expenses.size} הוצאות",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (budgetAlerts.isNotEmpty()) {
            item { BudgetAlertCard(budgetAlerts, onOpenBudget) }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "הוצאות אחרונות",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
                if (expenses.isNotEmpty()) LinkPill("לכל ההוצאות", onShowAllClick)
            }
        }
        if (expenses.isEmpty()) {
            item { GlassCard { EmptyState("עדיין אין הוצאות.\nלחץ על + כדי להוסיף את הראשונה.") } }
        } else {
            items(expenses.take(RECENT_COUNT), key = { it.id }) { expense ->
                ExpenseRow(expense, onClick = { onExpenseClick(expense) }, onDeleteClick = null, card = true, modifier = Modifier.animateItem())
            }
        }
    }
}

/** Budgets at 80% or more this month (stage 3). Tapping opens the budget screen. */
@Composable
fun BudgetAlertCard(alerts: List<String>, onOpen: () -> Unit) {
    // Coral: the one warm colour, kept for what needs attention.
    GradientCard(Gradients.coral, onClick = onOpen, glow = androidx.compose.ui.graphics.Color(0x66F43F5E)) {
        Text("תקציב החודש", style = MaterialTheme.typography.titleMedium, color = androidx.compose.ui.graphics.Color.White)
        alerts.forEach { Text(it, style = MaterialTheme.typography.bodyMedium, color = androidx.compose.ui.graphics.Color.White) }
    }
}

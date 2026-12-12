package com.expensetracker.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.Money
import com.expensetracker.app.ui.components.DateFormats
import com.expensetracker.app.ui.components.EmptyState
import com.expensetracker.app.ui.theme.AmountTextStyle
import java.time.YearMonth

private enum class SummaryMode { ByCategory, ByMonth }

@Composable
fun SummaryScreen(expenses: List<Expense>, onOpenBudget: (() -> Unit)? = null) {
    var mode by rememberSaveable { mutableStateOf(SummaryMode.ByCategory) }
    // null = all time. Stored as text so it survives screen rotation.
    var selectedMonthText by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedMonth = selectedMonthText?.let { YearMonth.parse(it) }

    val monthTotals = remember(expenses) { ExpenseCalculations.totalsByMonth(expenses) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = mode == SummaryMode.ByCategory,
                onClick = { mode = SummaryMode.ByCategory },
                label = { Text("לפי קטגוריה") },
            )
            FilterChip(
                selected = mode == SummaryMode.ByMonth,
                onClick = { mode = SummaryMode.ByMonth },
                label = { Text("לפי חודש") },
            )
            onOpenBudget?.let { androidx.compose.material3.AssistChip(onClick = it, label = { Text("תקציב וחשבונות") }) }
        }

        if (expenses.isEmpty()) {
            EmptyState("עדיין אין הוצאות לסיכום.")
            return@Column
        }

        when (mode) {
            SummaryMode.ByCategory -> CategorySummary(
                expenses = expenses,
                months = monthTotals.map { it.month },
                selectedMonth = selectedMonth,
                onMonthSelected = { selectedMonthText = it?.toString() },
            )
            SummaryMode.ByMonth -> MonthSummary(
                expenses = expenses,
                onMonthClick = { month ->
                    selectedMonthText = month.toString()
                    mode = SummaryMode.ByCategory
                },
            )
        }
    }
}

@Composable
private fun CategorySummary(
    expenses: List<Expense>,
    months: List<YearMonth>,
    selectedMonth: YearMonth?,
    onMonthSelected: (YearMonth?) -> Unit,
) {
    val scope = remember(expenses, selectedMonth) {
        if (selectedMonth == null) expenses else ExpenseCalculations.inMonth(expenses, selectedMonth)
    }
    val categories = remember(scope) { ExpenseCalculations.totalsByCategory(scope) }
    val total = remember(scope) { ExpenseCalculations.total(scope) }
    val max = categories.maxOfOrNull { it.totalAgorot } ?: 1L

    // Month filter: "all time" plus every month that has expenses.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(selected = selectedMonth == null, onClick = { onMonthSelected(null) }, label = { Text("כל הזמנים") })
        months.forEach { month ->
            FilterChip(
                selected = month == selectedMonth,
                onClick = { onMonthSelected(month) },
                label = { Text(DateFormats.month(month)) },
            )
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp + com.expensetracker.app.ui.theme.LocalDockInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        if (selectedMonth == null) "סך הכול" else "סך הכול ב${DateFormats.month(selectedMonth)}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(Money.format(total), style = MaterialTheme.typography.headlineSmall)
                    Text("${scope.size} הוצאות ב-${categories.size} קטגוריות", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        if (categories.isEmpty()) {
            item { EmptyState("אין הוצאות בחודש הזה.") }
        }
        items(categories, key = { it.category }) { category ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(category.category, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${category.count} הוצאות · ${percentOf(category.totalAgorot, total)}%",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(Money.format(category.totalAgorot), style = AmountTextStyle)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { category.totalAgorot.toFloat() / max },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthSummary(expenses: List<Expense>, onMonthClick: (YearMonth) -> Unit) {
    val months = remember(expenses) { ExpenseCalculations.totalsByMonth(expenses) }
    val max = months.maxOfOrNull { it.totalAgorot } ?: 1L

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp + com.expensetracker.app.ui.theme.LocalDockInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                "לחץ על חודש כדי לראות את הפירוט שלו לפי קטגוריה.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(months, key = { it.month.toString() }) { month ->
            Card(modifier = Modifier.fillMaxWidth().clickable { onMonthClick(month.month) }) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(DateFormats.month(month.month), style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${month.count} הוצאות",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(Money.format(month.totalAgorot), style = AmountTextStyle)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { month.totalAgorot.toFloat() / max },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        strokeCap = StrokeCap.Round,
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}

private fun percentOf(part: Long, whole: Long): Long = if (whole == 0L) 0 else Math.round(part * 100.0 / whole)

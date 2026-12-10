package com.expensetracker.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.Money
import com.expensetracker.app.ui.components.DateFormats
import com.expensetracker.app.ui.components.EmptyState
import com.expensetracker.app.ui.components.ExpenseRow
import java.time.YearMonth

private const val RECENT_COUNT = 5

@Composable
fun HomeScreen(
    expenses: List<Expense>,
    onExpenseClick: (Expense) -> Unit,
    onShowAllClick: () -> Unit,
    budgetAlerts: List<String> = emptyList(),
    onOpenBudget: () -> Unit = {},
) {
    val thisMonth = remember { YearMonth.now() }
    val total = remember(expenses) { ExpenseCalculations.total(expenses) }
    val monthExpenses = remember(expenses) { ExpenseCalculations.inMonth(expenses, thisMonth) }
    val monthTotal = remember(monthExpenses) { ExpenseCalculations.total(monthExpenses) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            TotalCard(
                label = "סך כל ההוצאות",
                amount = Money.format(total),
                detail = if (expenses.size == 1) "הוצאה אחת" else "${expenses.size} הוצאות",
                highlighted = true,
            )
        }
        item {
            TotalCard(
                label = "החודש (${DateFormats.month(thisMonth)})",
                amount = Money.format(monthTotal),
                detail = if (monthExpenses.size == 1) "הוצאה אחת" else "${monthExpenses.size} הוצאות",
                highlighted = false,
            )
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
                    modifier = Modifier.weight(1f),
                )
                if (expenses.isNotEmpty()) {
                    TextButton(onClick = onShowAllClick) { Text("לכל ההוצאות") }
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                if (expenses.isEmpty()) {
                    EmptyState("עדיין אין הוצאות.\nלחץ על + כדי להוסיף את הראשונה.")
                } else {
                    Column {
                        expenses.take(RECENT_COUNT).forEachIndexed { index, expense ->
                            if (index > 0) HorizontalDivider()
                            ExpenseRow(expense, onClick = { onExpenseClick(expense) }, onDeleteClick = null)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalCard(label: String, amount: String, detail: String, highlighted: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (highlighted) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        } else {
            CardDefaults.cardColors()
        },
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(
                amount,
                style = if (highlighted) MaterialTheme.typography.displaySmall else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            Text(detail, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Budgets at 80% or more this month (stage 3). Tapping opens the budget screen. */
@Composable
fun BudgetAlertCard(alerts: List<String>, onOpen: () -> Unit) {
    androidx.compose.material3.Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        androidx.compose.foundation.layout.Column(Modifier.padding(16.dp)) {
            Text("תקציב החודש", style = MaterialTheme.typography.titleMedium)
            alerts.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

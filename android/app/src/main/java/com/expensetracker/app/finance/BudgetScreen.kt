package com.expensetracker.app.finance

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.expensetracker.app.domain.Money
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.ui.TaskRow
import com.expensetracker.app.ui.components.DateFormats
import java.time.YearMonth
import java.time.ZoneId

/**
 * Monthly budgets and reminders for recurring bills. The app only compares expenses with the budget and
 * reminds; it never pays, transfers or connects to a bank.
 */
@Composable
fun BudgetScreen(
    lines: List<BudgetLine>,
    categories: List<String>,
    bills: List<TaskItem>,
    now: Long,
    onSetBudget: (String, Long) -> Unit,
    onRemoveBudget: (String) -> Unit,
    onAddBill: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onToggleBill: (TaskItem, Boolean) -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { Text("תקציב ${DateFormats.month(YearMonth.now(zone))}", style = MaterialTheme.typography.titleLarge) }
        if (lines.isEmpty()) {
            item {
                Card(Modifier.fillMaxWidth()) {
                    Text(
                        "עוד לא הוגדר תקציב. הגדר סכום חודשי לכל ההוצאות או לקטגוריה, ותראה כאן כמה נשאר ומתי יש חריגה.",
                        Modifier.padding(20.dp), textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        items(lines, key = { "b:" + it.category }) { line -> BudgetLineCard(line) { editing = line.category } }
        val open = editing
        if (open == null) {
            item { Button(onClick = { editing = NEW }) { Text("הגדרת תקציב") } }
        } else {
            item(key = "editor:$open") {
                BudgetEditor(
                    initialCategory = if (open == NEW) null else open,
                    initialAgorot = lines.firstOrNull { it.category == open }?.limitAgorot,
                    categories = categories,
                    onSave = { c, a -> onSetBudget(c, a); editing = null },
                    onRemove = { onRemoveBudget(open); editing = null }.takeIf { open != NEW },
                    onDismiss = { editing = null },
                )
            }
        }

        item {
            Spacer(Modifier.height(8.dp))
            Text("חשבונות קבועים", style = MaterialTheme.typography.titleLarge)
            Text(
                "תזכורת חוזרת לכל חשבון (חשמל, ארנונה, ועד בית...). האפליקציה רק מזכירה; היא לא משלמת ולא מתחברת לבנק.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                if (bills.isEmpty()) {
                    Text("אין עדיין תזכורות לחשבונות.", Modifier.fillMaxWidth().padding(20.dp), textAlign = TextAlign.Center)
                } else {
                    Column {
                        bills.forEachIndexed { i, task ->
                            if (i > 0) HorizontalDivider()
                            TaskRow(task, now, zone, onToggle = { onToggleBill(task, it) }, onClick = { onOpenTask(task.id) })
                        }
                    }
                }
            }
        }
        item { OutlinedButton(onClick = onAddBill) { Text("תזכורת לחשבון קבוע") } }
    }

}

private const val NEW = "\u0000new"

@Composable
fun BudgetLineCard(line: BudgetLine, onClick: (() -> Unit)? = null) {
    val color = when (line.level) {
        BudgetLevel.OK -> MaterialTheme.colorScheme.primary
        BudgetLevel.NEAR -> MaterialTheme.colorScheme.tertiary
        BudgetLevel.OVER -> MaterialTheme.colorScheme.error
    }
    Card(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        colors = if (line.level == BudgetLevel.OVER) CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        else CardDefaults.cardColors(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(line.label, style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { line.ratio.coerceIn(0f, 1f) }, color = color, modifier = Modifier.fillMaxWidth())
            Text(BudgetCheck.lineText(line), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BudgetEditor(
    initialCategory: String?,
    initialAgorot: Long?,
    categories: List<String>,
    onSave: (String, Long) -> Unit,
    onRemove: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var category by rememberSaveable { mutableStateOf(initialCategory ?: Budget.TOTAL) }
    var amount by rememberSaveable { mutableStateOf(initialAgorot?.let { Money.toInputText(it) } ?: "") }
    val agorot = Money.parseAgorot(amount)
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(if (initialCategory == null) "תקציב חודשי חדש" else "עריכת תקציב", style = MaterialTheme.typography.titleMedium)
            if (initialCategory == null) {
                Text("על מה?")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (listOf(Budget.TOTAL) + categories).forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(if (c == Budget.TOTAL) "כל ההוצאות" else c) })
                    }
                }
            } else {
                Text(if (category == Budget.TOTAL) "כל ההוצאות" else category, style = MaterialTheme.typography.bodyLarge)
            }
            OutlinedTextField(
                value = amount, onValueChange = { amount = it },
                label = { Text("סכום לחודש (ש״ח)") }, singleLine = true,
                isError = amount.isNotBlank() && agorot == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { agorot?.let { onSave(category, it) } }, enabled = agorot != null) { Text("שמירה") }
                TextButton(onClick = onDismiss) { Text("ביטול") }
                onRemove?.let { TextButton(onClick = it) { Text("הסרת התקציב", color = MaterialTheme.colorScheme.error) } }
            }
        }
    }
}

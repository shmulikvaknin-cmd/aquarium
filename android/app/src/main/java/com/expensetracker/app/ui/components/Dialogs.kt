package com.expensetracker.app.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.Money

@Composable
fun DeleteConfirmDialog(expense: Expense, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("למחוק את ההוצאה?") },
        text = {
            Text(
                "${expense.description}\n" +
                    "${Money.format(expense.amountAgorot)} · ${DateFormats.day(expense.date)}"
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("מחיקה", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}

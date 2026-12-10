package com.expensetracker.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.expensetracker.app.domain.Money
import com.expensetracker.app.ui.ImportPreview

/** Shows what a CSV file contains and lets the user pick which duplicates to import anyway. */
@Composable
fun ImportDialog(
    preview: ImportPreview,
    onToggleDuplicate: (Int) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val plan = preview.plan
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("ייבוא מקובץ CSV") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                item { Text("הוצאות חדשות לייבוא: ${plan.newRows.size}") }
                if (plan.badLines.isNotEmpty()) {
                    item {
                        Text(
                            "שורות לא תקינות שידולגו: ${plan.badLines.size} (שורות ${plan.badLines.joinToString(", ")})",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                if (plan.duplicates.isNotEmpty()) {
                    item {
                        Text(
                            "הוצאות שכבר קיימות: ${plan.duplicates.size}. סמן את אלה שתרצה לייבא בכל זאת:",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    items(plan.duplicates, key = { it.lineNumber }) { row ->
                        val e = row.expense
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = row.lineNumber in preview.selectedDuplicates,
                                    role = Role.Checkbox,
                                    onValueChange = { onToggleDuplicate(row.lineNumber) },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = row.lineNumber in preview.selectedDuplicates, onCheckedChange = null)
                            Column {
                                Text(e.description, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "${Money.format(e.amountAgorot)} · ${e.category} · ${DateFormats.day(e.date)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = preview.importCount > 0) {
                Text("ייבוא (${preview.importCount})")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}

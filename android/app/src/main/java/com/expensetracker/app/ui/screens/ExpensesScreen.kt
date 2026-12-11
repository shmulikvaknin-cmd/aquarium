package com.expensetracker.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.Money
import com.expensetracker.app.ui.components.DeleteConfirmDialog
import com.expensetracker.app.ui.components.EmptyState
import com.expensetracker.app.ui.components.ExpenseRow

@Composable
fun ExpensesScreen(
    expenses: List<Expense>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onExpenseClick: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
) {
    val results = remember(expenses, searchQuery) { ExpenseCalculations.search(expenses, searchQuery) }
    var expenseToDelete by remember { mutableStateOf<Expense?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("חיפוש לפי תיאור או קטגוריה") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Filled.Clear, contentDescription = "ניקוי החיפוש")
                    }
                }
            },
            singleLine = true,
        )

        Text(
            text = if (searchQuery.isBlank()) {
                "${expenses.size} הוצאות · ${Money.format(ExpenseCalculations.total(expenses))}"
            } else {
                "נמצאו ${results.size} הוצאות · ${Money.format(ExpenseCalculations.total(results))}"
            },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        when {
            expenses.isEmpty() -> EmptyState("עדיין אין הוצאות.\nלחץ על + כדי להוסיף.")
            results.isEmpty() -> EmptyState("לא נמצאו הוצאות שמתאימות לחיפוש.")
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
            ) {
                items(results, key = { it.id }) { expense ->
                    // New, deleted and moved expenses slide and fade into place.
                    androidx.compose.foundation.layout.Box(Modifier.animateItem()) {
                    ExpenseRow(
                        expense = expense,
                        onClick = { onExpenseClick(expense) },
                        onDeleteClick = { expenseToDelete = expense },
                    )
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    expenseToDelete?.let { expense ->
        DeleteConfirmDialog(
            expense = expense,
            onConfirm = {
                onDelete(expense)
                expenseToDelete = null
            },
            onDismiss = { expenseToDelete = null },
        )
    }
}

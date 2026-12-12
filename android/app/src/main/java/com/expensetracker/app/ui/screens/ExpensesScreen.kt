package com.expensetracker.app.ui.screens

import com.expensetracker.app.ui.components.CategoryStyles
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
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
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val categories = remember(expenses) { ExpenseCalculations.knownCategories(expenses) }
    val results = remember(expenses, searchQuery, category) {
        ExpenseCalculations.search(expenses, searchQuery).filter { category == null || it.category.trim() == category }
    }
    val filtering = searchQuery.isNotBlank() || category != null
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
            shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
        )

        // Categories: one pill each, with its icon and colour. Tapping again shows all.
        if (categories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { CategoryPill("הכול", null, category == null) { category = null } }
                items(categories) { c -> CategoryPill(c, CategoryStyles.of(c), category == c) { category = if (category == c) null else c } }
            }
        }

        Text(
            text = if (!filtering) {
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp + com.expensetracker.app.ui.theme.LocalDockInset.current),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(results, key = { it.id }) { expense ->
                    // New, deleted and moved expenses slide and fade into place.
                    ExpenseRow(
                        expense = expense,
                        onClick = { onExpenseClick(expense) },
                        onDeleteClick = { expenseToDelete = expense },
                        card = true,
                        modifier = Modifier.animateItem(),
                    )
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

@Composable
private fun CategoryPill(label: String, style: com.expensetracker.app.ui.components.CategoryStyle?, selected: Boolean, onClick: () -> Unit) {
    val accent = style?.accent ?: com.expensetracker.app.ui.theme.Accents.work
    val c = accent.color()
    val bg by androidx.compose.animation.animateColorAsState(if (selected) c else c.copy(alpha = 0.12f), label = "pill")
    Row(
        Modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(bg)
            .selectable(selected = selected, role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (style != null) {
            Icon(style.icon, contentDescription = null, tint = if (selected) androidx.compose.ui.graphics.Color.White else c, modifier = Modifier.size(16.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) androidx.compose.ui.graphics.Color.White else c)
    }
}

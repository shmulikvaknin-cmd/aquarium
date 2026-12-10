package com.expensetracker.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.ExpenseInput
import com.expensetracker.app.domain.Money
import com.expensetracker.app.domain.ValidationErrors
import com.expensetracker.app.ui.components.DateFormats
import com.expensetracker.app.ui.components.DeleteConfirmDialog
import com.expensetracker.app.ui.components.EmptyState
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * Add a new expense ([expenseId] == null) or edit an existing one.
 * [onSave] returns field errors, or null when the expense was accepted.
 */
@Composable
fun EditExpenseScreen(
    expenseId: Long?,
    loadExpense: suspend (Long) -> Expense?,
    knownCategories: List<String>,
    onSave: (ExpenseInput) -> ValidationErrors?,
    onDelete: (Expense) -> Unit,
    onDone: () -> Unit,
) {
    var loaded by remember { mutableStateOf(expenseId == null) }
    var original by remember { mutableStateOf<Expense?>(null) }

    var amountText by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var filledFromDatabase by rememberSaveable { mutableStateOf(false) }
    var errors by remember { mutableStateOf(ValidationErrors()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(expenseId) {
        if (expenseId != null) {
            val expense = loadExpense(expenseId)
            original = expense
            if (expense != null && !filledFromDatabase) {
                amountText = Money.toInputText(expense.amountAgorot)
                category = expense.category
                description = expense.description
                dateText = expense.date
                filledFromDatabase = true
            }
            loaded = true
        }
    }

    if (!loaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (expenseId != null && original == null) {
        EmptyState("ההוצאה לא נמצאה. ייתכן שהיא נמחקה.")
        return
    }

    val date = runCatching { LocalDate.parse(dateText) }.getOrNull()

    fun save() {
        val result = onSave(ExpenseInput(amountText, category, description, date))
        if (result == null) onDone() else errors = result
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; errors = errors.copy(amount = null) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("סכום בש״ח") },
            placeholder = { Text("למשל 25.50") },
            isError = errors.amount != null,
            supportingText = errors.amount?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            singleLine = true,
        )

        OutlinedTextField(
            value = category,
            onValueChange = { category = it; errors = errors.copy(category = null) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("קטגוריה") },
            placeholder = { Text("למשל אוכל או תחבורה") },
            isError = errors.category != null,
            supportingText = errors.category?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
            singleLine = true,
        )
        // Existing categories, so the same name is used every time.
        val suggestions = knownCategories.filter { it != category.trim() }
        if (suggestions.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(suggestions) { name ->
                    SuggestionChip(
                        onClick = { category = name; errors = errors.copy(category = null) },
                        label = { Text(name) },
                    )
                }
            }
        }

        OutlinedTextField(
            value = description,
            onValueChange = { description = it; errors = errors.copy(description = null) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("תיאור") },
            isError = errors.description != null,
            supportingText = errors.description?.let { { Text(it) } },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            singleLine = true,
        )

        OutlinedTextField(
            value = date?.let { DateFormats.day(it) } ?: "",
            onValueChange = {},
            modifier = Modifier.fillMaxWidth(),
            label = { Text("תאריך") },
            readOnly = true,
            isError = errors.date != null,
            supportingText = errors.date?.let { { Text(it) } },
            trailingIcon = {
                IconButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Filled.DateRange, contentDescription = "בחירת תאריך")
                }
            },
        )
        TextButton(onClick = { showDatePicker = true }) { Text("שינוי תאריך") }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Button(onClick = ::save, modifier = Modifier.weight(1f)) {
                Text(if (expenseId == null) "שמירה" else "שמירת שינויים")
            }
            OutlinedButton(onClick = onDone, modifier = Modifier.weight(1f)) { Text("ביטול") }
        }

        if (original != null) {
            TextButton(onClick = { showDeleteDialog = true }) {
                Text("מחיקת ההוצאה", color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showDatePicker) {
        ExpenseDatePicker(
            initial = date ?: LocalDate.now(),
            onDateSelected = { picked ->
                dateText = picked.toString()
                errors = errors.copy(date = null)
                showDatePicker = false
            },
            onDismiss = { showDatePicker = false },
        )
    }

    val toDelete = original
    if (showDeleteDialog && toDelete != null) {
        DeleteConfirmDialog(
            expense = toDelete,
            onConfirm = {
                showDeleteDialog = false
                onDelete(toDelete)
                onDone()
            },
            onDismiss = { showDeleteDialog = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseDatePicker(initial: LocalDate, onDateSelected: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    // The Material date picker works in UTC milliseconds.
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                state.selectedDateMillis?.let { millis ->
                    onDateSelected(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate())
                } ?: onDismiss()
            }) { Text("אישור") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    ) {
        DatePicker(state = state)
    }
}

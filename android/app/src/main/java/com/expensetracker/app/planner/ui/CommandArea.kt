package com.expensetracker.app.planner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.ui.HubActions
import com.expensetracker.app.planner.command.PlannedAction

private val SUGGESTIONS = listOf(
    "מה יש לי היום?",
    "מתי הפגישה הבאה?",
    "תזכיר לי מחר בתשע לשלוח חשבונית",
    "הוסף חלב לרשימת הקניות",
    "כמה הוצאתי השבוע על אוכל?",
    "מה פתוח לי היום?",
)

/** The command box: what was understood (to approve), a question back, or suggestions, and the text field. */
@Composable
fun CommandArea(planner: PlannerUiState, actions: HubActions) {
    var text by rememberSaveable { mutableStateOf("") }
    fun send(value: String) {
        if (value.isBlank()) return
        actions.onSubmit(value)
        text = ""
    }

    Column(Modifier.fillMaxWidth()) {
        when (val pending = planner.pending) {
            is PendingCommand.Confirm -> ConfirmCard(pending, actions)
            is PendingCommand.Clarify -> ClarifyCard(pending, actions)
            null -> LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(SUGGESTIONS) { s -> SuggestionChip(onClick = { send(s) }, label = { Text(s) }) }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                label = { Text(if (planner.pending is PendingCommand.Clarify) "תשובה" else "פקודה או שאלה") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(text) }),
            )
            IconButton(onClick = { send(text) }, enabled = text.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "שליחה")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ConfirmCard(pending: PendingCommand.Confirm, actions: HubActions) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("זה מה שהבנתי. לשמור?", style = MaterialTheme.typography.titleSmall)
            val action = pending.action
            if (action is PlannedAction.AddListItems) {
                Text(
                    if (action.listId == null) "רשימה חדשה: ${action.listName}" else "לרשימת ${action.listName}:",
                    style = MaterialTheme.typography.bodyLarge,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    action.items.forEachIndexed { index, item ->
                        InputChip(
                            selected = false,
                            onClick = { actions.onRemovePendingItem(index) },
                            label = { Text(item) },
                            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "הסרת $item") },
                        )
                    }
                }
                val note = pending.summary.lineSequence().firstOrNull { it.startsWith("(כבר ברשימה") }
                if (note != null) Text(note, style = MaterialTheme.typography.bodySmall)
            } else {
                Text(pending.summary, style = MaterialTheme.typography.bodyLarge)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = actions.onConfirm) { Text("אישור") }
                if (action is PlannedAction.AddTask) OutlinedButton(onClick = actions.onEditPending) { Text("עריכה") }
                TextButton(onClick = actions.onCancelPending) { Text("ביטול") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClarifyCard(pending: PendingCommand.Clarify, actions: HubActions) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(pending.question, style = MaterialTheme.typography.titleMedium)
            if (pending.options.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    pending.options.forEach { option ->
                        AssistChip(onClick = { actions.onChoose(option) }, label = { Text(option.label) })
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "אפשר גם לכתוב את התשובה למטה.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = actions.onCancelPending) { Text("ביטול") }
            }
        }
    }
}

package com.expensetracker.app.planner.ui

import androidx.compose.ui.platform.testTag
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.expensetracker.app.ui.components.MicIcon
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.ui.graphics.Color
import com.expensetracker.app.planner.command.PlannedAction
import com.expensetracker.app.ui.theme.pressable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip

/** A one-tap prompt above the command field: a command to send, or a screen to open. */
private class QuickPrompt(val label: String, val accent: com.expensetracker.app.ui.theme.Accent, val command: String? = null, val open: (() -> Unit)? = null)

private fun quickPrompts(actions: HubActions) = listOf(
    QuickPrompt("סיכום היום", com.expensetracker.app.ui.theme.Accents.work, command = "מה יש לי היום?"),
    QuickPrompt("הוספת הוצאה", com.expensetracker.app.ui.theme.Accents.home, open = actions.onNewExpense),
    QuickPrompt("משימה דחופה", com.expensetracker.app.ui.theme.Accents.important, open = actions.onNewUrgentTask),
)

@Composable
private fun PromptPill(label: String, accent: com.expensetracker.app.ui.theme.Accent, onClick: () -> Unit) {
    val c = accent.color()
    val dark = com.expensetracker.app.ui.theme.LocalDarkTheme.current
    // Dark: a dark pill with a coloured edge and bright, readable text.
    Text(
        label,
        style = MaterialTheme.typography.labelLarge,
        color = if (dark) Color(0xFFF1F5F9) else c,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (dark) com.expensetracker.app.ui.theme.CardDark else c.copy(alpha = 0.12f))
            .border(1.dp, c.copy(alpha = if (dark) 0.55f else 0.30f), RoundedCornerShape(50))
            .pressable(onClick, role = androidx.compose.ui.semantics.Role.Button)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** The row of one-tap prompts, for tests. */
const val PROMPTS_ROW_TAG = "promptsRow"

private val SUGGESTIONS = listOf(
    "מה המשימות שלי היום?",
    "מתי הפגישה הבאה?",
    "תזכיר לי מחר להתקשר",
    "הוסף חלב לרשימה",
    "מה יש לי היום?",
    "תזכיר לי מחר בתשע לשלוח חשבונית",
    "הוסף חלב לרשימת הקניות",
    "כמה הוצאתי השבוע על אוכל?",
    "איך אני עומד בתקציב?",
)

private val SUGGESTION_ACCENTS = com.expensetracker.app.ui.theme.Accents.let { listOf(it.work, it.home, it.calendar, it.magenta, it.personal) }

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
                modifier = Modifier.testTag(PROMPTS_ROW_TAG),
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // One-tap prompts, each a coloured pill. Some open a screen; the rest are sent as commands.
                items(quickPrompts(actions)) { p -> PromptPill(p.label, p.accent) { if (p.command != null) send(p.command) else p.open?.invoke() } }
                itemsIndexed(SUGGESTIONS) { i, s -> PromptPill(s, SUGGESTION_ACCENTS[i % SUGGESTION_ACCENTS.size]) { send(s) } }
            }
        }
        // The command field: a rounded, raised bar at the bottom with a clear send button.
        val dark = com.expensetracker.app.ui.theme.LocalDarkTheme.current
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            shape = RoundedCornerShape(30.dp),
            color = if (dark) com.expensetracker.app.ui.theme.CardDark else Color(0xF2FFFFFF),
            border = BorderStroke(1.5.dp, androidx.compose.ui.graphics.Brush.linearGradient(
                if (dark) listOf(Color(0x998B5CF6), Color(0x993B82F6)) else listOf(Color(0x997C3AED), Color(0x99DB2777), Color(0x990EA5E9)),
            )),
            shadowElevation = 6.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 4.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextField(
                    value = text,
                    onValueChange = { text = it },
                    modifier = Modifier.weight(1f),
                    label = { Text(if (planner.pending is PendingCommand.Clarify) "תשובה" else "פקודה או שאלה") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { send(text) }),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        disabledContainerColor = Color.Transparent,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                    ),
                )
                // Voice: the phone's speech screen turns speech into text; it still goes through "אישור".
                androidx.compose.foundation.layout.Box(
                    Modifier.size(44.dp).background(
                        androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF2563EB))), CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = actions.onVoice) {
                        Icon(Icons.Filled.MicIcon, contentDescription = "פקודה קולית", tint = Color.White)
                    }
                }
                androidx.compose.foundation.layout.Box(
                    Modifier.padding(start = 4.dp).size(44.dp)
                        .background(
                            if (text.isNotBlank()) com.expensetracker.app.ui.theme.Gradients.assistant
                            else androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.outlineVariant),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    IconButton(onClick = { send(text) }, enabled = text.isNotBlank()) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "שליחה", tint = Color.White)
                    }
                }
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

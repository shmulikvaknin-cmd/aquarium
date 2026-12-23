package com.expensetracker.app.planner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.ui.HubActions
import com.expensetracker.app.bridge.Shekels
import com.expensetracker.app.planner.logic.PlannerFormat
import com.expensetracker.app.planner.open.OpenDraft
import com.expensetracker.app.planner.open.OpenEntry
import com.expensetracker.app.planner.open.OpenGroup
import com.expensetracker.app.planner.open.OpenRules
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE_INPUT: DateTimeFormatter = DateTimeFormatter.ofPattern("d.M.yyyy")

/** "27.12.2026" at 09:00, or null when the text is empty or not a date. */
internal fun parseOpenDate(text: String, zone: ZoneId): Long? {
    val clean = text.trim()
    if (clean.isEmpty()) return null
    return runCatching {
        LocalDate.parse(clean, DATE_INPUT).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
    }.getOrNull()
}

internal fun openDateText(dueAt: Long?, zone: ZoneId): String =
    dueAt?.let { java.time.Instant.ofEpochMilli(it).atZone(zone).toLocalDate().format(DATE_INPUT) } ?: ""

/** The "מה פתוח" tab: everything open, in three groups, with amount and one clear next step. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OpenTab(planner: PlannerUiState, actions: HubActions) {
    val zone = remember { ZoneId.systemDefault() }
    val entries = remember(planner.tasks, planner.waiting) { OpenRules.entries(planner.tasks, planner.waiting) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<OpenEntry?>(null) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (planner.demo) item { com.expensetracker.app.assistant.ui.DemoBanner() }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("מה פתוח", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "כל מה שמחכה לך במקום אחד.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(onClick = { adding = true }) { Text("פריט חדש") }
            }
        }
        OpenGroup.entries.forEach { group ->
            val rows = OpenRules.inGroup(entries, group)
            item {
                Text(
                    "${group.label} (${rows.size})",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            if (rows.isEmpty()) {
                item {
                    Text(
                        when (group) {
                            OpenGroup.NEEDS_ME -> "אין כרגע דברים שצריכים אותך."
                            OpenGroup.WAITING -> "לא מחכים כרגע לתשובה מאף אחד."
                            OpenGroup.CLOSED -> "עדיין אין פריטים שנסגרו."
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(rows, key = { "${it.source}-${it.id}" }) { entry ->
                OpenRow(entry, planner.now, zone, actions, onEdit = { editing = entry })
            }
        }
    }

    if (adding) {
        OpenFormDialog(
            title = "פריט פתוח חדש", initial = null, zone = zone,
            onDismiss = { adding = false },
            onSave = { draft -> adding = false; actions.onAddOpen(draft) },
        )
    }
    editing?.let { entry ->
        OpenFormDialog(
            title = "עריכת פריט", initial = entry, zone = zone,
            onDismiss = { editing = null },
            onSave = { draft -> editing = null; actions.onEditOpen(entry, draft) },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenRow(entry: OpenEntry, now: Long, zone: ZoneId, actions: HubActions, onEdit: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry.title, style = MaterialTheme.typography.titleMedium)
            val details = listOfNotNull(
                entry.dueAt?.let { PlannerFormat.due(it, now, zone) },
                entry.amountAgorot?.let { Shekels.format(it) },
                entry.group.label,
            ).joinToString(" · ")
            Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (entry.nextStep.isNotBlank()) {
                Text("צעד הבא: ${entry.nextStep}", style = MaterialTheme.typography.bodyLarge)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onEdit) { Text("עריכה") }
                OpenGroup.entries.filter { it != entry.group }.forEach { group ->
                    TextButton(onClick = { actions.onMoveOpen(entry, group) }) {
                        Text(if (group == OpenGroup.CLOSED) "סגירה" else "העברה ל${group.label}")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpenFormDialog(
    title: String,
    initial: OpenEntry?,
    zone: ZoneId,
    onDismiss: () -> Unit,
    onSave: (OpenDraft) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initial?.title ?: "") }
    var group by rememberSaveable { mutableStateOf(initial?.group ?: OpenGroup.NEEDS_ME) }
    var date by rememberSaveable { mutableStateOf(openDateText(initial?.dueAt, zone)) }
    var amount by rememberSaveable {
        mutableStateOf(initial?.amountAgorot?.let { Shekels.toInputText(it) } ?: "")
    }
    var nextStep by rememberSaveable { mutableStateOf(initial?.nextStep ?: "") }
    val dateValid = date.isBlank() || parseOpenDate(date, zone) != null
    val amountValid = amount.isBlank() || Shekels.parseAgorot(amount) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("מה פתוח?") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (initial == null) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OpenGroup.entries.forEach { g ->
                            FilterChip(selected = group == g, onClick = { group = g }, label = { Text(g.label) })
                        }
                    }
                }
                OutlinedTextField(
                    date, { date = it }, label = { Text("תאריך יעד (לא חובה)") },
                    placeholder = { Text("27.12.2026") }, singleLine = true, isError = !dateValid,
                    supportingText = if (!dateValid) ({ Text("כתוב תאריך כמו 27.12.2026") }) else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    amount, { amount = it }, label = { Text("סכום בשקלים (לא חובה)") },
                    singleLine = true, isError = !amountValid,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    nextStep, { nextStep = it }, label = { Text("צעד הבא") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && dateValid && amountValid,
                onClick = {
                    onSave(
                        OpenDraft(
                            title = name.trim(), group = group, dueAt = parseOpenDate(date, zone),
                            amountAgorot = if (amount.isBlank()) null else Shekels.parseAgorot(amount),
                            nextStep = nextStep.trim(),
                        )
                    )
                },
            ) { Text("שמירה") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}

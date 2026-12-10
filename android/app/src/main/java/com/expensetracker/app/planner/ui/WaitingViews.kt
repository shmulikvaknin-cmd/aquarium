package com.expensetracker.app.planner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.ui.HubActions
import com.expensetracker.app.planner.logic.PlannerFormat
import com.expensetracker.app.planner.waiting.WaitingItem
import com.expensetracker.app.planner.waiting.WaitingRules
import java.time.Instant
import java.time.ZoneId

/** Quick choices for "when to check again". */
private val CHECK_CHOICES = listOf("מחר" to 1L, "בעוד 3 ימים" to 3L, "בעוד שבוע" to 7L, "ללא תאריך" to -1L)

private fun checkAtIn(days: Long, now: Long, zone: ZoneId): Long? = if (days < 0) null
else Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(days).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

/** The "ממתין" tab: who or what you are waiting for, and when to check again. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaitingTab(planner: PlannerUiState, actions: HubActions) {
    val zone = remember { ZoneId.systemDefault() }
    var who by rememberSaveable { mutableStateOf("") }
    var what by rememberSaveable { mutableStateOf("") }
    var choice by rememberSaveable { mutableIntStateOf(1) }
    var showDone by rememberSaveable { mutableStateOf(false) }
    val shown = WaitingRules.filter(planner.waiting, "", showDone)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (planner.demo) item { com.expensetracker.app.assistant.ui.DemoBanner() }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("ממתין לתשובה", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(who, { who = it }, label = { Text("ממי (לא חובה)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(what, { what = it }, label = { Text("למה אתה מחכה") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("מתי לבדוק שוב?", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CHECK_CHOICES.forEachIndexed { i, (label, _) ->
                            FilterChip(selected = choice == i, onClick = { choice = i }, label = { Text(label) })
                        }
                    }
                    Button(
                        enabled = who.isNotBlank() || what.isNotBlank(),
                        onClick = {
                            actions.onAddWaiting(who, what, checkAtIn(CHECK_CHOICES[choice].second, planner.now, zone))
                            who = ""; what = ""
                        },
                    ) { Text("הוספה") }
                    Text(
                        "אפשר גם להקליד בשורת הפקודה: \"אני מחכה לתשובה מדני על ההצעה\".",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("רשימה", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                FilterChip(selected = showDone, onClick = { showDone = !showDone }, label = { Text("כולל מה שהתקבל") })
            }
        }
        if (shown.isEmpty()) item { Text("אין פריטים ממתינים.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(shown, key = { it.id }) { WaitingRow(it, planner.now, zone, actions) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WaitingRow(item: WaitingItem, now: Long, zone: ZoneId, actions: HubActions) {
    val late = !item.done && item.checkAt != null && item.checkAt <= now
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = item.done, onCheckedChange = { actions.onWaitingDone(item, it) })
                Column(Modifier.weight(1f)) {
                    Text(
                        item.title, style = MaterialTheme.typography.titleMedium,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                    )
                    Text(
                        when {
                            item.done -> "התקבל"
                            item.checkAt == null -> "ללא תאריך בדיקה"
                            else -> "לבדוק: " + PlannerFormat.due(item.checkAt, now, zone) + if (late) " · הגיע הזמן" else ""
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (!item.done) {
                FlowRow(Modifier.padding(start = 12.dp)) {
                    TextButton(onClick = { actions.onWaitingReminder(item) }) { Text("תזכורת לבדוק") }
                    TextButton(onClick = { actions.onSetWaitingCheck(item, checkAtIn(3, now, zone)) }) { Text("לדחות ב-3 ימים") }
                    TextButton(onClick = { actions.onDeleteWaiting(item) }) { Text("מחיקה", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

/** On the Today tab: items whose check date has come. */
@Composable
fun WaitingDueCard(planner: PlannerUiState, onOpen: () -> Unit) {
    val zone = remember { ZoneId.systemDefault() }
    val due = WaitingRules.dueForCheck(planner.waiting, planner.now, zone)
    if (due.isEmpty()) return
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("לבדוק היום: ממתין לתשובה", style = MaterialTheme.typography.titleMedium)
            due.take(4).forEach { Text("• " + it.title, style = MaterialTheme.typography.bodyLarge) }
            TextButton(onClick = onOpen) { Text("לרשימה") }
        }
    }
}

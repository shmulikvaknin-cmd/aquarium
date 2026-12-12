package com.expensetracker.app.planner.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.ui.HubActions
import com.expensetracker.app.planner.data.DigestSettings
import com.expensetracker.app.planner.logic.DailyDigest
import com.expensetracker.app.planner.logic.DayMode
import com.expensetracker.app.planner.logic.DayModes
import com.expensetracker.app.planner.logic.PlannerSearch
import com.expensetracker.app.planner.model.TaskItem
import java.time.ZoneId

@Composable
fun DayModeChips(mode: DayMode, onChange: (DayMode) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DayMode.entries.forEach { m ->
            com.expensetracker.app.ui.theme.FilterPill(m.label, selected = m == mode, onClick = { onChange(m) }, brush = com.expensetracker.app.ui.theme.Gradients.coral)
        }
    }
}

/** "תקציר הבוקר": one line about today's tasks, shown even without a calendar. */
@Composable
fun MorningDigestCard(planner: PlannerUiState, eventCount: Int?) {
    val zone = remember { ZoneId.systemDefault() }
    val digest = DailyDigest.morning(planner.tasks, eventCount, planner.now, zone)
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("תקציר הבוקר", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(DailyDigest.morningText(digest, planner.now, zone), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun TaskSection(title: String, tasks: List<TaskItem>, empty: String, planner: PlannerUiState, actions: HubActions) {
    val zone = remember { ZoneId.systemDefault() }
    Text(title, style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Card(Modifier.fillMaxWidth()) {
        if (tasks.isEmpty()) {
            Text(
                empty,
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column {
                tasks.take(12).forEachIndexed { index, task ->
                    if (index > 0) HorizontalDivider()
                    TaskRow(task, planner.now, zone, onToggle = { actions.onToggleTask(task, it) }, onClick = { actions.onOpenTask(task.id) })
                }
            }
        }
    }
}

/** "יום עבודה" / "סידורים": only the tasks and lists that fit. */
@Composable
fun DayModeContent(mode: DayMode, planner: PlannerUiState, actions: HubActions) {
    val tasks = DayModes.openTasks(mode, planner.tasks)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TaskSection(
            "משימות: ${mode.label}", tasks,
            "אין משימות פתוחות שמתאימות. משימה מתאימה לפי הקטגוריה שלה (למשל \"${if (mode == DayMode.WORK) "עבודה" else "סידורים"}\") או מילה בכותרת.",
            planner, actions,
        )
        val lists = planner.lists.filter { DayModes.listFits(mode, it) }
        lists.forEach { list ->
            val open = PlannerSearch.filterItems(planner.items.filter { it.listId == list.id }, "", com.expensetracker.app.planner.logic.ItemFilter.OPEN)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("רשימת ${list.name}", style = MaterialTheme.typography.titleMedium)
                    if (open.isEmpty()) Text("אין פריטים פתוחים.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    open.take(8).forEach { Text("• ${it.text}", style = MaterialTheme.typography.bodyLarge) }
                    if (open.size > 8) Text("ועוד ${open.size - 8}…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    TextButton(onClick = { actions.onOpenList(list.id) }) { Text("לפתיחת הרשימה") }
                }
            }
        }
        Text(
            "המצב רק מסנן את התצוגה. שום משימה לא משתנה או נמחקת.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** "סגירת יום": what was done today, what is still open, and what comes tomorrow. */
@Composable
fun EveningReviewContent(planner: PlannerUiState, actions: HubActions) {
    val zone = remember { ZoneId.systemDefault() }
    val review = DailyDigest.evening(planner.tasks, planner.now, zone)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("סקירת הערב", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(DailyDigest.eveningText(review), style = MaterialTheme.typography.bodyLarge)
            }
        }
        TaskSection("בוצע היום", review.doneToday, "עוד לא סימנת משימות היום.", planner, actions)
        TaskSection("עדיין פתוח", review.stillOpen, "אין משימות פתוחות להיום. ערב טוב!", planner, actions)
        TaskSection("מחר", review.tomorrow, "אין משימות למחר.", planner, actions)
    }
}

private fun timeText(minute: Int) = "%02d:%02d".format(minute / 60, minute % 60)

/** Settings: whether and when to get the morning brief and the evening review as notifications. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DigestSettingsCard(settings: DigestSettings, canNotify: Boolean, onChange: (DigestSettings) -> Unit, onFixNotifications: () -> Unit) {
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            DigestRow("תקציר בוקר", settings.morningOn, settings.morningMinute,
                onToggle = { onChange(settings.copy(morningOn = it)) }, onPickTime = { picking = "morning" })
            DigestRow("סקירת ערב", settings.eveningOn, settings.eveningMinute,
                onToggle = { onChange(settings.copy(eveningOn = it)) }, onPickTime = { picking = "evening" })
            if ((settings.morningOn || settings.eveningOn) && !canNotify) {
                Text("ההתראות של האפליקציה כבויות, ולכן התקציר לא יופיע.", color = MaterialTheme.colorScheme.error)
                OutlinedButton(onClick = onFixNotifications) { Text("הפעלת התראות") }
            }
            Text(
                "ההתראה מציגה כמה משימות יש ומה הבאה בתור. היא נבנית בטלפון מהמשימות בלבד, ויכולה להגיע באיחור של כמה דקות. " +
                    "במסך הנעילה מוצגת רק הכותרת.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    picking?.let { which ->
        val minute = if (which == "morning") settings.morningMinute else settings.eveningMinute
        val state = rememberTimePickerState(initialHour = minute / 60, initialMinute = minute % 60, is24Hour = true)
        AlertDialog(
            onDismissRequest = { picking = null },
            title = { Text("באיזו שעה?") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val m = state.hour * 60 + state.minute
                    onChange(if (which == "morning") settings.copy(morningMinute = m) else settings.copy(eveningMinute = m))
                    picking = null
                }) { Text("אישור") }
            },
            dismissButton = { TextButton(onClick = { picking = null }) { Text("ביטול") } },
        )
    }
}

@Composable
private fun DigestRow(label: String, on: Boolean, minute: Int, onToggle: (Boolean) -> Unit, onPickTime: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        TextButton(onClick = onPickTime, enabled = on) { Text(timeText(minute)) }
        Switch(checked = on, onCheckedChange = onToggle, modifier = Modifier.semantics { contentDescription = "התראת $label" })
    }
}

package com.expensetracker.app.planner.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.expensetracker.app.planner.logic.PlannerFormat
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset

private val CATEGORY_SUGGESTIONS = listOf("עבודה", "בית", "אישי", "חשבונות", "סידורים")
private val NAG_OPTIONS = listOf(0, 15, 30, 60)

/** Create or edit a task or reminder. Nothing is saved until "שמירה". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTaskScreen(
    load: suspend () -> TaskItem,
    onSave: (TaskItem) -> Unit,
    onDelete: (TaskItem) -> Unit,
) {
    var original by remember { mutableStateOf<TaskItem?>(null) }
    LaunchedEffect(Unit) { original = load() }
    val task = original
    if (task == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    TaskForm(task, onSave, onDelete)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskForm(initial: TaskItem, onSave: (TaskItem) -> Unit, onDelete: (TaskItem) -> Unit) {
    val zone = remember { ZoneId.systemDefault() }
    val context = LocalContext.current
    var title by remember { mutableStateOf(initial.title) }
    var notes by remember { mutableStateOf(initial.notes) }
    var due by remember { mutableStateOf(initial.dueAt?.let { localDateTimeOf(it, zone) }) }
    var priority by remember { mutableStateOf(initial.priority) }
    var category by remember { mutableStateOf(initial.category) }
    var repeat by remember { mutableStateOf(initial.repeat) }
    var nag by remember { mutableIntStateOf(initial.nagMinutes) }
    var confirmUntilAck by remember { mutableStateOf(initial.confirmUntilAck) }
    var amount by remember { mutableStateOf(initial.amountAgorot?.let { com.expensetracker.app.bridge.Shekels.toInputText(it) } ?: "") }
    var nextStep by remember { mutableStateOf(initial.nextStep) }
    var phone by remember { mutableStateOf(initial.phone) }
    var address by remember { mutableStateOf(initial.address) }
    var titleError by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val now = System.currentTimeMillis()

    fun save() {
        if (title.isBlank()) {
            titleError = true
            return
        }
        val dueAt = due?.atZone(zone)?.toInstant()?.toEpochMilli()
        // A meeting keeps its length when its start moves.
        val length = if (initial.isMeeting && initial.dueAt != null) (initial.endAt ?: initial.dueAt) - initial.dueAt else null
        val endAt = if (initial.isMeeting && dueAt != null) dueAt + (length ?: (60 * 60_000L)) else initial.endAt
        onSave(
            initial.copy(
                endAt = endAt,
                title = title.trim(), notes = notes.trim(), dueAt = dueAt, priority = priority, category = category.trim(),
                repeat = if (dueAt == null) Repeat.NONE else repeat, nagMinutes = if (dueAt == null) 0 else nag,
                confirmUntilAck = dueAt != null && confirmUntilAck,
                amountAgorot = if (amount.isBlank()) null else com.expensetracker.app.bridge.Shekels.parseAgorot(amount),
                nextStep = nextStep.trim(),
                phone = phone.trim(), address = address.trim(),
            )
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it; titleError = false },
            label = { Text(if (initial.isMeeting) "נושא הפגישה" else "מה צריך לעשות?") },
            isError = titleError,
            supportingText = if (titleError) ({ Text("צריך לכתוב כותרת") }) else null,
            modifier = Modifier.fillMaxWidth(),
        )

        Text("מועד ותזכורת", style = MaterialTheme.typography.titleMedium)
        val current = due
        if (current == null) {
            Text("בלי מועד: המשימה תופיע ברשימה, בלי התראה.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = { pickDate = true }) { Text("הוספת מועד ותזכורת") }
        } else {
            val millis = current.atZone(zone).toInstant().toEpochMilli()
            Text(PlannerFormat.due(millis, now, zone), style = MaterialTheme.typography.bodyLarge)
            if (millis <= now && initial.dueAt != millis) {
                Text("המועד הזה כבר עבר, לכן לא תוצג התראה עבורו.", color = MaterialTheme.colorScheme.error)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickDate = true }) { Text("תאריך") }
                OutlinedButton(onClick = { pickTime = true }) { Text("שעה") }
                TextButton(onClick = { due = null }) { Text("הסרת המועד") }
            }
            Dropdown("חזרה", repeat.label, Repeat.entries.map { it.label }) { repeat = Repeat.entries[it] }
            Dropdown("להזכיר שוב עד שאסמן בוצע", PlannerFormat.nag(nag), NAG_OPTIONS.map { PlannerFormat.nag(it) }) { nag = NAG_OPTIONS[it] }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("הזכר עד שאאשר", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "תזכורת אחת יום לפני ב-09:00, וביום המועד 3 תזכורות עם צלצול החל מ-08:00 ועד הפגישה, עד שתלחץ \"אישרתי\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = confirmUntilAck, onCheckedChange = { confirmUntilAck = it })
            }
            if (initial.confirmUntilAck) {
                Text(
                    if (initial.ackedAt != null) {
                        "אושר ב-" + PlannerFormat.due(initial.ackedAt, now, zone)
                    } else "ממתין לאישור",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (initial.ackedAt != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
        }

        Text("חשיבות", style = MaterialTheme.typography.titleMedium)
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            Priority.entries.forEachIndexed { index, p ->
                SegmentedButton(
                    selected = priority == p,
                    onClick = { priority = p },
                    shape = SegmentedButtonDefaults.itemShape(index, Priority.entries.size),
                ) { Text(p.label) }
            }
        }

        OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("קטגוריה") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CATEGORY_SUGGESTIONS.take(4).forEach { c -> FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }) }
        }

        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("הערות") }, minLines = 2, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = amount, onValueChange = { amount = it }, label = { Text("סכום בשקלים (לא חובה)") },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = nextStep, onValueChange = { nextStep = it }, label = { Text("צעד הבא (למסך מה פתוח)") },
            singleLine = true, modifier = Modifier.fillMaxWidth(),
        )

        Text("פרטים נוספים (לא חובה)", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = phone, onValueChange = { phone = it }, label = { Text("מספר טלפון") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(),
        )
        if (phone.isNotBlank()) TextButton(onClick = { dial(context, phone) }) { Text("פתיחה בחייגן") }
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("כתובת") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (address.isNotBlank()) TextButton(onClick = { openMap(context, address) }) { Text("פתיחה במפות") }
        Text(
            "הטלפון והכתובת נשמרים רק בטלפון. האפליקציה לא מחייגת, לא משתמשת במיקום ולא מבקשת הרשאות לשם כך.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = ::save, modifier = Modifier.weight(1f)) { Text("שמירה") }
            if (initial.id != 0L) {
                OutlinedButton(onClick = { confirmDelete = true }) { Text("מחיקה", color = MaterialTheme.colorScheme.error) }
            }
        }
    }

    if (pickDate) {
        val startDate = (due?.toLocalDate() ?: LocalDate.now(zone))
        val state = rememberDatePickerState(initialSelectedDateMillis = startDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { picked ->
                        val date = Instant.ofEpochMilli(picked).atZone(ZoneOffset.UTC).toLocalDate()
                        val time = due?.toLocalTime() ?: LocalTime.of(9, 0)
                        val hadTime = due != null
                        due = LocalDateTime.of(date, time)
                        if (!hadTime) pickTime = true
                    }
                    pickDate = false
                }) { Text("אישור") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("ביטול") } },
        ) { DatePicker(state = state) }
    }

    if (pickTime) {
        val start = due?.toLocalTime() ?: LocalTime.of(9, 0)
        val state = rememberTimePickerState(initialHour = start.hour, initialMinute = start.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text("באיזו שעה?") },
            text = { TimePicker(state = state) },
            confirmButton = {
                TextButton(onClick = {
                    val date = due?.toLocalDate() ?: LocalDate.now(zone)
                    due = LocalDateTime.of(date, LocalTime.of(state.hour, state.minute))
                    pickTime = false
                }) { Text("אישור") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("ביטול") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("למחוק את המשימה?") },
            text = { Text("\"${initial.title}\" תימחק מהטלפון, יחד עם התזכורת שלה.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete(initial) }) {
                    Text("מחיקה", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("ביטול") } },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Dropdown(label: String, value: String, options: List<String>, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { onSelect(index); expanded = false })
            }
        }
    }
}

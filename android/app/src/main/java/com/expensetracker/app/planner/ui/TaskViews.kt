package com.expensetracker.app.planner.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.runtime.getValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.ui.HubActions
import com.expensetracker.app.planner.logic.PlannerFormat
import com.expensetracker.app.planner.logic.PlannerSearch
import com.expensetracker.app.planner.logic.ReminderRules
import com.expensetracker.app.planner.logic.TaskFilter
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.TaskItem
import java.time.Instant
import java.time.ZoneId

/** Warns when reminders can't pop up on time, with a button to fix it. Shown only when there are open reminders. */
@Composable
fun ReminderAccessBanner(planner: PlannerUiState, actions: HubActions) {
    if (planner.demo || !planner.hasOpenReminders) return
    val (text, button, onClick) = when {
        !planner.canNotify -> Triple(
            "ההתראות של האפליקציה כבויות, ולכן התזכורות לא יקפצו. הן עדיין שמורות ומוצגות כאן.",
            "הפעלת התראות",
            actions.onFixNotifications,
        )
        !planner.canScheduleExact -> Triple(
            "תזכורות עלולות להגיע באיחור של כמה דקות, כי Android לא מאפשר לאפליקציה \"שעון מעורר מדויק\".",
            "לאפשר תזכורות מדויקות",
            actions.onFixExactAlarms,
        )
        else -> return
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(text, style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onClick) { Text(button) }
        }
    }
}

/** "משימות להיום" on the Today tab: open tasks due today or overdue. */
@Composable
fun TodayTasksCard(planner: PlannerUiState, actions: HubActions, onShowAll: () -> Unit) {
    val zone = remember { ZoneId.systemDefault() }
    val today = PlannerSearch.filterTasks(planner.tasks, "", TaskFilter.TODAY, planner.now, zone)
    val openCount = planner.tasks.count { !it.done }
    Text("משימות להיום", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Card(Modifier.fillMaxWidth()) {
        if (today.isEmpty()) {
            Text(
                if (openCount == 0) "אין משימות פתוחות. אפשר להוסיף עם הפקודה למטה, למשל \"תזכיר לי מחר ב-9 בבוקר...\""
                else "אין משימות להיום.",
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column {
                today.take(6).forEachIndexed { index, task ->
                    if (index > 0) HorizontalDivider()
                    TaskRow(task, planner.now, zone, onToggle = { actions.onToggleTask(task, it) }, onClick = { actions.onOpenTask(task.id) })
                }
            }
        }
        if (openCount > 0) {
            TextButton(onClick = onShowAll, modifier = Modifier.padding(horizontal = 8.dp)) { Text("כל המשימות ($openCount פתוחות)") }
        }
    }
}

@Composable
fun TaskRow(
    task: TaskItem, now: Long, zone: ZoneId, onToggle: (Boolean) -> Unit, onClick: () -> Unit,
    tags: (@Composable () -> Unit)? = null,
) {
    val context = LocalContext.current
    val overdue = ReminderRules.isOverdue(task, now)
    // Completing a task fades it a little and the check pops briefly: short, and only on that change.
    val fade by androidx.compose.animation.core.animateFloatAsState(if (task.done) 0.55f else 1f, label = "taskFade")
    val pop by androidx.compose.animation.core.animateFloatAsState(
        if (task.done) 1f else 0f,
        animationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 600f),
        label = "taskPop",
    )
    // A completed task's line takes a soft tint of the check colour.
    val checkColor = (taskTag(task)?.second ?: com.expensetracker.app.ui.theme.Accents.work).color()
    val tint by androidx.compose.animation.animateColorAsState(
        if (task.done) checkColor.copy(alpha = 0.10f) else androidx.compose.ui.graphics.Color.Transparent, label = "taskTint",
    )
    val stripe = (taskTag(task)?.second ?: com.expensetracker.app.ui.theme.Accents.local).color()
    Row(
        modifier = Modifier.fillMaxWidth()
            .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
            .background(tint, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .clickable(onClick = onClick).padding(horizontal = 2.dp, vertical = 2.dp)
            .graphicsLayer { alpha = fade },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A thin colour stripe at the start edge (the right, in Hebrew) says the task's kind at a glance.
        androidx.compose.foundation.layout.Box(
            Modifier.padding(vertical = 8.dp).width(4.dp).fillMaxHeight()
                .background(stripe.copy(alpha = if (task.done) 0.35f else 1f), androidx.compose.foundation.shape.RoundedCornerShape(50)),
        )
        com.expensetracker.app.ui.theme.CircleCheck(
            checked = task.done,
            onCheckedChange = onToggle,
            color = checkColor,
            modifier = Modifier.graphicsLayer {
                val scale = 1f + 0.15f * kotlin.math.sin(pop * Math.PI.toFloat())
                scaleX = scale; scaleY = scale
            },
        )
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                task.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (task.priority == Priority.HIGH && !task.done) FontWeight.Bold else null,
                textDecoration = if (task.done) TextDecoration.LineThrough else null,
                color = if (task.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
            // Priority and category are shown once, as the tag below, not again in this line.
            val details = PlannerFormat.details(task.withoutTagInfo(), now, zone) + if (overdue) " · באיחור" else ""
            if (details.isNotBlank()) {
                Text(
                    details.removePrefix(" · "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (overdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (task.confirmUntilAck && !task.done) {
                Text(
                    if (task.ackedAt != null) "אושר" else "ממתין לאישור",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (task.ackedAt != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                )
            }
            val tag = taskTag(task)
            if (tags != null || tag != null) {
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (tags != null) tags() else if (tag != null) com.expensetracker.app.ui.theme.TagBadge(tag.first, tag.second)
                }
            }
        }
        if (task.phone.isNotBlank() && !task.done) {
            IconButton(onClick = { dial(context, task.phone) }) { Icon(Icons.Filled.Call, contentDescription = "חיוג ל-${task.phone}") }
        }
    }
}

/** Opens the phone app with the number filled in. Nothing is dialed until the user presses call there. */
fun dial(context: Context, phone: String) {
    openSafely(context, Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone.trim()))))
}

/** Opens a maps app on the address. The address is handed to that app only when the user presses this. */
fun openMap(context: Context, address: String) {
    openSafely(context, Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(address.trim()))))
}

private fun openSafely(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // No app for this on the phone; nothing to do.
    }
}

@Composable
fun TasksTab(planner: PlannerUiState, actions: HubActions) {
    val zone = remember { ZoneId.systemDefault() }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(TaskFilter.OPEN) }
    val tasks = PlannerSearch.filterTasks(planner.tasks, query, filter, planner.now, zone)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (planner.demo) item { com.expensetracker.app.assistant.ui.DemoBanner() }
        item { ReminderAccessBanner(planner, actions) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("חיפוש במשימות") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                )
                Spacer(Modifier.size(8.dp))
                com.expensetracker.app.ui.theme.GradientButton("חדשה", onClick = { actions.onOpenTask(null) }, icon = Icons.Filled.Add)
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskFilter.entries) { f ->
                    com.expensetracker.app.ui.theme.FilterPill(f.label, selected = filter == f, onClick = { filter = f })
                }
            }
        }
        if (tasks.isEmpty()) {
            item {
                Text(
                    when {
                        query.isNotBlank() -> "לא נמצאו משימות עבור \"$query\"."
                        filter == TaskFilter.DONE -> "עדיין אין משימות שבוצעו."
                        filter == TaskFilter.TODAY -> "אין משימות להיום."
                        else -> "אין משימות. אפשר להוסיף בכפתור \"חדשה\" או בפקודה, למשל \"תזכיר לי מחר בשמונה בבוקר להתקשר לבנק\"."
                    },
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(tasks, key = { it.id }) { task ->
            Card(Modifier.fillMaxWidth().animateItem()) {
                TaskRow(task, planner.now, zone, onToggle = { actions.onToggleTask(task, it) }, onClick = { actions.onOpenTask(task.id) })
            }
        }
    }
}

/** For the edit screen: the local date and time of an epoch-millisecond moment. */
internal fun localDateTimeOf(millis: Long, zone: ZoneId) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()


/**
 * The one tag a task shows: "חשוב" when it is important and still open, otherwise its category.
 * Never both, so the row stays calm.
 */
fun taskTag(task: TaskItem): Pair<String, com.expensetracker.app.ui.theme.Accent>? {
    val a = com.expensetracker.app.ui.theme.Accents
    if (task.priority == Priority.HIGH && !task.done) return "חשוב" to a.important
    val c = task.category.trim()
    return when {
        c.isEmpty() -> null
        "אישי" in c -> c to a.personal
        "בית" in c -> c to a.home
        "עבודה" in c -> c to a.work
        else -> c to a.local
    }
}

/** The task without what its tag already says, for the details line. Display only: nothing is saved. */
fun TaskItem.withoutTagInfo(): TaskItem = copy(priority = Priority.NORMAL, category = "")

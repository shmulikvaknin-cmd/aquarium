package com.expensetracker.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.agent.HebrewFormat
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.Money
import com.expensetracker.app.planner.logic.DailyDigest
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.ui.TaskRow
import com.expensetracker.app.planner.waiting.WaitingItem
import com.expensetracker.app.planner.waiting.WaitingRules
import com.expensetracker.app.ui.components.MicIcon
import com.expensetracker.app.ui.components.WalletIcon
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Everything the home screen shows. Built from data the app already has; nothing new is read or stored. */
data class DashboardData(
    val now: Long,
    val tasks: List<TaskItem>,
    val expenses: List<Expense>,
    /** Calendar events already read; null when no calendar is connected or they are not ready. */
    val events: List<CalendarEvent>?,
    val waiting: List<WaitingItem>,
    val budgetAlerts: List<String>,
    val demo: Boolean,
    /** Task suggestions from Gmail messages already read in this session; null when Gmail was not read. */
    val mailSuggestions: Int? = null,
)

class DashboardActions(
    val onNewTask: () -> Unit,
    val onNewReminder: () -> Unit,
    val onNewExpense: () -> Unit,
    val onAskAssistant: () -> Unit,
    val onOpenTask: (Long) -> Unit,
    val onToggleTask: (TaskItem, Boolean) -> Unit,
    val onOpenExpenses: () -> Unit,
    val onOpenBudget: () -> Unit,
    val onOpenWaiting: () -> Unit,
    val onOpenTasks: () -> Unit,
    val onOpenGmail: () -> Unit = {},
)

/** Where a line on the home screen comes from. */
enum class HomeSource(val label: String) { LOCAL("מקומי"), CALENDAR("יומן"), GMAIL("Gmail") }

/** A meeting on the home screen: saved in the app, or read from the connected calendar. */
data class HomeMeeting(val title: String, val start: Long, val end: Long?, val source: HomeSource, val taskId: Long? = null)

/** The next meetings in the coming [days] days, from the app and the calendar, soonest first. */
internal fun upcomingMeetings(tasks: List<TaskItem>, events: List<CalendarEvent>?, now: Long, days: Long = 7, max: Int = 4): List<HomeMeeting> {
    val until = now + days * 24 * 60 * 60_000L
    val local = tasks.filter { it.isMeeting && !it.done && it.dueAt != null && (it.endAt ?: it.dueAt) > now && it.dueAt < until }
        .map { HomeMeeting(it.title, it.dueAt!!, it.endAt, HomeSource.LOCAL, it.id) }
    val calendar = events.orEmpty().filter { !it.isAllDay && it.end.toEpochMilli() > now && it.start.toEpochMilli() < until }
        .map { HomeMeeting(it.displayTitle, it.start.toEpochMilli(), it.end.toEpochMilli(), HomeSource.CALENDAR) }
    return (local + calendar).sortedBy { it.start }.take(max)
}

/** Greeting by the hour of the day. */
internal fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "בוקר טוב"
    in 12..16 -> "צהריים טובים"
    in 17..21 -> "ערב טוב"
    else -> "לילה טוב"
}

@Composable
fun DashboardScreen(data: DashboardData, actions: DashboardActions, zone: ZoneId = ZoneId.systemDefault()) {
    val nowTime = Instant.ofEpochMilli(data.now).atZone(zone)
    val today = nowTime.toLocalDate()
    val digest = remember(data.tasks, data.now, data.events) {
        DailyDigest.morning(data.tasks, data.events?.count { it.start.atZone(zone).toLocalDate() == today }, data.now, zone)
    }
    val upcoming = remember(data.tasks, data.now) {
        data.tasks.filter { !it.done && !it.isMeeting && it.dueAt != null && it.dueAt >= data.now && it.id != digest.next?.id }
            .sortedBy { it.dueAt }.take(3)
    }
    val meetings = remember(data.tasks, data.events, data.now) { upcomingMeetings(data.tasks, data.events, data.now) }
    val nextEvent = remember(data.events, data.now) {
        data.events?.filter { it.end.toEpochMilli() > data.now }?.minByOrNull { it.start }
    }
    val waitingDue = remember(data.waiting, data.now) { WaitingRules.dueForCheck(data.waiting, data.now, zone).size }

    // Cards rise in gently the first time the screen opens.
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Text(greeting(nowTime.hour), style = MaterialTheme.typography.headlineMedium)
                Text(
                    HebrewFormat.date(today),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    DailyDigest.morningText(digest, data.now, zone),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (data.demo) {
                    Text(
                        "מצב הדגמה פעיל",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("הוסף משימה", Icons.Filled.Add, Modifier.weight(1f), actions.onNewTask)
                    QuickAction("הוסף תזכורת", Icons.Filled.Notifications, Modifier.weight(1f), actions.onNewReminder)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("הוסף הוצאה", Icons.Filled.WalletIcon, Modifier.weight(1f), actions.onNewExpense)
                    QuickAction("דבר עם העוזר", Icons.Filled.MicIcon, Modifier.weight(1f), actions.onAskAssistant)
                }
            }
        }
        item {
            Appear(shown, 0) {
                NextUpCard(digest.next, nextEvent, data, zone, actions)
            }
        }
        item {
            Appear(shown, 1) {
                SectionCard(title = "פגישות קרובות") {
                    if (meetings.isEmpty()) {
                        Text(
                            if (data.events == null) "אין פגישות באפליקציה בשבוע הקרוב. היומן לא מחובר, לכן פגישות מהיומן לא מוצגות."
                            else "אין פגישות בשבוע הקרוב.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    }
                    meetings.forEachIndexed { index, m ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        MeetingRow(m, data.now, zone, onClick = m.taskId?.let { id -> { actions.onOpenTask(id) } })
                    }
                }
            }
        }
        if (data.mailSuggestions != null && data.mailSuggestions > 0) {
            item {
                Appear(shown, 1) {
                    Card(Modifier.fillMaxWidth().clickable(onClick = actions.onOpenGmail)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.Filled.Email)
                            Text(
                                if (data.mailSuggestions == 1) "הודעה אחת ב-Gmail נראית כמו משהו לטפל בו"
                                else "${data.mailSuggestions} הודעות ב-Gmail נראות כמו משהו לטפל בו",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(start = 12.dp).weight(1f),
                            )
                            SourceTag(HomeSource.GMAIL)
                        }
                    }
                }
            }
        }
        if (upcoming.isNotEmpty()) {
            item {
                Appear(shown, 1) {
                    SectionCard(title = "תזכורות קרובות", action = "לכל המשימות" to actions.onOpenTasks) {
                        upcoming.forEachIndexed { index, task ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            TaskRow(task, data.now, zone, onToggle = { actions.onToggleTask(task, it) }, onClick = { actions.onOpenTask(task.id) })
                        }
                    }
                }
            }
        }
        if (data.budgetAlerts.isNotEmpty()) {
            item { Appear(shown, 2) { BudgetAlertCard(data.budgetAlerts, actions.onOpenBudget) } }
        }
        item { Appear(shown, 2) { ExpenseSummaryCard(data.expenses, today, actions) } }
        if (waitingDue > 0) {
            item {
                Appear(shown, 3) {
                    Card(Modifier.fillMaxWidth().clickable(onClick = actions.onOpenWaiting)) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconBadge(Icons.Filled.Notifications)
                            Text(
                                if (waitingDue == 1) "פריט אחד ממתין לבדיקה היום" else "$waitingDue פריטים ממתינים לבדיקה היום",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(start = 12.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Appear(shown: Boolean, order: Int, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(androidx.compose.animation.core.tween(260, delayMillis = order * 60)) +
            slideInVertically(androidx.compose.animation.core.tween(260, delayMillis = order * 60)) { it / 8 },
    ) { content() }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(icon, contentDescription = null)
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
internal fun IconBadge(icon: ImageVector) {
    Box(
        Modifier.size(36.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SectionCard(title: String, action: Pair<String, () -> Unit>? = null, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth().animateContentSize()) {
        Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (action != null) TextButton(onClick = action.second) { Text(action.first) }
            }
            content()
        }
    }
}

@Composable
private fun NextUpCard(next: TaskItem?, event: CalendarEvent?, data: DashboardData, zone: ZoneId, actions: DashboardActions) {
    SectionCard(title = "הבא בתור") {
        if (next != null) {
            TaskRow(next, data.now, zone, onToggle = { actions.onToggleTask(next, it) }, onClick = { actions.onOpenTask(next.id) })
        } else {
            Text(
                "אין משימות פתוחות עם מועד. אפשר להוסיף משימה או לבקש מהעוזר תזכורת.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (event != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Filled.DateRange)
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(event.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        HebrewFormat.relativeDay(event.start.atZone(zone).toLocalDate(), Instant.ofEpochMilli(data.now).atZone(zone).toLocalDate()) +
                            " · " + HebrewFormat.timeRange(event, zone),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SourceTag(HomeSource.CALENDAR)
            }
        }
    }
}

/** A small label that says where a line comes from: מקומי, יומן or Gmail. */
@Composable
internal fun SourceTag(source: HomeSource) {
    Text(
        source.label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
private fun MeetingRow(m: HomeMeeting, now: Long, zone: ZoneId, onClick: (() -> Unit)?) {
    val start = Instant.ofEpochMilli(m.start).atZone(zone)
    val time = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(Icons.Filled.DateRange)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(m.title, style = MaterialTheme.typography.titleSmall)
            Text(
                HebrewFormat.relativeDay(start.toLocalDate(), Instant.ofEpochMilli(now).atZone(zone).toLocalDate()) + " · " +
                    time.format(start) + (m.end?.let { "–" + time.format(Instant.ofEpochMilli(it).atZone(zone)) } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SourceTag(m.source)
    }
}

@Composable
private fun ExpenseSummaryCard(expenses: List<Expense>, today: LocalDate, actions: DashboardActions) {
    val month = YearMonth.from(today)
    val monthExpenses = remember(expenses, month) { ExpenseCalculations.inMonth(expenses, month) }
    val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val weekTotal = remember(expenses, weekStart) {
        ExpenseCalculations.total(
            expenses.filter { e -> runCatching { LocalDate.parse(e.date) }.getOrNull()?.let { it in weekStart..today } == true }
        )
    }
    val top = remember(monthExpenses) { ExpenseCalculations.totalsByCategory(monthExpenses).firstOrNull() }
    SectionCard(title = "ההוצאות שלך", action = "לכל ההוצאות" to actions.onOpenExpenses) {
        Row(Modifier.fillMaxWidth().padding(end = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Amount("השבוע", Money.format(weekTotal), Modifier.weight(1f))
            Amount("החודש", Money.format(ExpenseCalculations.total(monthExpenses)), Modifier.weight(1f))
        }
        Text(
            if (top != null) "הכי הרבה החודש: ${top.category} (${Money.format(top.totalAgorot)})" else "עדיין אין הוצאות החודש.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 8.dp),
        )
    }
}

@Composable
private fun Amount(label: String, value: String, modifier: Modifier) {
    Column(
        modifier
            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.medium)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
    }
}

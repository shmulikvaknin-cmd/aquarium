package com.expensetracker.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.agent.HebrewFormat
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.data.Expense
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.domain.Money
import com.expensetracker.app.planner.logic.DailyDigest
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.ui.TaskRow
import com.expensetracker.app.planner.ui.taskTag
import com.expensetracker.app.planner.ui.withoutTagInfo
import com.expensetracker.app.planner.waiting.WaitingItem
import com.expensetracker.app.planner.waiting.WaitingRules
import com.expensetracker.app.ui.components.MicIcon
import com.expensetracker.app.ui.components.WalletIcon
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import com.expensetracker.app.ui.components.BarChartIcon
import com.expensetracker.app.ui.theme.Accent
import com.expensetracker.app.ui.theme.Accents
import com.expensetracker.app.ui.theme.AmountTextStyle
import com.expensetracker.app.ui.theme.CircleCheck
import com.expensetracker.app.ui.theme.GlassCard
import com.expensetracker.app.ui.theme.GradientCard
import com.expensetracker.app.ui.theme.Gradients
import com.expensetracker.app.ui.theme.IconCircle
import com.expensetracker.app.ui.theme.KpiCard
import com.expensetracker.app.ui.theme.LinkPill
import com.expensetracker.app.ui.theme.TagBadge
import com.expensetracker.app.ui.theme.pressable
import com.expensetracker.app.ui.theme.CardDark
import com.expensetracker.app.ui.theme.EdgeDark
import com.expensetracker.app.ui.theme.LocalDarkTheme
import com.expensetracker.app.ui.theme.SolidIconCircle
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.produceState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription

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
    val onOpenOpen: () -> Unit = {},
    val onAddFromImage: () -> Unit = {},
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

/** Greeting by the day and hour: "שבת שלום" from Friday afternoon, "שבוע טוב" from Saturday evening to Sunday noon. */
internal fun greeting(day: DayOfWeek, hour: Int): String = when {
    day == DayOfWeek.FRIDAY && hour >= 12 -> "שבת שלום"
    day == DayOfWeek.SATURDAY && hour < 17 -> "שבת שלום"
    day == DayOfWeek.SATURDAY -> "שבוע טוב"
    day == DayOfWeek.SUNDAY && hour < 12 -> "שבוע טוב"
    else -> greeting(hour)
}

/** Colourful tags for a task: "חשוב" for high priority, then its category ("אישי", "בית", "עבודה" or its own name). */
internal fun taskTags(task: TaskItem): List<Pair<String, Accent>> = listOfNotNull(taskTag(task))

private fun HomeSource.accent(): Accent = when (this) {
    HomeSource.LOCAL -> Accents.local
    HomeSource.CALENDAR -> Accents.calendar
    HomeSource.GMAIL -> Accents.mail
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
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 24.dp + com.expensetracker.app.ui.theme.LocalDockInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("בית", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(
                            greeting(nowTime.dayOfWeek, nowTime.hour),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    LiveClock(zone)
                }
                val dark = LocalDarkTheme.current
                Text(
                    HebrewFormat.date(today),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (dark) Color(0xFFE2E8F0) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 4.dp)
                        .background(if (dark) Color(0x1AFFFFFF) else MaterialTheme.colorScheme.primary.copy(alpha = 0.10f), RoundedCornerShape(50))
                        .border(1.dp, if (dark) EdgeDark else Color.Transparent, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    DailyDigest.morningText(digest, data.now, zone),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (data.demo) {
                    TagBadge("מצב הדגמה פעיל", Accents.home, Modifier.padding(top = 6.dp))
                }
            }
        }
        item {
            // Bento: four quick actions, each in its own colour.
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("הוסף משימה", Icons.Filled.Add, Accents.work, Modifier.weight(1f), actions.onNewTask)
                    QuickAction("הוסף תזכורת", Icons.Filled.Notifications, Accents.calendar, Modifier.weight(1f), actions.onNewReminder)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("הוסף הוצאה", Icons.Filled.WalletIcon, Accents.home, Modifier.weight(1f), actions.onNewExpense)
                    QuickAction("דבר עם העוזר", Icons.Filled.MicIcon, Accents.magenta, Modifier.weight(1f), actions.onAskAssistant)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickAction("הוסף מתמונה", Icons.Filled.Add, Accents.calendar, Modifier.weight(1f), actions.onAddFromImage)
                }
            }
        }
        val needsMe = com.expensetracker.app.planner.open.OpenRules.needsMeCount(data.tasks)
        if (needsMe > 0) {
            item {
                GlassCard(onClick = actions.onOpenOpen) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconCircle(Icons.Filled.Notifications, Accents.important)
                        Text(
                            if (needsMe == 1) "מה פתוח: דבר אחד צריך אותך" else "מה פתוח: $needsMe דברים צריכים אותך",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(start = 12.dp).weight(1f),
                        )
                        LinkPill("לרשימה", actions.onOpenOpen)
                    }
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
                SectionCard(title = "פגישות קרובות", icon = Icons.Filled.DateRange, accent = Accents.calendar) {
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
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        MeetingRow(m, data.now, zone, onClick = m.taskId?.let { id -> { actions.onOpenTask(id) } })
                    }
                }
            }
        }
        if (data.mailSuggestions != null && data.mailSuggestions > 0) {
            item {
                Appear(shown, 1) {
                    GlassCard(onClick = actions.onOpenGmail) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconCircle(Icons.Filled.Email, Accents.mail)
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
                    SectionCard(
                        title = "תזכורות קרובות", icon = Icons.Filled.Notifications, accent = Accents.personal,
                        action = "לכל המשימות" to actions.onOpenTasks,
                    ) {
                        upcoming.forEachIndexed { index, task ->
                            if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                            TaskRow(
                                task, data.now, zone,
                                onToggle = { actions.onToggleTask(task, it) },
                                onClick = { actions.onOpenTask(task.id) },
                            )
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
                    GlassCard(onClick = actions.onOpenWaiting) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconCircle(Icons.Filled.Notifications, Accents.calendar)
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
    // Fade and rise with a plain graphics layer. It does not clip, so a card's soft shadow is drawn
    // whole; the old AnimatedVisibility wrapper cut it off and left a light band under the corners.
    val spec = androidx.compose.animation.core.tween<Float>(260, delayMillis = order * 60)
    val progress by androidx.compose.animation.core.animateFloatAsState(if (shown) 1f else 0f, spec, label = "appear")
    Box(
        Modifier.graphicsLayer {
            alpha = progress
            translationY = (1f - progress) * 24.dp.toPx()
            clip = false
        },
    ) { content() }
}

@Composable
private fun QuickAction(label: String, icon: ImageVector, accent: Accent, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier = modifier, onClick = onClick, contentPadding = 12.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SolidIconCircle(icon, accent, size = 38.dp)
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** A small round icon on a tint (used by the settings screen too). */
@Composable
internal fun IconBadge(icon: ImageVector) = IconCircle(icon, Accents.home, size = 36.dp)

@Composable
private fun SectionCard(
    title: String,
    icon: ImageVector? = null,
    accent: Accent = Accents.work,
    action: Pair<String, () -> Unit>? = null,
    content: @Composable () -> Unit,
) {
    GlassCard(Modifier.animateContentSize(), contentPadding = 14.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 4.dp)) {
            if (icon != null) {
                IconCircle(icon, accent, size = 32.dp)
                Spacer(Modifier.size(10.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            if (action != null) LinkPill(action.first, action.second)
        }
        content()
    }
}

@Composable
private fun NextUpCard(next: TaskItem?, event: CalendarEvent?, data: DashboardData, zone: ZoneId, actions: DashboardActions) {
    val today = Instant.ofEpochMilli(data.now).atZone(zone).toLocalDate()
    GradientCard(Gradients.hero, Modifier.animateContentSize(), onClick = next?.let { { actions.onOpenTask(it.id) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("הבא בתור", style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.9f), modifier = Modifier.weight(1f))
            // A glossy round icon: a lit circle with a soft highlight.
            Box(
                Modifier.size(48.dp)
                    .background(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.12f))), CircleShape),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Notifications, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp)) }
        }
        if (next != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircleCheck(next.done, { actions.onToggleTask(next, it) }, color = Color.White)
                Column(Modifier.weight(1f)) {
                    Text(next.title, style = MaterialTheme.typography.headlineSmall, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    val details = com.expensetracker.app.planner.logic.PlannerFormat.details(next.withoutTagInfo(), data.now, zone).removePrefix(" · ")
                    if (details.isNotBlank()) Text(details, style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.92f))
                }
            }
            val tags = taskTags(next)
            if (tags.isNotEmpty()) {
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { (t, _) -> HeroTag(t) }
                }
            }
        } else {
            Text(
                "אין משימות פתוחות עם מועד. אפשר להוסיף משימה או לבקש מהעוזר תזכורת.",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
        if (event != null) {
            Row(
                Modifier.padding(top = 12.dp).fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.DateRange, contentDescription = null, tint = Color.White)
                Column(Modifier.padding(start = 10.dp).weight(1f)) {
                    Text(event.title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                    Text(
                        HebrewFormat.relativeDay(event.start.atZone(zone).toLocalDate(), today) + " · " + HebrewFormat.timeRange(event, zone),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.9f),
                    )
                }
                HeroTag(HomeSource.CALENDAR.label)
            }
        }
    }
}

@Composable
private fun HeroTag(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelSmall,
        color = Color.White,
        modifier = Modifier.background(Color.White.copy(alpha = 0.22f), RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
    )
}

/** A small label that says where a line comes from: מקומי, יומן or Gmail, each in its own colour. */
@Composable
internal fun SourceTag(source: HomeSource) = TagBadge(source.label, source.accent())

@Composable
private fun MeetingRow(m: HomeMeeting, now: Long, zone: ZoneId, onClick: (() -> Unit)?) {
    val start = Instant.ofEpochMilli(m.start).atZone(zone)
    val time = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
    Row(
        Modifier.fillMaxWidth().pressable(onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The start time in a coloured block, like a calendar.
        Column(
            Modifier.background(m.source.accent().color().copy(alpha = 0.12f), RoundedCornerShape(14.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(time.format(start), style = AmountTextStyle.copy(fontSize = 15.sp), color = m.source.accent().color())
        }
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(m.title, style = MaterialTheme.typography.titleSmall)
            Text(
                HebrewFormat.relativeDay(start.toLocalDate(), Instant.ofEpochMilli(now).atZone(zone).toLocalDate()) + " · " +
                    time.format(start) + (m.end?.let { "–" + time.format(Instant.ofEpochMilli(it).atZone(zone)) } ?: ""),
                style = MaterialTheme.typography.bodySmall,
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
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("ההוצאות שלך", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            LinkPill("לכל ההוצאות", actions.onOpenExpenses)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            KpiCard("השבוע", Money.format(weekTotal), null, Gradients.emerald, Icons.Filled.BarChartIcon, Modifier.weight(1f))
            KpiCard("החודש", Money.format(ExpenseCalculations.total(monthExpenses)), null, Gradients.sapphire, Icons.Filled.WalletIcon, Modifier.weight(1f))
        }
        Text(
            if (top != null) "הכי הרבה החודש: ${top.category} (${Money.format(top.totalAgorot)})" else "עדיין אין הוצאות החודש.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The time now, ticking every second. It reads only the phone's clock: nothing is stored or sent.
 * It wakes once a second only while the home screen is shown.
 */
@Composable
private fun LiveClock(zone: ZoneId) {
    val millis by produceState(System.currentTimeMillis()) {
        while (true) {
            kotlinx.coroutines.delay(1_000L - System.currentTimeMillis() % 1_000L)
            value = System.currentTimeMillis()
        }
    }
    val time = Instant.ofEpochMilli(millis).atZone(zone)
    val dark = LocalDarkTheme.current
    val shape = RoundedCornerShape(18.dp)
    Column(
        Modifier
            .clip(shape)
            .background(if (dark) CardDark else Color(0xC7FFFFFF))
            .border(1.dp, if (dark) EdgeDark else Color(0x3364748B), shape)
            .semantics(mergeDescendants = true) { contentDescription = "השעה עכשיו %02d:%02d".format(time.hour, time.minute) }
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Digits read left to right even in Hebrew, so 09:05 never shows as 05:09.
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalLayoutDirection provides androidx.compose.ui.unit.LayoutDirection.Ltr,
        ) { Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "%02d:%02d".format(time.hour, time.minute),
                style = MaterialTheme.typography.headlineSmall.merge(AmountTextStyle),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                ":%02d".format(time.second),
                style = MaterialTheme.typography.titleSmall.merge(AmountTextStyle),
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.padding(bottom = 3.dp),
            )
        } }
    }
}

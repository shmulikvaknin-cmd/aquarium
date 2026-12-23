package com.expensetracker.app.assistant.ui

import com.expensetracker.app.ui.components.SparkleIcon
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.expensetracker.app.planner.logic.DayMode
import com.expensetracker.app.planner.ui.DayModeChips
import com.expensetracker.app.planner.ui.DayModeContent
import com.expensetracker.app.planner.ui.EveningReviewContent
import com.expensetracker.app.planner.ui.MorningDigestCard
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.agent.DailyBrief
import com.expensetracker.app.assistant.agent.HebrewFormat
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import com.expensetracker.app.planner.ui.CommandArea
import com.expensetracker.app.planner.ui.ListsTab
import com.expensetracker.app.planner.ui.PlannerUiState
import com.expensetracker.app.planner.ui.ReminderAccessBanner
import com.expensetracker.app.planner.ui.TasksTab
import com.expensetracker.app.planner.ui.TodayTasksCard
import kotlinx.coroutines.delay
import java.time.ZoneId

/** Test tag of the scrolling list in the "היום" tab. */
const val TODAY_LIST_TAG = "assistant_today_list"

/** The assistant's three tabs. The command box at the bottom works from all of them. */
enum class HubTab(val label: String) { TODAY("היום"), OPEN("מה פתוח"), TASKS("משימות"), LISTS("רשימות"), WAITING("ממתין") }

/** Callbacks of the assistant hub, grouped so the screen's signature stays readable. */
class HubActions(
    val onLoad: () -> Unit,
    val onTick: () -> Unit,
    val onRefresh: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onEnableDemo: () -> Unit,
    val onApprovePermission: () -> Unit,
    val onSubmit: (String) -> Unit,
    val onChoose: (com.expensetracker.app.planner.command.ClarifyOption) -> Unit,
    val onConfirm: () -> Unit,
    val onCancelPending: () -> Unit,
    val onEditPending: () -> Unit,
    val onRemovePendingItem: (Int) -> Unit,
    val onClearChat: () -> Unit,
    val onToggleTask: (com.expensetracker.app.planner.model.TaskItem, Boolean) -> Unit,
    val onOpenTask: (Long?) -> Unit,
    val onOpenList: (Long) -> Unit,
    val onAddList: (String) -> Unit,
    val onRenameList: (Long, String) -> Unit,
    val onDeleteList: (com.expensetracker.app.planner.model.PersonalList) -> Unit,
    val onFixNotifications: () -> Unit,
    val onFixExactAlarms: () -> Unit,
    /** A card from the expense tracker (budgets at 80% or more), drawn by the app shell. Null: nothing to show. */
    val financeAlert: (@androidx.compose.runtime.Composable () -> Unit)? = null,
    val onAddWaiting: (String, String, Long?) -> Unit = { _, _, _ -> },
    val onWaitingDone: (com.expensetracker.app.planner.waiting.WaitingItem, Boolean) -> Unit = { _, _ -> },
    val onSetWaitingCheck: (com.expensetracker.app.planner.waiting.WaitingItem, Long?) -> Unit = { _, _ -> },
    val onDeleteWaiting: (com.expensetracker.app.planner.waiting.WaitingItem) -> Unit = {},
    val onWaitingReminder: (com.expensetracker.app.planner.waiting.WaitingItem) -> Unit = {},
    val onOpenGmail: () -> Unit = {},
    /** Opens the phone's speech-recognition screen; the text comes back as a command. */
    val onVoice: () -> Unit = {},
    /** Quick prompts: open the new-expense screen, or a new task already marked important. */
    val onNewExpense: () -> Unit = {},
    val onNewUrgentTask: () -> Unit = {},
    val onAddOpen: (com.expensetracker.app.planner.open.OpenDraft) -> Unit = {},
    val onEditOpen: (com.expensetracker.app.planner.open.OpenEntry, com.expensetracker.app.planner.open.OpenDraft) -> Unit = { _, _ -> },
    val onMoveOpen: (com.expensetracker.app.planner.open.OpenEntry, com.expensetracker.app.planner.open.OpenGroup) -> Unit = { _, _ -> },
    val onAcknowledgeTask: (com.expensetracker.app.planner.model.TaskItem) -> Unit = {},
)

@Composable
fun AssistantScreen(
    state: AssistantUiState,
    planner: PlannerUiState,
    tab: HubTab,
    onTabChange: (HubTab) -> Unit,
    actions: HubActions,
) {
    LaunchedEffect(Unit) {
        actions.onLoad()
        while (true) {
            delay(60_000)
            actions.onTick()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab.ordinal) {
            HubTab.entries.forEach { t ->
                Tab(selected = tab == t, onClick = { onTabChange(t) }, text = { Text(t.label) })
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when (tab) {
                HubTab.TODAY -> TodayTab(state, planner, actions, onShowTasks = { onTabChange(HubTab.TASKS) }, onShowWaiting = { onTabChange(HubTab.WAITING) })
                HubTab.OPEN -> com.expensetracker.app.planner.ui.OpenTab(planner, actions)
                HubTab.TASKS -> TasksTab(planner, actions)
                HubTab.LISTS -> ListsTab(planner, actions)
                HubTab.WAITING -> com.expensetracker.app.planner.ui.WaitingTab(planner, actions)
            }
        }
        CommandArea(planner, actions)
    }
}

@Composable
private fun TodayTab(
    state: AssistantUiState,
    planner: PlannerUiState,
    actions: HubActions,
    onShowTasks: () -> Unit,
    onShowWaiting: () -> Unit = {},
) {
    val zone = remember { ZoneId.systemDefault() }
    val listState = rememberLazyListState()
    val brief = state.brief
    var mode by rememberSaveable { mutableStateOf(DayMode.ALL) }

    // Scroll to the newest answer.
    LaunchedEffect(planner.chat.size) {
        if (planner.chat.isNotEmpty()) listState.animateScrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag(TODAY_LIST_TAG),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (planner.demo || CalendarSource.DEMO in state.sources) {
            item { DemoBanner() }
        }
        item { ReminderAccessBanner(planner, actions) }
        item { DayModeChips(mode) { mode = it } }

        if (mode == DayMode.WORK || mode == DayMode.ERRANDS) {
            item { DayModeContent(mode, planner, actions) }
            if (mode == DayMode.WORK && state.status == AssistantStatus.READY && brief != null) item { TodayCard(brief.today, zone) }
        } else if (mode == DayMode.CLOSING) {
            item { EveningReviewContent(planner, actions) }
        } else {
        item { MorningDigestCard(planner, if (state.status == AssistantStatus.READY) brief?.today?.size else null) }
        item { com.expensetracker.app.planner.ui.WaitingDueCard(planner) { onShowWaiting() } }
        item {
            val needsMe = com.expensetracker.app.planner.open.OpenRules.needsMeCount(planner.tasks)
            if (needsMe > 0) {
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("מה פתוח: $needsMe דברים צריכים אותך", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
        actions.financeAlert?.let { card -> item { card() } }
        when (state.status) {
            AssistantStatus.LOADING -> item {
                com.expensetracker.app.ui.theme.ThinkingIndicator("טוען אירועים…")
            }
            AssistantStatus.NOT_CONNECTED -> item {
                StatusCard(
                    title = "עדיין לא חובר יומן",
                    text = "כדי לקבל תקציר יומי, חבר חשבון Google או Microsoft (Outlook) בהגדרות. " +
                        "האפליקציה תבקש הרשאה לקריאת אירועים בלבד. אפשר גם לנסות את העוזר עם נתוני הדגמה.",
                ) {
                    Button(onClick = actions.onOpenSettings) { Text("להגדרות ולחיבור חשבון") }
                    OutlinedButton(onClick = actions.onEnableDemo) { Text("נסה עם נתוני הדגמה") }
                }
            }
            AssistantStatus.NEEDS_PERMISSION -> item {
                val provider = if (state.permissionNeeded?.source == CalendarSource.MICROSOFT) "Microsoft" else "Google"
                StatusCard(
                    title = "נדרש אישור גישה ליומן",
                    text = "$provider צריך את אישורך כדי שהאפליקציה תוכל לקרוא את אירועי היומן. ייתכן שהגישה בוטלה או שפג תוקפה.",
                ) {
                    Button(onClick = actions.onApprovePermission, enabled = !state.accountBusy) { Text("אישור גישה") }
                    OutlinedButton(onClick = actions.onOpenSettings) { Text("להגדרות") }
                }
            }
            AssistantStatus.OFFLINE -> item {
                StatusCard(
                    title = "אין חיבור לאינטרנט",
                    text = "כדי לקרוא את היומן צריך חיבור לרשת. המשימות והרשימות עובדות גם בלי אינטרנט.",
                ) {
                    Button(onClick = actions.onRefresh) { Text("נסה שוב") }
                    OutlinedButton(onClick = actions.onEnableDemo) { Text("נסה עם נתוני הדגמה") }
                }
            }
            AssistantStatus.ERROR -> item {
                StatusCard(title = "לא הצלחתי לקרוא את היומן", text = state.errorMessage ?: "אירעה שגיאה.") {
                    Button(onClick = actions.onRefresh) { Text("נסה שוב") }
                    OutlinedButton(onClick = actions.onOpenSettings) { Text("להגדרות") }
                }
            }
            AssistantStatus.READY -> {
                if (state.problems.isNotEmpty()) item { ProblemsCard(state, actions.onApprovePermission) }
                if (brief != null) item { BriefCard(brief, state, actions.onRefresh) }
            }
        }
        // Order: the calendar summary, today's tasks, then today's events.
        item { TodayTasksCard(planner, actions, onShowTasks) }
        item { OutlinedButton(onClick = actions.onOpenGmail) { Text("Gmail: הודעות והצעות למשימות") } }
        if (state.status == AssistantStatus.READY && brief != null) {
            item { TodayCard(brief.today, zone) }
        }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("שאל את העוזר", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (planner.chat.isNotEmpty()) TextButton(onClick = actions.onClearChat) { Text("ניקוי השיחה") }
            }
        }
        if (planner.chat.isEmpty()) {
            item {
                Text(
                    "הפקודות והשאלות מעובדות בטלפון, בלי לשלוח אותן לשירות AI. " +
                        "לפני שמירה של תזכורת או פריט ברשימה תוצג לך הבקשה לאישור.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(planner.chat) { entry -> ChatBubble(entry) }
    }
}

@Composable
private fun StatusCard(title: String, text: String, buttons: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            buttons()
        }
    }
}

@Composable
internal fun DemoBanner() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "מצב הדגמה: האירועים, המשימות והרשימות כאן לדוגמה בלבד ואינם נשמרים. אפשר לכבות אותו בהגדרות.",
            modifier = Modifier.padding(12.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** One calendar could not be read while another could. */
@Composable
private fun ProblemsCard(state: AssistantUiState, onApprovePermission: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(12.dp)) {
            Text("חלק מהיומנים לא נקראו:", style = MaterialTheme.typography.titleSmall)
            state.problems.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
            if (state.permissionNeeded != null) {
                TextButton(onClick = onApprovePermission, enabled = !state.accountBusy) { Text("אישור גישה מחדש") }
            }
        }
    }
}

@Composable
private fun BriefCard(brief: DailyBrief, state: AssistantUiState, onRefresh: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(brief.greeting, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(brief.dateText, style = MaterialTheme.typography.titleSmall)
                }
                IconButton(onClick = onRefresh) { Icon(Icons.Filled.Refresh, contentDescription = "רענון") }
            }
            Spacer(Modifier.height(12.dp))
            Text(brief.headline, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(4.dp))
            Text(
                brief.nextText?.let { "הפגישה הבאה: $it" } ?: "אין פגישות נוספות בימים הקרובים.",
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                when (brief.tomorrowCount) {
                    0 -> "מחר אין אירועים."
                    else -> "מחר: ${HebrewFormat.eventCount(brief.tomorrowCount)}."
                },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (state.sources.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("מקור: " + state.sources.joinToString(" + ") { it.label }, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun TodayCard(events: List<CalendarEvent>, zone: ZoneId) {
    Text("היום ביומן", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    Card(Modifier.fillMaxWidth()) {
        if (events.isEmpty()) {
            Text(
                "אין אירועים היום.",
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Column {
                events.forEachIndexed { index, event ->
                    if (index > 0) HorizontalDivider()
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(event.displayTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            listOfNotNull(HebrewFormat.timeRange(event, zone), event.location?.takeIf { it.isNotBlank() })
                                .joinToString(" · "),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChatBubble(entry: ChatEntry) {
    // RTL: Start is the right side. The user's messages sit on the right, the assistant's on the left.
    val dark = com.expensetracker.app.ui.theme.LocalDarkTheme.current
    Box(Modifier.fillMaxWidth(), contentAlignment = if (entry.fromUser) Alignment.CenterStart else Alignment.CenterEnd) {
        if (entry.fromUser) {
            // The user's message: a gradient bubble with white text.
            Text(
                entry.text,
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .background(com.expensetracker.app.ui.theme.Gradients.tab, RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp))
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                color = androidx.compose.ui.graphics.Color.White,
                style = MaterialTheme.typography.bodyLarge,
            )
        } else {
            // The assistant's answer: frosted glass with a glowing assistant mark.
            val shape = RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp)
            Row(
                Modifier.widthIn(max = 340.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    entry.text,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .background(
                            if (dark) androidx.compose.ui.graphics.Color(0x1FFFFFFF) else androidx.compose.ui.graphics.Color(0xD9FFFFFF),
                            shape,
                        )
                        .border(1.dp, if (dark) androidx.compose.ui.graphics.Color(0x26FFFFFF) else androidx.compose.ui.graphics.Color(0xFFFFFFFF), shape)
                        .padding(horizontal = 16.dp, vertical = 11.dp),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Box(
                    Modifier.size(30.dp)
                        .shadow(10.dp, CircleShape, ambientColor = androidx.compose.ui.graphics.Color(0xAA9333EA), spotColor = androidx.compose.ui.graphics.Color(0xAA9333EA))
                        .background(com.expensetracker.app.ui.theme.Gradients.assistant, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.SparkleIcon, contentDescription = "העוזר", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}


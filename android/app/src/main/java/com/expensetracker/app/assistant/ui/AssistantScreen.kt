package com.expensetracker.app.assistant.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.agent.DailyBrief
import com.expensetracker.app.assistant.agent.HebrewFormat
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import kotlinx.coroutines.delay
import java.time.ZoneId

private val SUGGESTIONS = listOf("מה יש לי היום?", "מתי הפגישה הבאה?", "מה יש לי מחר?", "מה יש לי השבוע?", "מה יש לי עכשיו?")

@Composable
fun AssistantScreen(
    state: AssistantUiState,
    onLoad: () -> Unit,
    onTick: () -> Unit,
    onRefresh: () -> Unit,
    onAsk: (String) -> Unit,
    onClearChat: () -> Unit,
    onOpenSettings: () -> Unit,
    onEnableDemo: () -> Unit,
    onApprovePermission: () -> Unit,
) {
    LaunchedEffect(Unit) {
        onLoad()
        while (true) {
            delay(60_000)
            onTick()
        }
    }

    when (state.status) {
        AssistantStatus.LOADING -> CenteredMessage {
            CircularProgressIndicator()
            Spacer(Modifier.height(16.dp))
            Text("טוען אירועים…")
        }
        AssistantStatus.NOT_CONNECTED -> CenteredMessage {
            StatusTitle("עדיין לא חובר יומן")
            StatusText(
                "כדי לקבל תקציר יומי, חבר חשבון Google או Microsoft (Outlook) בהגדרות. " +
                    "האפליקציה תבקש הרשאה לקריאת אירועים בלבד.\n\nאפשר גם לנסות את העוזר עם נתוני הדגמה."
            )
            Button(onClick = onOpenSettings) { Text("להגדרות ולחיבור חשבון") }
            OutlinedButton(onClick = onEnableDemo) { Text("נסה עם נתוני הדגמה") }
        }
        AssistantStatus.NEEDS_PERMISSION -> CenteredMessage {
            StatusTitle("נדרש אישור גישה ליומן")
            val provider = if (state.permissionNeeded?.source == CalendarSource.MICROSOFT) "Microsoft" else "Google"
            StatusText("$provider צריך את אישורך כדי שהאפליקציה תוכל לקרוא את אירועי היומן. ייתכן שהגישה בוטלה או שפג תוקפה.")
            Button(onClick = onApprovePermission, enabled = !state.accountBusy) { Text("אישור גישה") }
            OutlinedButton(onClick = onOpenSettings) { Text("להגדרות") }
        }
        AssistantStatus.OFFLINE -> CenteredMessage {
            StatusTitle("אין חיבור לאינטרנט")
            StatusText("כדי לקרוא את היומן צריך חיבור לרשת. התחבר ל-Wi-Fi או לנתונים סלולריים ונסה שוב.")
            Button(onClick = onRefresh) { Text("נסה שוב") }
            OutlinedButton(onClick = onEnableDemo) { Text("נסה עם נתוני הדגמה") }
        }
        AssistantStatus.ERROR -> CenteredMessage {
            StatusTitle("לא הצלחתי לקרוא את היומן")
            StatusText(state.errorMessage ?: "אירעה שגיאה.")
            Button(onClick = onRefresh) { Text("נסה שוב") }
            OutlinedButton(onClick = onOpenSettings) { Text("להגדרות") }
        }
        AssistantStatus.READY -> ReadyContent(state, onRefresh, onAsk, onClearChat, onApprovePermission)
    }
}

@Composable
private fun ReadyContent(
    state: AssistantUiState,
    onRefresh: () -> Unit,
    onAsk: (String) -> Unit,
    onClearChat: () -> Unit,
    onApprovePermission: () -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    var question by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val brief = state.brief

    // Scroll to the newest answer.
    LaunchedEffect(state.chat.size) {
        if (state.chat.isNotEmpty()) listState.animateScrollToItem(listState.layoutInfo.totalItemsCount.coerceAtLeast(1) - 1)
    }

    fun send(text: String) {
        onAsk(text)
        question = ""
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (CalendarSource.DEMO in state.sources) {
                item { DemoBanner() }
            }
            if (state.problems.isNotEmpty()) {
                item { ProblemsCard(state, onApprovePermission) }
            }
            if (brief != null) {
                item { BriefCard(brief, state, onRefresh) }
                item { TodayCard(brief.today, zone) }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("שאל את העוזר", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (state.chat.isNotEmpty()) TextButton(onClick = onClearChat) { Text("ניקוי השיחה") }
                }
            }
            if (state.chat.isEmpty()) {
                item {
                    Text(
                        "התשובות מחושבות בטלפון מתוך האירועים שנקראו, בלי לשלוח אותם לשירות AI.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(state.chat) { entry -> ChatBubble(entry) }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(SUGGESTIONS) { s -> SuggestionChip(onClick = { send(s) }, label = { Text(s) }) }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = question,
                onValueChange = { question = it },
                modifier = Modifier.weight(1f),
                label = { Text("שאלה על היומן") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { send(question) }),
            )
            IconButton(onClick = { send(question) }, enabled = question.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "שליחת שאלה")
            }
        }
    }
}

@Composable
private fun DemoBanner() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            "מצב הדגמה: האירועים כאן לדוגמה בלבד ואינם מהיומן שלך. אפשר לכבות אותו בהגדרות.",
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
private fun ChatBubble(entry: ChatEntry) {
    // RTL: Start is the right side. The user's messages sit on the right, the assistant's on the left.
    Box(Modifier.fillMaxWidth(), contentAlignment = if (entry.fromUser) Alignment.CenterStart else Alignment.CenterEnd) {
        Text(
            entry.text,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .background(
                    if (entry.fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            color = if (entry.fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun CenteredMessage(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) { content() }
}

@Composable
private fun StatusTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
}

@Composable
private fun StatusText(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

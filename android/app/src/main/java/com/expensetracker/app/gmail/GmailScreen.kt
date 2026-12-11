package com.expensetracker.app.gmail

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.expensetracker.app.planner.logic.PlannerFormat
import java.time.ZoneId
import java.time.format.DateTimeFormatter

const val GMAIL_LIST_TAG = "gmail_list"

/** What the Gmail screen can ask for. Every change in Gmail goes through the confirmation screen. */
class GmailActions(
    val onEnter: () -> Unit,
    val onScan: () -> Unit,
    val onConfirmConnect: () -> Unit,
    val onCancelConnect: () -> Unit,
    val onSearchChange: (String) -> Unit,
    val onSearch: () -> Unit,
    val onClearSearch: () -> Unit,
    val onTab: (MailTab) -> Unit,
    val onOpen: (MailMessage) -> Unit,
    val onCloseMessage: () -> Unit,
    val onCreateTask: (MailSuggestion) -> Unit,
    val suggestionFor: (MailMessage) -> MailSuggestion,
    val onDismiss: (MailSuggestion) -> Unit,
    val onCompose: () -> Unit,
    val onReply: (MailMessage) -> Unit,
    val onEditDraft: (MailDraft) -> Unit,
    val onCancelDraft: () -> Unit,
    val onReviewDraft: () -> Unit,
    val onToggleSelected: (String) -> Unit,
    val onClearSelection: () -> Unit,
    val onReviewTrash: (List<MailMessage>) -> Unit,
    val onReviewTrashSelected: () -> Unit,
    val onApprove: () -> Unit,
    val onCancelConfirm: () -> Unit,
    val onDismissResult: () -> Unit,
    val onDisconnect: () -> Unit,
)

@Composable
fun GmailScreen(state: GmailUiState, now: Long, actions: GmailActions) {
    LaunchedEffect(Unit) { actions.onEnter() }
    if (state.explainConnect) ConnectExplanation(actions)
    val confirm = state.confirm
    val draft = state.draft
    val opened = state.opened
    when {
        confirm != null -> {
            BackHandler(enabled = !state.busy) { actions.onCancelConfirm() }
            ConfirmView(confirm, state.busy, state.demo, actions)
        }
        draft != null -> {
            BackHandler { actions.onCancelDraft() }
            ComposeView(draft, state.account, state.draftError, state.demo, actions)
        }
        opened != null -> {
            BackHandler { actions.onCloseMessage() }
            MessageView(opened, state, actions)
        }
        else -> MailList(state, now, actions)
    }
}

@Composable
private fun ConnectExplanation(actions: GmailActions) {
    AlertDialog(
        onDismissRequest = actions.onCancelConnect,
        title = { Text("חיבור Gmail – מה ההרשאה מאפשרת") },
        text = {
            Text(
                "Google יבקש ממך לאשר את ההרשאה gmail.readonly. היא מאפשרת לאפליקציה לקרוא את כל ההודעות בחשבון Gmail שלך " +
                    "(לא לשלוח, לא לשנות ולא למחוק).\n\n" +
                    "מה האפליקציה עושה בפועל: מציגה את השולח, הנושא, התאריך והתקציר של הודעות מהשבוע האחרון בתיבת הדואר הנכנס, " +
                    "או לפי חיפוש שלך. את תוכן ההודעה היא קוראת רק כשאתה פותח אותה. שום דבר לא נשמר בטלפון ולא נשלח לשום שירות, גם לא ל-AI.\n\n" +
                    "שליחה והעברה לאשפה דורשות הרשאות נפרדות. Google יבקש אותן רק בפעם הראשונה שתבחר בפעולה כזו, ואחרי מסך אישור.\n\n" +
                    "אפשר לנתק בכל רגע בכפתור \"ניתוק Gmail\". הסיסמה מוקלדת רק במסך של Google."
            )
        },
        confirmButton = { Button(onClick = actions.onConfirmConnect) { Text("המשך לחיבור") } },
        dismissButton = { TextButton(onClick = actions.onCancelConnect) { Text("ביטול") } },
    )
}

@Composable
private fun DemoBanner() {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
        Text(
            "נתוני דוגמה: מצב הדגמה פעיל. ההודעות כאן מומצאות, שום חשבון לא נקרא, ושום הודעה לא נשלחת או מועברת לאשפה באמת.",
            Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun ResultCard(state: GmailUiState, actions: GmailActions) {
    val text = state.result ?: return
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (state.resultOk) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Row(Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text((if (state.resultOk) "✓ " else "✗ ") + text, Modifier.weight(1f))
            TextButton(onClick = actions.onDismissResult) { Text("סגירה") }
        }
    }
}

@Composable
private fun MailList(state: GmailUiState, now: Long, actions: GmailActions) {
    val zone = remember { ZoneId.systemDefault() }
    LazyColumn(
        Modifier.fillMaxSize().testTag(GMAIL_LIST_TAG),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.demo) item { DemoBanner() }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("חיבור Gmail", style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            state.demo -> "חשבון דוגמה: ${GmailRepository.DEMO_ACCOUNT}"
                            state.connected -> "מחובר: ${state.account ?: "חשבון Google"}"
                            else -> "לא מחובר. לפני החיבור יוסבר מה ההרשאה מאפשרת."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        "קריאה בלבד עד שתבחר לשלוח או להעביר לאשפה. כל שליחה וכל העברה לאשפה מוצגות לך במלואן ומחכות ללחיצה שלך. " +
                            "ההודעות לא נשמרות בטלפון ולא נשלחות לשום שירות AI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = actions.onScan, enabled = !state.busy) {
                            Text(
                                when {
                                    !state.connected && !state.demo -> "חיבור Gmail"
                                    state.scanned -> "רענון"
                                    else -> "הצגת ההודעות"
                                }
                            )
                        }
                        if ((state.connected || state.demo) && state.scanned) {
                            OutlinedButton(onClick = actions.onCompose, enabled = !state.busy) { Text("הודעה חדשה") }
                        }
                        if (state.busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                    if (state.connected && !state.demo) {
                        TextButton(onClick = actions.onDisconnect, enabled = !state.busy) { Text("ניתוק Gmail וביטול הגישה") }
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    state.info?.let { Text(it) }
                }
            }
        }
        if (state.result != null) item { ResultCard(state, actions) }
        if (state.scanned) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.search,
                        onValueChange = actions.onSearchChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("חיפוש ב-Gmail") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { actions.onSearch() }),
                    )
                    Button(onClick = actions.onSearch, enabled = !state.busy) { Text("חיפוש") }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MailTab.entries.forEach { tab ->
                        val count = if (tab == MailTab.INBOX) state.messages.size else state.suggestions.size
                        FilterChip(selected = state.tab == tab, onClick = { actions.onTab(tab) }, label = { Text("${tab.label} ($count)") })
                    }
                }
            }
            if (state.shownSearch.isNotEmpty()) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("תוצאות עבור \"${state.shownSearch}\"", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        TextButton(onClick = actions.onClearSearch) { Text("ניקוי החיפוש") }
                    }
                }
            }
        }
        if (state.tab == MailTab.INBOX) {
            if (state.selected.isNotEmpty()) {
                item {
                    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("נבחרו ${state.selected.size}", Modifier.weight(1f))
                            TextButton(onClick = actions.onClearSelection) { Text("ביטול הבחירה") }
                            TextButton(onClick = actions.onReviewTrashSelected) { Text("העברה לאשפה…") }
                        }
                    }
                }
            }
            if (state.scanned && state.messages.isEmpty()) {
                item { Text("אין הודעות להצגה.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
            }
            items(state.messages, key = { it.id }) { m ->
                MessageRow(m, selected = m.id in state.selected, demo = state.demo, zone = zone, actions = actions)
            }
        } else {
            if (state.suggestions.isEmpty()) {
                item { Text("לא נמצאו הודעות שנראות כמו משהו לטפל בו.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
            } else {
                item {
                    Text(
                        "הזיהוי נעשה בטלפון לפי מילים ותאריכים, בלי AI, ועלול לטעות. משימה נשמרת רק אחרי שתלחץ \"שמירה\" במסך העריכה.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(state.suggestions, key = { "s-" + it.message.id }) { s -> SuggestionCard(s, now, zone, state.demo, actions) }
        }
    }
}

private val rowDate = DateTimeFormatter.ofPattern("d/M HH:mm")

@Composable
private fun MessageRow(m: MailMessage, selected: Boolean, demo: Boolean, zone: ZoneId, actions: GmailActions) {
    Card(Modifier.fillMaxWidth().clickable { actions.onOpen(m) }) {
        Row(Modifier.padding(start = 4.dp, end = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = selected, onCheckedChange = { actions.onToggleSelected(m.id) })
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.from, Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    Text(rowDate.format(m.date.atZone(zone)), style = MaterialTheme.typography.labelSmall)
                }
                Text(m.subject, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(m.snippet, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                Text(if (demo) "מקור: נתוני דוגמה" else "מקור: Gmail", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun SuggestionCard(s: MailSuggestion, now: Long, zone: ZoneId, demo: Boolean, actions: GmailActions) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(s.message.subject, style = MaterialTheme.typography.titleMedium)
            Text("מאת ${s.message.from} · מקור: ${if (demo) "נתוני דוגמה" else "Gmail"}", style = MaterialTheme.typography.labelMedium)
            Text(s.message.snippet, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
            Text("למה: " + s.reasons.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(4.dp))
            Text(
                "הצעה: ${s.title}" + (s.dueAt?.let { " · ${PlannerFormat.due(it, now, zone)}" } ?: ""),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row {
                TextButton(onClick = { actions.onCreateTask(s) }) { Text("יצירת משימה") }
                TextButton(onClick = { actions.onDismiss(s) }) { Text("התעלמות") }
            }
        }
    }
}

@Composable
private fun MessageView(opened: OpenedMail, state: GmailUiState, actions: GmailActions) {
    val m = opened.message
    val zone = remember { ZoneId.systemDefault() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.demo) item { DemoBanner() }
        if (state.result != null) item { ResultCard(state, actions) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(m.subject, style = MaterialTheme.typography.titleLarge)
                Text("מאת: ${m.from}" + (if (m.fromAddress.isNotBlank() && m.fromAddress != m.from) " <${m.fromAddress}>" else ""))
                Text(DateTimeFormatter.ofPattern("d/M/yyyy HH:mm").format(m.date.atZone(zone)), style = MaterialTheme.typography.labelMedium)
                Text(if (state.demo) "מקור: נתוני דוגמה" else "מקור: Gmail", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { actions.onCreateTask(actions.suggestionFor(m)) }) { Text("הצע משימה") }
                OutlinedButton(onClick = { actions.onReply(m) }) { Text("השב") }
                OutlinedButton(onClick = { actions.onReviewTrash(listOf(m)) }) { Text("לאשפה…") }
            }
        }
        item { HorizontalDivider() }
        item {
            when {
                opened.loading -> CircularProgressIndicator(Modifier.size(28.dp))
                opened.error != null -> Text(opened.error, color = MaterialTheme.colorScheme.error)
                else -> SelectionContainer { Text(opened.body.orEmpty(), style = MaterialTheme.typography.bodyLarge) }
            }
        }
        item { TextButton(onClick = actions.onCloseMessage) { Text("חזרה לרשימה") } }
    }
}

@Composable
private fun ComposeView(draft: MailDraft, account: String?, error: String?, demo: Boolean, actions: GmailActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (demo) item { DemoBanner() }
        item { Text(if (draft.threadId.isNotBlank() || draft.inReplyTo.isNotBlank()) "תשובה" else "הודעה חדשה", style = MaterialTheme.typography.titleLarge) }
        item { Text("מאת: ${account ?: "(לא ידוע)"}", style = MaterialTheme.typography.bodyMedium) }
        item {
            OutlinedTextField(
                value = draft.to, onValueChange = { actions.onEditDraft(draft.copy(to = it)) },
                label = { Text("אל (כתובת אחת)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            )
        }
        item {
            OutlinedTextField(
                value = draft.subject, onValueChange = { actions.onEditDraft(draft.copy(subject = it)) },
                label = { Text("נושא") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            )
        }
        item {
            OutlinedTextField(
                value = draft.body, onValueChange = { actions.onEditDraft(draft.copy(body = it)) },
                label = { Text("תוכן ההודעה") }, modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp),
            )
        }
        error?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
        item {
            Text(
                "ההודעה לא תישלח עכשיו. במסך הבא יוצגו הנמען, הנושא והתוכן המלא, והיא תישלח רק אם תלחץ \"אשר ושלח\".",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = actions.onReviewDraft) { Text("המשך לאישור") }
                OutlinedButton(onClick = actions.onCancelDraft) { Text("ביטול") }
            }
        }
    }
}

@Composable
private fun ConfirmView(confirm: MailConfirm, busy: Boolean, demo: Boolean, actions: GmailActions) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (demo) item { DemoBanner() }
        when (confirm) {
            is MailConfirm.Send -> {
                val d = confirm.action.draft
                item { Text("לאשר שליחה?", style = MaterialTheme.typography.titleLarge) }
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("מאת: ${confirm.action.account}")
                            Text("אל: ${d.to}", fontWeight = FontWeight.SemiBold)
                            Text("נושא: ${d.subject.ifBlank { "(ללא נושא)" }}", fontWeight = FontWeight.SemiBold)
                            HorizontalDivider()
                            Text("תוכן ההודעה המלא:", style = MaterialTheme.typography.labelLarge)
                            Text(d.body.ifBlank { "(ריק)" }, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                if (confirm.asksPermission) {
                    item {
                        Text(
                            "זו השליחה הראשונה: אחרי הלחיצה Google יבקש ממך הרשאה נוספת, gmail.send. היא מאפשרת לאפליקציה לשלוח הודעות " +
                                "בשמך (לא לקרוא, לא לשנות ולא למחוק). האפליקציה שולחת רק הודעה שאישרת במסך הזה.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            is MailConfirm.Trash -> {
                val list = confirm.action.messages
                item { Text(if (list.size == 1) "להעביר את ההודעה לאשפה?" else "להעביר ${list.size} הודעות לאשפה?", style = MaterialTheme.typography.titleLarge) }
                item { Text("חשבון: ${confirm.action.account}") }
                items(list, key = { "t-" + it.id }) { m ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("מאת: ${m.from}", style = MaterialTheme.typography.labelLarge)
                            Text("נושא: ${m.subject}", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                item {
                    Text(
                        "ההודעות עוברות לאשפה ולא נמחקות לצמיתות. אפשר לשחזר אותן מהאשפה ב-Gmail; Gmail מוחק אותן משם אחרי 30 יום. " +
                            "האפליקציה לא מוחקת לצמיתות ולא מרוקנת את האשפה.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (confirm.asksPermission) {
                    item {
                        Text(
                            "זו הפעם הראשונה: אחרי הלחיצה Google יבקש ממך את ההרשאה gmail.modify. זו ההרשאה המצומצמת ביותר של Google " +
                                "שמאפשרת העברה לאשפה בלי מחיקה לצמיתות, אבל היא מאפשרת גם קריאה, שינוי תוויות ושליחה. " +
                                "האפליקציה משתמשת בה רק להעברה לאשפה של הודעות שאישרת במסך הזה.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = actions.onApprove,
                    enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                ) { Text(if (confirm is MailConfirm.Send) "אשר ושלח" else "העבר לאשפה") }
                OutlinedButton(onClick = actions.onCancelConfirm, enabled = !busy) { Text("ביטול") }
                if (busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
    }
}

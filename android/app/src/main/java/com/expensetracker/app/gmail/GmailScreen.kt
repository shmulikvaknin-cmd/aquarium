package com.expensetracker.app.gmail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.expensetracker.app.planner.logic.PlannerFormat
import java.time.ZoneId

/**
 * Suggestions for tasks from recent Gmail messages. The user decides on each one; "יצירת משימה" only opens the
 * task editor, and the task is saved when the user presses "שמירה" there.
 */
@Composable
fun GmailScreen(
    state: GmailUiState,
    now: Long,
    onEnter: () -> Unit,
    onScan: () -> Unit,
    onCreateTask: (MailSuggestion) -> Unit,
    onDismiss: (MailSuggestion) -> Unit,
    onDisconnect: () -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    LaunchedEffect(Unit) { onEnter() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.demo) {
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Text("מצב הדגמה: ההודעות כאן לדוגמה בלבד. שום חשבון לא נקרא.", Modifier.padding(12.dp))
                }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("הצעות למשימות מ-Gmail", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "מה נקרא: רק השולח, הנושא, התאריך ותקציר קצר של ההודעות מ-7 הימים האחרונים בתיבת הדואר הנכנס " +
                            "(בלי קידומי מכירות ורשתות חברתיות). גוף ההודעה וקבצים מצורפים לא נקראים.\n" +
                            "מה נעשה: הזיהוי נעשה בטלפון לפי מילים ותאריכים, בלי AI. ההודעות לא נשמרות ולא נשלחות לשום מקום.\n" +
                            "מה לא נעשה: האפליקציה לא שולחת, לא מוחקת, לא מסמנת ולא מתייגת הודעות. ההרשאה היא קריאה בלבד (gmail.readonly).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = onScan, enabled = !state.busy) {
                            Text(if (state.connected || state.demo) "סריקת ההודעות" else "חיבור Gmail וסריקה")
                        }
                        if (state.connected && !state.demo) OutlinedButton(onClick = onDisconnect, enabled = !state.busy) { Text("ניתוק Gmail") }
                        if (state.busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    state.info?.let { Text(it) }
                }
            }
        }
        if (state.scanned) {
            item {
                Text(
                    "נקראו ${state.messages.size} הודעות · ${state.suggestions.size} הצעות",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (state.suggestions.isEmpty()) {
                item { Text("לא נמצאו הודעות שנראות כמו משהו לטפל בו.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
            }
        }
        items(state.suggestions, key = { it.message.id }) { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(s.message.subject, style = MaterialTheme.typography.titleMedium)
                    Text("מאת ${s.message.from} · מקור: Gmail", style = MaterialTheme.typography.labelMedium)
                    Text(s.message.snippet, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                    Text("למה: " + s.reasons.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "הצעה: ${s.title}" + (s.dueAt?.let { " · ${PlannerFormat.due(it, now, zone)}" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row {
                        TextButton(onClick = { onCreateTask(s) }) { Text("יצירת משימה") }
                        TextButton(onClick = { onDismiss(s) }) { Text("התעלמות") }
                    }
                }
            }
        }
    }
}

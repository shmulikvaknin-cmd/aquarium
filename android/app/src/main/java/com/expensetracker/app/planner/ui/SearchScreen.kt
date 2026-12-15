package com.expensetracker.app.planner.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.bridge.SpendingRecord
import com.expensetracker.app.planner.logic.PersonalSearch
import com.expensetracker.app.planner.logic.SearchResult
import java.time.ZoneId

/**
 * One search over tasks, lists, expenses and (when connected) calendar events. Every result shows where it
 * came from. [events] is null when no calendar is connected, so nothing from an unconnected account appears.
 */
@Composable
fun PersonalSearchScreen(
    planner: PlannerUiState,
    expenses: List<SpendingRecord>,
    events: List<CalendarEvent>?,
    mail: List<com.expensetracker.app.gmail.MailMessage> = emptyList(),
    onOpen: (SearchResult) -> Unit,
) {
    val zone = remember { ZoneId.systemDefault() }
    var query by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val results = remember(query, planner.tasks, planner.lists, planner.items, planner.waiting, expenses, events, mail) {
        PersonalSearch.search(query, planner.tasks, planner.lists, planner.items, expenses, events, planner.now, zone, planner.waiting, mail)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = { Text("חיפוש בכל המידע") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
            )
        }
        item {
            Text(
                "מחפש במשימות, ברשימות, ב\"ממתין\" ובהוצאות" + (if (events != null) " ובאירועי היומן שנקראו" else ". היומן לא נכלל כי הוא לא מחובר") +
                    (if (mail.isNotEmpty()) ", וגם בהודעות Gmail שנסרקו עכשיו" else "") +
                    ". החיפוש נעשה בטלפון בלבד." + if (planner.demo) " במצב הדגמה המשימות והרשימות הן לדוגמה." else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (query.isNotBlank() && results.isEmpty()) {
            item { Text("לא נמצאו תוצאות.", modifier = Modifier.padding(16.dp)) }
        }
        items(results) { result ->
            val clickable = result.taskId != null || result.listId != null || result.expenseId != null || result.waiting
            Card(Modifier.fillMaxWidth().then(if (clickable) Modifier.clickable { onOpen(result) } else Modifier)) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(result.title, style = MaterialTheme.typography.titleMedium)
                        Text(result.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AssistChip(
                        onClick = { if (clickable) onOpen(result) },
                        label = { Text(listOfNotNull(result.source.label, result.sourceDetail).joinToString(" · ")) },
                    )
                }
            }
        }
    }
}

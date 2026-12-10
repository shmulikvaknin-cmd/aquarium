package com.expensetracker.app.planner.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.expensetracker.app.assistant.ui.DemoBanner
import com.expensetracker.app.assistant.ui.HubActions
import com.expensetracker.app.planner.logic.ItemFilter
import com.expensetracker.app.planner.logic.PlannerSearch
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList

/** All personal lists, with how many items are still open in each. */
@Composable
fun ListsTab(planner: PlannerUiState, actions: HubActions) {
    var creating by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<PersonalList?>(null) }
    var deleting by remember { mutableStateOf<PersonalList?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (planner.demo) item { DemoBanner() }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("הרשימות שלי", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = { creating = true }) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Text("רשימה חדשה")
                }
            }
        }
        if (planner.loaded && planner.lists.isEmpty()) {
            item {
                Text(
                    "אין רשימות. אפשר ליצור רשימה, או לכתוב בפקודה למשל \"הוסף חלב לרשימת הקניות\".",
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(planner.lists, key = { it.id }) { list ->
            val open = planner.items.count { it.listId == list.id && !it.done }
            val total = planner.items.count { it.listId == list.id }
            var menu by remember { mutableStateOf(false) }
            Card(Modifier.fillMaxWidth().clickable { actions.onOpenList(list.id) }) {
                Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(list.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            when {
                                total == 0 -> "ריקה"
                                open == 0 -> "הכול סומן ($total)"
                                else -> "$open פתוחים מתוך $total"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "אפשרויות לרשימה ${list.name}") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("שינוי שם") }, onClick = { menu = false; renaming = list })
                            DropdownMenuItem(text = { Text("מחיקת הרשימה") }, onClick = { menu = false; deleting = list })
                        }
                    }
                }
            }
        }
    }

    if (creating) {
        TextDialog("רשימה חדשה", "שם הרשימה", "", "יצירה", onDismiss = { creating = false }) {
            actions.onAddList(it)
            creating = false
        }
    }
    renaming?.let { list ->
        TextDialog("שינוי שם", "שם הרשימה", list.name, "שמירה", onDismiss = { renaming = null }) {
            actions.onRenameList(list.id, it)
            renaming = null
        }
    }
    deleting?.let { list ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("למחוק את הרשימה \"${list.name}\"?") },
            text = { Text("הרשימה וכל הפריטים שבה יימחקו מהטלפון.") },
            confirmButton = {
                TextButton(onClick = { actions.onDeleteList(list); deleting = null }) { Text("מחיקה", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("ביטול") } },
        )
    }
}

/** One list: add, check off, edit, delete, search and filter items. */
@Composable
fun ListDetailScreen(
    list: PersonalList?,
    allItems: List<ListItem>,
    onAdd: (String) -> Unit,
    onToggle: (ListItem, Boolean) -> Unit,
    onRename: (ListItem, String) -> Unit,
    onDelete: (ListItem) -> Unit,
    onClearDone: () -> Unit,
) {
    if (list == null) {
        Text("הרשימה לא נמצאה.", modifier = Modifier.fillMaxWidth().padding(32.dp), textAlign = TextAlign.Center)
        return
    }
    var newItem by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(ItemFilter.ALL) }
    var editing by remember { mutableStateOf<ListItem?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    val listItems = allItems.filter { it.listId == list.id }
    val shown = PlannerSearch.filterItems(listItems, query, filter)
    val doneCount = listItems.count { it.done }

    fun add() {
        if (newItem.isBlank()) return
        onAdd(newItem)
        newItem = ""
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newItem,
                    onValueChange = { newItem = it },
                    modifier = Modifier.weight(1f),
                    label = { Text("פריט חדש (אפשר כמה, מופרדים בפסיק)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { add() }),
                )
                IconButton(onClick = ::add, enabled = newItem.isNotBlank()) { Icon(Icons.Filled.Add, contentDescription = "הוספה לרשימה") }
            }
        }
        if (listItems.size > 5 || query.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("חיפוש ברשימה") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                )
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                items(ItemFilter.entries) { f -> FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) }) }
                if (doneCount > 0) item { TextButton(onClick = { confirmClear = true }) { Text("מחיקת המסומנים ($doneCount)") } }
            }
        }
        if (shown.isEmpty()) {
            item {
                Text(
                    if (listItems.isEmpty()) "הרשימה ריקה." else "אין פריטים מתאימים.",
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(shown, key = { it.id }) { item ->
            Card(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = item.done, onCheckedChange = { onToggle(item, it) })
                    Text(
                        item.text,
                        modifier = Modifier.weight(1f).clickable { editing = item }.padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        textDecoration = if (item.done) TextDecoration.LineThrough else null,
                        color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = { onDelete(item) }) { Icon(Icons.Filled.Delete, contentDescription = "מחיקת ${item.text}") }
                }
            }
        }
        item { Spacer(Modifier.size(24.dp)) }
    }

    editing?.let { item ->
        TextDialog("עריכת פריט", "פריט", item.text, "שמירה", onDismiss = { editing = null }) {
            onRename(item, it)
            editing = null
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("למחוק את הפריטים שסומנו?") },
            text = { Text("$doneCount פריטים שסומנו יימחקו מהרשימה.") },
            confirmButton = {
                TextButton(onClick = { onClearDone(); confirmClear = false }) { Text("מחיקה", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("ביטול") } },
        )
    }
}

@Composable
private fun TextDialog(title: String, label: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text(label) }, singleLine = true) },
        confirmButton = { TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ביטול") } },
    )
}

package com.expensetracker.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.expensetracker.app.ui.theme.ThemeMode

class SettingsActions(
    val onOpenAccounts: () -> Unit,
    val onOpenBudget: () -> Unit,
    val onOpenPrivacy: () -> Unit,
    val onExport: () -> Unit,
    val onImport: () -> Unit,
    val onThemeChange: (ThemeMode) -> Unit,
)

/** One place for the app's settings. Each row opens a screen that already exists. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(theme: ThemeMode, actions: SettingsActions) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp + com.expensetracker.app.ui.theme.LocalDockInset.current),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Group("מראה") {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("ערכת נושא", style = MaterialTheme.typography.titleSmall)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { index, mode ->
                            SegmentedButton(
                                selected = theme == mode,
                                onClick = { actions.onThemeChange(mode) },
                                shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                            ) { Text(mode.label) }
                        }
                    }
                }
            }
        }
        item {
            Group("עוזר וחשבונות") {
                Entry(Icons.Filled.AccountCircle, "חשבונות, תזכורות ותקצירים", "Google, Outlook, Gmail, התראות ומצב הדגמה", actions.onOpenAccounts)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Entry(Icons.Filled.Lock, "פרטיות", "מה נקרא, מה נשמר ולאן זה נשלח", actions.onOpenPrivacy)
            }
        }
        item {
            Group("הוצאות") {
                Entry(Icons.Filled.Star, "תקציב וחשבונות", "תקציב חודשי ותזכורות לחשבונות קבועים", actions.onOpenBudget)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Entry(Icons.Filled.Share, "ייצוא לקובץ CSV", "שמירת כל ההוצאות בקובץ שתבחר", actions.onExport)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Entry(Icons.Filled.Refresh, "ייבוא מקובץ CSV", "הוספת הוצאות מקובץ, עם תצוגה מקדימה", actions.onImport)
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.padding(start = 4.dp),
        )
        Card(Modifier.fillMaxWidth()) { Column { content() } }
    }
}

@Composable
private fun Entry(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon)
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

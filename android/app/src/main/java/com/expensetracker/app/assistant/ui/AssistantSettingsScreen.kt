package com.expensetracker.app.assistant.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
fun AssistantSettingsScreen(
    state: AssistantUiState,
    onConnectGoogle: () -> Unit,
    onDisconnectGoogle: () -> Unit,
    onConnectMicrosoft: () -> Unit,
    onDisconnectMicrosoft: () -> Unit,
    onDemoModeChange: (Boolean) -> Unit,
    onOpenPrivacy: () -> Unit,
    reminders: ReminderSettings,
) {
    var confirmDisconnect by remember { mutableStateOf(false) }
    var confirmDisconnectMicrosoft by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("למחוק את כל המשימות והרשימות?") },
            text = {
                Text(
                    "כל המשימות, התזכורות, הרשימות והפריטים יימחקו מהטלפון, והתזכורות יבוטלו. " +
                        "אי אפשר לשחזר אותם. ההוצאות והחשבונות המחוברים לא יושפעו. ארבע הרשימות הריקות הבסיסיות ייווצרו מחדש."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDeleteAll = false; reminders.onDeleteAll() }) {
                    Text("מחיקה", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDeleteAll = false }) { Text("ביטול") } },
        )
    }
    val settings = state.settings

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("לנתק את חשבון Google?") },
            text = {
                Text(
                    "האפליקציה תבקש מ-Google לבטל את הגישה שלה ליומן, ותמחק מהטלפון את פרטי החשבון. " +
                        "שום דבר לא יימחק מהיומן עצמו."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDisconnect = false; onDisconnectGoogle() }) {
                    Text("ניתוק", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text("ביטול") } },
        )
    }

    if (confirmDisconnectMicrosoft) {
        AlertDialog(
            onDismissRequest = { confirmDisconnectMicrosoft = false },
            title = { Text("לנתק את חשבון Microsoft?") },
            text = {
                Text(
                    "האפליקציה תמחק מהטלפון את החשבון ואת אסימוני הגישה. שום דבר לא יימחק מהיומן עצמו. " +
                        "Microsoft לא מאפשרת לאפליקציה לבטל בעצמה את ההרשאה שנתת, ולכן אחרי הניתוק יוצג איפה לבטל אותה."
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmDisconnectMicrosoft = false; onDisconnectMicrosoft() }) {
                    Text("ניתוק", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDisconnectMicrosoft = false }) { Text("ביטול") } },
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("חשבונות יומן", style = MaterialTheme.typography.titleMedium)

        AccountCard(
            title = "Google Calendar",
            status = when {
                !settings.googleConnected -> "לא מחובר"
                settings.googleAccount != null -> "מחובר: ${settings.googleAccount}"
                else -> "מחובר"
            },
            details = "הרשאה: קריאת אירועים בלבד, מהיומן הראשי. האפליקציה לא יכולה ליצור, לשנות או למחוק אירועים.",
        ) {
            when {
                state.accountBusy -> CircularProgressIndicator(Modifier.size(28.dp))
                settings.googleConnected -> OutlinedButton(onClick = { confirmDisconnect = true }) { Text("ניתוק Google") }
                else -> Button(onClick = onConnectGoogle) { Text("חיבור Google") }
            }
        }

        AccountCard(
            title = "Outlook Calendar (Microsoft)",
            status = when {
                !settings.microsoftConfigured -> "לא מוגדר בגרסה זו"
                !settings.microsoftConnected -> "לא מחובר"
                settings.microsoftAccount != null -> "מחובר: ${settings.microsoftAccount}"
                else -> "מחובר"
            },
            details = if (settings.microsoftConfigured) {
                "הרשאה: Calendars.Read, קריאת אירועים בלבד מהיומן הראשי, בשם החשבון המחובר. " +
                    "חשבון אישי (Outlook.com) או חשבון עבודה או לימודים (Microsoft 365)."
            } else {
                "כדי לחבר את Outlook, צריך לרשום את האפליקציה ב-Microsoft Entra ולהוסיף את מזהה האפליקציה " +
                    "ל-local.properties לפני הבנייה. ההוראות ב-ASSISTANT.md."
            },
        ) {
            when {
                !settings.microsoftConfigured -> OutlinedButton(onClick = {}, enabled = false) { Text("חיבור Microsoft") }
                state.accountBusy -> CircularProgressIndicator(Modifier.size(28.dp))
                settings.microsoftConnected ->
                    OutlinedButton(onClick = { confirmDisconnectMicrosoft = true }) { Text("ניתוק Microsoft") }
                else -> Button(onClick = onConnectMicrosoft) { Text("חיבור Microsoft") }
            }
        }

        Text("מצב הדגמה", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Switch) { onDemoModeChange(!settings.demoMode) }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("הצג נתוני הדגמה", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "אירועים, משימות ורשימות לדוגמה, כדי לנסות את העוזר בלי לחבר חשבון. " +
                            "כשהמצב פעיל, היומן האמיתי לא נקרא, ומה שתוסיף לא נשמר ולא מקפיץ התראות.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = settings.demoMode, onCheckedChange = null)
            }
        }

        Text("תזכורות והתראות", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    if (reminders.canNotify) "התראות: מופעלות" else "התראות: כבויות. התזכורות נשמרות אבל לא יקפצו.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (!reminders.canNotify) {
                    OutlinedButton(onClick = reminders.onFixNotifications) { Text("הפעלת התראות") }
                }
                Text(
                    if (reminders.canScheduleExact) "תזכורות בשעה מדויקת: מופעל"
                    else "תזכורות בשעה מדויקת: כבוי. Android עלול לעכב תזכורות בכמה דקות.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                if (!reminders.canScheduleExact) {
                    OutlinedButton(onClick = reminders.onFixExactAlarms) { Text("לאפשר תזכורות מדויקות") }
                }
                Text("צליל בזמן התזכורת", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
                com.expensetracker.app.planner.notify.ReminderSound.entries.forEach { option ->
                    Row(
                        Modifier.fillMaxWidth().selectable(
                            selected = reminders.sound == option,
                            onClick = { reminders.onSoundChange(option) },
                            role = androidx.compose.ui.semantics.Role.RadioButton,
                        ),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        androidx.compose.material3.RadioButton(selected = reminders.sound == option, onClick = null)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(option.label, style = MaterialTheme.typography.bodyLarge)
                            Text(option.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text(
                    "תזכורות \"הזכר עד שאאשר\" מצלצלות תמיד כמו שעון מעורר, גם אם נבחר כאן צליל רגיל או בלי צליל.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "ההתראה מציגה את כותרת המשימה. במסך הנעילה מוצג רק \"תזכורת\". האפליקציה לא משתמשת במיקום.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text("Gmail", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (reminders.gmailConnected) "Gmail: מחובר" else "Gmail: לא מחובר", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "חיבור נפרד מהיומן. מתחיל בהרשאת קריאה בלבד. שליחה והעברה לאשפה מבקשות הרשאה נוספת בפעם הראשונה, " +
                        "ותמיד מחכות לאישור שלך במסך אישור. החיבור והניתוק נמצאים במסך Gmail.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(onClick = reminders.onOpenGmail) { Text("למסך Gmail") }
            }
        }

        Text("תקציר יומי", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        com.expensetracker.app.planner.ui.DigestSettingsCard(
            settings = reminders.digest,
            canNotify = reminders.canNotify,
            onChange = reminders.onDigestChange,
            onFixNotifications = reminders.onFixNotifications,
        )

        Text("הנתונים שלי", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "המשימות והרשימות נשמרות רק בטלפון, באותו מסד נתונים של ההוצאות.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                OutlinedButton(onClick = { confirmDeleteAll = true }) {
                    Text("מחיקת כל המשימות והרשימות", color = MaterialTheme.colorScheme.error)
                }
            }
        }

        Text("בינה מלאכותית", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        Card(Modifier.fillMaxWidth()) {
            Text(
                "כבוי. בגרסה זו העוזר מבין פקודות ועונה על שאלות בטלפון בלבד, ולא שולח אירועים, משימות או הוצאות לשום שירות AI. " +
                    "אם תתווסף אפשרות כזו בעתיד, היא תהיה כבויה כברירת מחדל ותציג לפני כל שליחה מה בדיוק יישלח.",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }

        TextButton(onClick = onOpenPrivacy) { Text("מה האפליקציה קוראת ולאן זה נשלח (פרטיות)") }
    }
}

@Composable
private fun AccountCard(title: String, status: String, details: String, action: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(status, style = MaterialTheme.typography.bodyLarge)
            Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.padding(top = 4.dp)) { action() }
        }
    }
}

/** Reminder settings shown in the assistant settings screen. */
class ReminderSettings(
    val canNotify: Boolean,
    val canScheduleExact: Boolean,
    val onFixNotifications: () -> Unit,
    val onFixExactAlarms: () -> Unit,
    val onDeleteAll: () -> Unit,
    val digest: com.expensetracker.app.planner.data.DigestSettings = com.expensetracker.app.planner.data.DigestSettings(),
    val onDigestChange: (com.expensetracker.app.planner.data.DigestSettings) -> Unit = {},
    val gmailConnected: Boolean = false,
    val onOpenGmail: () -> Unit = {},
    val sound: com.expensetracker.app.planner.notify.ReminderSound = com.expensetracker.app.planner.notify.ReminderSound.RING,
    val onSoundChange: (com.expensetracker.app.planner.notify.ReminderSound) -> Unit = {},
)

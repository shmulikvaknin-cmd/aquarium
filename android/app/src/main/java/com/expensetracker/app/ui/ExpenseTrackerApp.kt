package com.expensetracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.expensetracker.app.ui.theme.pressable
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.expensetracker.app.ui.components.ImportDialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.expensetracker.app.domain.ExpenseCalculations
import com.expensetracker.app.ui.components.BarChartIcon
import com.expensetracker.app.ui.screens.EditExpenseScreen
import com.expensetracker.app.ui.screens.ExpensesScreen
import com.expensetracker.app.ui.screens.HomeScreen
import com.expensetracker.app.ui.screens.SummaryScreen
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.activity.result.IntentSenderRequest
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import com.expensetracker.app.assistant.ui.AssistantScreen
import com.expensetracker.app.assistant.ui.AssistantSettingsScreen
import com.expensetracker.app.assistant.ui.AssistantViewModel
import com.expensetracker.app.assistant.ui.PrivacyScreen
import com.expensetracker.app.assistant.ui.HubActions
import com.expensetracker.app.assistant.ui.HubTab
import com.expensetracker.app.assistant.ui.ReminderSettings
import com.expensetracker.app.planner.command.CalendarSnapshot
import com.expensetracker.app.planner.notify.NotificationAccess
import com.expensetracker.app.planner.notify.ReminderSoundSettings
import com.expensetracker.app.planner.ui.EditTaskScreen
import com.expensetracker.app.planner.ui.ListDetailScreen
import com.expensetracker.app.planner.ui.PersonalSearchScreen
import com.expensetracker.app.finance.BudgetCheck
import com.expensetracker.app.finance.FinanceExport
import com.expensetracker.app.planner.logic.BillReminders
import com.expensetracker.app.planner.ui.TaskRow
import com.expensetracker.app.ui.screens.BudgetAlertCard
import com.expensetracker.app.gmail.GmailActions
import com.expensetracker.app.gmail.GmailScreen
import com.expensetracker.app.gmail.GmailViewModel
import com.expensetracker.app.finance.BudgetScreen
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.ui.PlannerViewModel
import com.expensetracker.app.assistant.ui.AssistantStatus
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import android.Manifest
import com.expensetracker.app.planner.voice.VoiceInput
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.unit.dp
import com.expensetracker.app.ui.components.SparkleIcon
import com.expensetracker.app.ui.components.WalletIcon
import com.expensetracker.app.ui.screens.DashboardActions
import com.expensetracker.app.ui.screens.DashboardData
import com.expensetracker.app.ui.screens.DashboardScreen
import com.expensetracker.app.ui.screens.SettingsActions
import com.expensetracker.app.ui.screens.SettingsScreen
import com.expensetracker.app.ui.theme.ThemeSettings

/** Files bigger than this are refused, so a wrong file can't use up the phone's memory. */
private const val MAX_IMPORT_BYTES = 5 * 1024 * 1024

/** File types offered in the picker. Phones label CSV files differently, so a few are listed. */
private val CSV_MIME_TYPES = arrayOf(
    "text/csv", "text/comma-separated-values", "application/csv", "text/plain", "application/vnd.ms-excel",
)

private object Routes {
    const val DASHBOARD = "dashboard"
    const val SETTINGS = "settings"
    const val HOME = "home"
    const val EXPENSES = "expenses"
    const val SUMMARY = "summary"
    const val EDIT = "edit?id={id}"
    const val ASSISTANT = "assistant"
    const val ASSISTANT_SETTINGS = "assistant/settings"
    const val PRIVACY = "assistant/privacy"
    const val TASK = "assistant/task?id={id}&draft={draft}"
    const val LIST = "assistant/list/{id}"
    const val SEARCH = "assistant/search"
    const val BUDGET = "budget"
    const val GMAIL = "assistant/gmail"
    fun task(id: Long?, draft: Boolean = false) = "assistant/task?id=${id ?: -1}&draft=$draft"
    fun list(id: Long) = "assistant/list/$id"
    fun edit(id: Long?) = if (id == null) "edit" else "edit?id=$id"
}

private data class Tab(val route: String, val label: String, val icon: ImageVector, val outlinedIcon: ImageVector = icon)

private val tabs = listOf(
    Tab(Routes.DASHBOARD, "בית", Icons.Filled.Home, Icons.Outlined.Home),
    Tab(Routes.ASSISTANT, "עוזר", Icons.Filled.SparkleIcon),
    Tab(Routes.HOME, "הוצאות", Icons.Filled.WalletIcon),
    Tab(Routes.SETTINGS, "הגדרות", Icons.Filled.Settings, Icons.Outlined.Settings),
)

/** The three expense screens share the "הוצאות" tab and switch with a segmented row. */
private val expenseRoutes = listOf(Routes.HOME to "סקירה", Routes.EXPENSES to "רשימה", Routes.SUMMARY to "סיכומים")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseTrackerApp(
    viewModel: ExpenseViewModel = viewModel(factory = ExpenseViewModel.Factory),
    assistantViewModel: AssistantViewModel = viewModel(factory = AssistantViewModel.Factory),
    plannerViewModel: PlannerViewModel = viewModel(factory = PlannerViewModel.Factory),
    gmailViewModel: GmailViewModel = viewModel(factory = GmailViewModel.Factory),
    openTasksRequest: Boolean = false,
    onOpenTasksHandled: () -> Unit = {},
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val importPreview by viewModel.importPreview.collectAsStateWithLifecycle()
    val contentResolver = LocalContext.current.contentResolver
    var menuOpen by remember { mutableStateOf(false) }
    var showImageIntake by rememberSaveable { mutableStateOf(false) }

    // The system file picker: the user chooses where to save or what to open, so no storage permission is needed.
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) viewModel.exportCsv { text ->
            withContext(Dispatchers.IO) {
                val stream = contentResolver.openOutputStream(uri, "wt") ?: throw IOException("no stream")
                stream.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.startImport {
            withContext(Dispatchers.IO) {
                val stream = contentResolver.openInputStream(uri) ?: throw IOException("no stream")
                stream.use { readLimited(it, MAX_IMPORT_BYTES) }.toString(Charsets.UTF_8)
            }
        }
    }

    if (showImageIntake) {
        com.expensetracker.app.planner.ui.ImageIntakeDialog(
            onDismiss = { showImageIntake = false },
            onSave = { request ->
                showImageIntake = false
                if (request.saveAs == com.expensetracker.app.planner.image.ImageSaveAs.EXPENSE) {
                    val errors = viewModel.save(
                        com.expensetracker.app.domain.ExpenseInput(
                            amountText = request.amountAgorot?.let { com.expensetracker.app.domain.Money.toInputText(it) } ?: "",
                            category = "אחר",
                            description = request.title,
                            date = request.date ?: java.time.LocalDate.now(),
                        ),
                        existingId = null,
                    )
                    if (errors != null) viewModel.showMessage("לא הצלחתי לשמור את ההוצאה. בדוק את הסכום ונסה שוב.")
                } else {
                    plannerViewModel.saveFromImage(request)
                }
            },
        )
    }

    importPreview?.let { preview ->
        ImportDialog(
            preview = preview,
            onToggleDuplicate = viewModel::toggleDuplicate,
            onConfirm = viewModel::confirmImport,
            onDismiss = viewModel::cancelImport,
        )
    }

    val assistantState by assistantViewModel.state.collectAsStateWithLifecycle()
    val plannerState by plannerViewModel.state.collectAsStateWithLifecycle()
    val digestSettings by plannerViewModel.digestSettings.collectAsStateWithLifecycle()
    val budgets by viewModel.budgets.collectAsStateWithLifecycle()
    val budgetLines = remember(budgets, expenses) {
        BudgetCheck.lines(budgets, expenses.orEmpty(), java.time.YearMonth.now())
    }
    val budgetAlerts = remember(budgetLines) { BudgetCheck.alerts(budgetLines).map(BudgetCheck::lineText) }
    var hubTab by rememberSaveable { mutableStateOf(HubTab.TODAY) }
    var explainNotifications by remember { mutableStateOf(false) }
    // Microsoft's sign-in page is opened from the current Activity. It is passed per call and not stored.
    val activity = LocalContext.current.findActivity()

    // Google's own account-choice / consent screen. The app never sees the password.
    // Google's consent screen for Gmail (a separate permission from the calendar).
    val gmailConsentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        gmailViewModel.onConsentResult(result.resultCode, result.data)
    }
    LaunchedEffect(Unit) {
        gmailViewModel.consentRequests.collect { pendingIntent ->
            gmailConsentLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        }
    }
    val gmailState by gmailViewModel.state.collectAsStateWithLifecycle()
    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        assistantViewModel.onConsentResult(result.resultCode, result.data)
    }
    LaunchedEffect(Unit) {
        assistantViewModel.consentRequests.collect { pendingIntent ->
            consentLauncher.launch(IntentSenderRequest.Builder(pendingIntent.intentSender).build())
        }
    }
    // Reminders: the notification permission (Android 13+) is asked only when a reminder needs it.
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        plannerViewModel.refreshPermissions()
    }
    val context = LocalContext.current
    fun fixNotifications() {
        val act = activity
        if (act != null && NotificationAccess.shouldRequestPermission(act)) {
            NotificationAccess.noteRequested(act)
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            NotificationAccess.openNotificationSettings(context)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { plannerViewModel.refreshPermissions() }

    // Calendar events already read, for questions and meeting clashes. Null when none are available.
    fun calendarSnapshot(): CalendarSnapshot? {
        val window = assistantState.window
        return if (assistantState.status == AssistantStatus.READY && window != null) {
            CalendarSnapshot(assistantState.events, window)
        } else null
    }

    // Voice commands: the phone's speech screen returns text, which is handled like a typed command.
    var explainVoice by remember { mutableStateOf(false) }
    var reminderSound by remember { mutableStateOf(ReminderSoundSettings.get(context)) }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = if (result.resultCode == android.app.Activity.RESULT_OK) VoiceInput.text(result.data) else null
        if (heard != null) {
            hubTab = HubTab.TODAY
            plannerViewModel.submit(heard, calendarSnapshot())
        }
    }
    fun launchVoice() {
        if (!VoiceInput.isAvailable(context)) {
            viewModel.showMessage("לא נמצא בטלפון שירות לזיהוי דיבור. אפשר להקליד את הפקודה.")
            return
        }
        runCatching { voiceLauncher.launch(VoiceInput.intent()) }
            .onFailure { viewModel.showMessage("לא הצלחתי לפתוח את זיהוי הדיבור. אפשר להקליד את הפקודה.") }
    }
    fun startVoice() {
        if (VoiceInput.wasExplained(context)) launchVoice() else explainVoice = true
    }
    if (explainVoice) {
        AlertDialog(
            onDismissRequest = { explainVoice = false },
            title = { Text("פקודות קוליות") },
            text = { Text(VoiceInput.EXPLANATION) },
            confirmButton = {
                TextButton(onClick = {
                    explainVoice = false
                    VoiceInput.markExplained(context)
                    launchVoice()
                }) { Text("הבנתי, להמשיך") }
            },
            dismissButton = { TextButton(onClick = { explainVoice = false }) { Text("ביטול") } },
        )
    }
    LaunchedEffect(Unit) { plannerViewModel.notificationPrompts.collect { explainNotifications = true } }
    LaunchedEffect(Unit) { plannerViewModel.showChat.collect { hubTab = HubTab.TODAY } }
    LaunchedEffect(Unit) {
        plannerViewModel.messages.collect { text ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(text, duration = SnackbarDuration.Short)
        }
    }
    if (explainNotifications) {
        AlertDialog(
            onDismissRequest = { explainNotifications = false },
            title = { Text("להפעיל התראות לתזכורות?") },
            text = {
                Text(
                    "כדי שהתזכורת תקפוץ בזמן, האפליקציה צריכה הרשאה להציג התראות. " +
                        "ההתראה מציגה את כותרת המשימה, ובמסך הנעילה רק \"תזכורת\". בלי ההרשאה התזכורות נשמרות ומוצגות באפליקציה בלבד."
                )
            },
            confirmButton = {
                TextButton(onClick = { explainNotifications = false; fixNotifications() }) { Text("הפעלת התראות") }
            },
            dismissButton = { TextButton(onClick = { explainNotifications = false }) { Text("לא עכשיו") } },
        )
    }

    LaunchedEffect(Unit) {
        assistantViewModel.messages.collect { text ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(text, duration = SnackbarDuration.Long)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val route = backStackEntry?.destination?.route
    val isEditScreen = route == Routes.EDIT
    val isAssistant = route == Routes.ASSISTANT
    val isExpenseRoute = expenseRoutes.any { it.first == route }
    val themeSettings = remember { ThemeSettings.get(context) }
    val themeMode by themeSettings.mode.collectAsStateWithLifecycle()
    fun exportCsv() {
        if (expenses.isNullOrEmpty()) viewModel.showMessage("אין הוצאות לייצוא.")
        else exportLauncher.launch("expenses-${LocalDate.now()}.csv")
    }
    // Screens with a back arrow and no bottom bar.
    val isSubScreen = isEditScreen || route == Routes.ASSISTANT_SETTINGS || route == Routes.PRIVACY ||
        route == Routes.TASK || route == Routes.LIST || route == Routes.SEARCH || route == Routes.BUDGET || route == Routes.GMAIL
    val isNewTask = route == Routes.TASK && (backStackEntry?.arguments?.getLong("id", -1L) ?: -1L) < 0
    val openListName = if (route == Routes.LIST) {
        backStackEntry?.arguments?.getLong("id")?.let { id -> plannerState.lists.firstOrNull { it.id == id }?.name }
    } else null

    // A tap on a reminder notification opens the assistant's tasks.
    val screensReady = expenses != null
    LaunchedEffect(openTasksRequest, screensReady) {
        if (openTasksRequest && screensReady) {
            navController.navigateToTab(Routes.ASSISTANT)
            hubTab = HubTab.TASKS
            onOpenTasksHandled()
        }
    }
    val editingExisting = isEditScreen && backStackEntry?.arguments?.getLong("id", -1L)?.let { it >= 0 } == true

    // Show messages from the ViewModel ("saved", "deleted", errors). Deletions offer undo.
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = message.text,
                actionLabel = if (message.undo != null) "ביטול" else null,
                withDismissAction = message.isError,
                duration = if (message.isError || message.undo != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed && message.undo != null) {
                viewModel.undoDelete(message.undo)
            }
        }
    }

    com.expensetracker.app.ui.theme.AppBackground {
    Scaffold(
        containerColor = androidx.compose.ui.graphics.Color.Transparent,
        topBar = {
            // The home screen has its own large header.
            if (route != Routes.DASHBOARD) TopAppBar(
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = androidx.compose.ui.graphics.Color.Transparent,
                    scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
                ),
                title = {
                    Text(
                        when {
                            isEditScreen && editingExisting -> "עריכת הוצאה"
                            isEditScreen -> "הוספת הוצאה"
                            route == Routes.DASHBOARD -> "בית"
                            route == Routes.SETTINGS -> "הגדרות"
                            route == Routes.HOME -> "מעקב הוצאות"
                            route == Routes.EXPENSES -> "כל ההוצאות"
                            route == Routes.SUMMARY -> "סיכומים"
                            isAssistant -> "עוזר אישי"
                            route == Routes.ASSISTANT_SETTINGS -> "הגדרות העוזר"
                            route == Routes.PRIVACY -> "פרטיות"
                            route == Routes.TASK -> if (isNewTask) "משימה חדשה" else "עריכת משימה"
                            route == Routes.LIST -> openListName ?: "רשימה"
                            route == Routes.SEARCH -> "חיפוש"
                            route == Routes.BUDGET -> "תקציב וחשבונות"
                            route == Routes.GMAIL -> "Gmail"
                            else -> "מעקב הוצאות"
                        }
                    )
                },
                navigationIcon = {
                    if (isSubScreen) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "חזרה")
                        }
                    }
                },
                actions = {
                    if (isAssistant) {
                        IconButton(onClick = { navController.navigate(Routes.SEARCH) }) {
                            Icon(Icons.Filled.Search, contentDescription = "חיפוש בכל המידע")
                        }
                        IconButton(onClick = { navController.navigate(Routes.ASSISTANT_SETTINGS) }) {
                            Icon(Icons.Filled.Settings, contentDescription = "הגדרות העוזר")
                        }
                    } else if (isExpenseRoute) {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "אפשרויות נוספות")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("ייצוא לקובץ CSV") },
                                onClick = {
                                    menuOpen = false
                                    exportCsv()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("ייבוא מקובץ CSV") },
                                onClick = {
                                    menuOpen = false
                                    importLauncher.launch(CSV_MIME_TYPES)
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!isSubScreen) {
                FloatingDock(
                    selected = { tab -> route == tab.route || (tab.route == Routes.HOME && isExpenseRoute) },
                    // The screens are added once expenses finish loading; switching tabs before that would crash.
                    enabled = expenses != null,
                    onSelect = { navController.navigateToTab(it.route) },
                    onNewTask = { navController.navigate(Routes.task(null)) },
                    onNewMeeting = {
                        val start = java.time.LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)
                            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                        plannerViewModel.startDraft(
                            TaskItem(title = "", dueAt = start, endAt = start + 60 * 60_000L, kind = com.expensetracker.app.planner.model.TaskKind.MEETING),
                        )
                        navController.navigate(Routes.task(null, draft = true))
                    },
                    onNewExpense = { navController.navigate(Routes.edit(null)) },
                )
            }
        },
        floatingActionButton = {
            // Shown once expenses have loaded: before that the edit screen does not exist yet.
            if ((route == Routes.HOME || route == Routes.EXPENSES) && expenses != null) {
                GradientFab("הוצאה חדשה") { navController.navigate(Routes.edit(null)) }
            }
        },
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                val isError = data.visuals.withDismissAction
                Snackbar(
                    snackbarData = data,
                    containerColor = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.inverseSurface,
                    contentColor = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.inverseOnSurface,
                )
            }
        },
    ) { padding ->
        val list = expenses
        if (list == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val behindDock = !isSubScreen && (route == Routes.DASHBOARD || route == Routes.SETTINGS || isExpenseRoute)
        androidx.compose.runtime.CompositionLocalProvider(
            com.expensetracker.app.ui.theme.LocalDockInset provides if (behindDock) padding.calculateBottomPadding() else 0.dp,
        ) {
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD,
            // Edge-to-edge ignores adjustResize, so lift the content above the keyboard.
            // consumeWindowInsets avoids adding the bottom bar's height twice.
            modifier = Modifier
                .padding(
                    start = padding.calculateStartPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    top = padding.calculateTopPadding(),
                    end = padding.calculateEndPadding(androidx.compose.ui.unit.LayoutDirection.Ltr),
                    // Lists on these screens scroll on behind the floating dock instead of being cut off above it.
                    bottom = if (behindDock) 0.dp else padding.calculateBottomPadding(),
                )
                .consumeWindowInsets(padding).imePadding(),
        ) {
            composable(Routes.DASHBOARD) {
                LaunchedEffect(Unit) {
                    assistantViewModel.ensureLoaded()
                    while (true) {
                        kotlinx.coroutines.delay(60_000)
                        plannerViewModel.tick()
                    }
                }
                fun openHub(tab: HubTab) {
                    hubTab = tab
                    navController.navigateToTab(Routes.ASSISTANT)
                }
                DashboardScreen(
                    data = DashboardData(
                        now = plannerState.now,
                        tasks = plannerState.tasks,
                        expenses = list,
                        events = if (assistantState.status == AssistantStatus.READY) assistantState.events else null,
                        waiting = plannerState.waiting,
                        budgetAlerts = budgetAlerts,
                        demo = plannerState.demo,
                        mailSuggestions = if (gmailState.scanned && gmailState.demo == plannerState.demo) gmailState.suggestions.size else null,
                    ),
                    actions = DashboardActions(
                        onNewTask = { navController.navigate(Routes.task(null)) },
                        onNewExpense = { navController.navigate(Routes.edit(null)) },
                        onAskAssistant = { openHub(HubTab.TODAY); startVoice() },
                        onNewReminder = {
                            val nextHour = java.time.LocalDateTime.now().plusHours(1).withMinute(0).withSecond(0).withNano(0)
                                .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                            plannerViewModel.startDraft(TaskItem(title = "", dueAt = nextHour))
                            navController.navigate(Routes.task(null, draft = true))
                        },
                        onOpenTask = { navController.navigate(Routes.task(it)) },
                        onToggleTask = plannerViewModel::setDone,
                        onOpenExpenses = { navController.navigateToTab(Routes.HOME) },
                        onOpenBudget = { navController.navigate(Routes.BUDGET) },
                        onOpenWaiting = { openHub(HubTab.WAITING) },
                        onOpenOpen = { openHub(HubTab.OPEN) },
                        onAddFromImage = { showImageIntake = true },
                        onOpenTasks = { openHub(HubTab.TASKS) },
                        onOpenGmail = { navController.navigate(Routes.GMAIL) },
                    ),
                )
            }
            composable(Routes.SETTINGS) {
                SettingsScreen(
                    theme = themeMode,
                    actions = SettingsActions(
                        onOpenAccounts = { navController.navigate(Routes.ASSISTANT_SETTINGS) },
                        onOpenBudget = { navController.navigate(Routes.BUDGET) },
                        onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                        onExport = ::exportCsv,
                        onImport = { importLauncher.launch(CSV_MIME_TYPES) },
                        onThemeChange = themeSettings::set,
                    ),
                )
            }
            composable(Routes.HOME) {
                ExpensesSection(Routes.HOME, navController) {
                HomeScreen(
                    expenses = list,
                    onExpenseClick = { navController.navigate(Routes.edit(it.id)) },
                    onShowAllClick = { navController.navigateToTab(Routes.EXPENSES) },
                    budgetAlerts = budgetAlerts,
                    onOpenBudget = { navController.navigate(Routes.BUDGET) },
                )
                }
            }
            composable(Routes.EXPENSES) {
                ExpensesSection(Routes.EXPENSES, navController) {
                ExpensesScreen(
                    expenses = list,
                    searchQuery = searchQuery,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onExpenseClick = { navController.navigate(Routes.edit(it.id)) },
                    onDelete = viewModel::delete,
                )
                }
            }
            composable(Routes.SUMMARY) {
                ExpensesSection(Routes.SUMMARY, navController) {
                    SummaryScreen(expenses = list, onOpenBudget = { navController.navigate(Routes.BUDGET) })
                }
            }
            composable(Routes.ASSISTANT) {
                fun calendar(): CalendarSnapshot? = calendarSnapshot()
                AssistantScreen(
                    state = assistantState,
                    planner = plannerState,
                    tab = hubTab,
                    onTabChange = { hubTab = it },
                    actions = HubActions(
                        onLoad = assistantViewModel::ensureLoaded,
                        onTick = { assistantViewModel.tick(); plannerViewModel.tick() },
                        onRefresh = assistantViewModel::refresh,
                        onOpenSettings = { navController.navigate(Routes.ASSISTANT_SETTINGS) },
                        onEnableDemo = { assistantViewModel.setDemoMode(true) },
                        onApprovePermission = { activity?.let(assistantViewModel::requestPermissionAgain) },
                        onSubmit = { plannerViewModel.submit(it, calendar()) },
                        onChoose = { plannerViewModel.choose(it, calendar()) },
                        onConfirm = plannerViewModel::confirm,
                        onCancelPending = plannerViewModel::cancelPending,
                        onEditPending = { if (plannerViewModel.editPending()) navController.navigate(Routes.task(null, draft = true)) },
                        onRemovePendingItem = plannerViewModel::removePendingItem,
                        onClearChat = plannerViewModel::clearChat,
                        onToggleTask = plannerViewModel::setDone,
                        onOpenTask = { navController.navigate(Routes.task(it)) },
                        onOpenList = { navController.navigate(Routes.list(it)) },
                        onAddList = plannerViewModel::addList,
                        onRenameList = plannerViewModel::renameList,
                        onDeleteList = plannerViewModel::deleteList,
                        onFixNotifications = ::fixNotifications,
                        onFixExactAlarms = { NotificationAccess.openExactAlarmSettings(context) },
                        onNewExpense = { navController.navigate(Routes.edit(null)) },
                        onNewUrgentTask = {
                            plannerViewModel.startDraft(TaskItem(title = "", priority = com.expensetracker.app.planner.model.Priority.HIGH))
                            navController.navigate(Routes.task(null, draft = true))
                        },
                        financeAlert = if (budgetAlerts.isEmpty()) null else {
                            { BudgetAlertCard(budgetAlerts) { navController.navigate(Routes.BUDGET) } }
                        },
                        onAddWaiting = plannerViewModel::addWaiting,
                        onAddOpen = plannerViewModel::addOpen,
                        onEditOpen = plannerViewModel::editOpen,
                        onMoveOpen = plannerViewModel::moveOpen,
                        onAcknowledgeTask = plannerViewModel::acknowledgeTask,
                        onWaitingDone = plannerViewModel::setWaitingDone,
                        onSetWaitingCheck = plannerViewModel::setWaitingCheck,
                        onDeleteWaiting = plannerViewModel::deleteWaiting,
                        onOpenGmail = { navController.navigate(Routes.GMAIL) },
                        onVoice = ::startVoice,
                        onWaitingReminder = { item ->
                            plannerViewModel.waitingToReminder(item)
                            navController.navigate(Routes.task(null, draft = true))
                        },
                    ),
                )
            }
            composable(
                route = Routes.TASK,
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("draft") { type = NavType.BoolType; defaultValue = false },
                ),
            ) { entry ->
                val id = entry.arguments?.getLong("id")?.takeIf { it >= 0 }
                val draft = entry.arguments?.getBoolean("draft") ?: false
                EditTaskScreen(
                    load = { plannerViewModel.loadForEdit(id, draft) },
                    onSave = { task -> plannerViewModel.saveTask(task) { navController.popBackStack() } },
                    onDelete = { task -> plannerViewModel.deleteTask(task) { navController.popBackStack() } },
                )
            }
            composable(
                route = Routes.LIST,
                arguments = listOf(navArgument("id") { type = NavType.LongType }),
            ) { entry ->
                val id = entry.arguments?.getLong("id")
                ListDetailScreen(
                    list = plannerState.lists.firstOrNull { it.id == id },
                    allItems = plannerState.items,
                    onAdd = { text -> id?.let { plannerViewModel.addItems(it, text) } },
                    onToggle = plannerViewModel::setItemDone,
                    onRename = plannerViewModel::renameItem,
                    onDelete = plannerViewModel::deleteItem,
                    onClearDone = { id?.let(plannerViewModel::clearDoneItems) },
                )
            }
            composable(Routes.GMAIL) {
                GmailScreen(
                    state = gmailState,
                    now = plannerState.now,
                    actions = GmailActions(
                        onEnter = gmailViewModel::refreshMode,
                        onScan = gmailViewModel::scan,
                        onConfirmConnect = gmailViewModel::confirmConnect,
                        onCancelConnect = gmailViewModel::cancelConnect,
                        onSearchChange = gmailViewModel::setSearch,
                        onSearch = gmailViewModel::runSearch,
                        onClearSearch = gmailViewModel::clearSearch,
                        onTab = gmailViewModel::setTab,
                        onOpen = gmailViewModel::open,
                        onCloseMessage = gmailViewModel::closeMessage,
                        onCreateTask = { suggestion ->
                            val m = suggestion.message
                            plannerViewModel.startDraft(
                                TaskItem(
                                    title = suggestion.title,
                                    dueAt = suggestion.dueAt,
                                    notes = "מתוך Gmail – מאת ${m.from}, נושא: ${m.subject}",
                                    category = if (suggestion.title.startsWith("לשלם")) BillReminders.CATEGORY else "",
                                )
                            )
                            navController.navigate(Routes.task(null, draft = true))
                        },
                        suggestionFor = gmailViewModel::suggestionFor,
                        onDismiss = gmailViewModel::dismiss,
                        onCompose = gmailViewModel::compose,
                        onReply = gmailViewModel::reply,
                        onEditDraft = gmailViewModel::editDraft,
                        onCancelDraft = gmailViewModel::cancelDraft,
                        onReviewDraft = gmailViewModel::reviewDraft,
                        onToggleSelected = gmailViewModel::toggleSelected,
                        onClearSelection = gmailViewModel::clearSelection,
                        onReviewTrash = gmailViewModel::reviewTrash,
                        onReviewTrashSelected = gmailViewModel::reviewTrashSelected,
                        onApprove = gmailViewModel::approveShown,
                        onCancelConfirm = gmailViewModel::cancelConfirm,
                        onDismissResult = gmailViewModel::dismissResult,
                        onDisconnect = gmailViewModel::disconnect,
                    ),
                )
            }
            composable(Routes.BUDGET) {
                val bills = remember(plannerState.tasks) { BillReminders.of(plannerState.tasks) }
                BudgetScreen(
                    lines = budgetLines,
                    categories = remember(list) { ExpenseCalculations.knownCategories(list) },
                    hasBills = bills.isNotEmpty(),
                    onSetBudget = viewModel::setBudget,
                    onRemoveBudget = viewModel::removeBudget,
                    onAddBill = {
                        val nineTomorrow = java.time.LocalDate.now().plusDays(1).atTime(9, 0)
                            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                        plannerViewModel.startDraft(
                            TaskItem(title = "", dueAt = nineTomorrow, category = BillReminders.CATEGORY, repeat = Repeat.MONTHLY)
                        )
                        navController.navigate(Routes.task(null, draft = true))
                    },
                    billRows = {
                        // The bill reminders are the assistant's tasks, drawn here by the shell.
                        val zone = remember { java.time.ZoneId.systemDefault() }
                        bills.forEachIndexed { i, task ->
                            if (i > 0) androidx.compose.material3.HorizontalDivider()
                            TaskRow(task, plannerState.now, zone, onToggle = { plannerViewModel.setDone(task, it) }, onClick = { navController.navigate(Routes.task(task.id)) })
                        }
                    },
                )
            }
            composable(Routes.SEARCH) {
                PersonalSearchScreen(
                    planner = plannerState,
                    expenses = remember(list) { FinanceExport.records(list) },
                    // Only events already read from a connected calendar (or demo events); null hides the calendar.
                    events = if (assistantState.status == AssistantStatus.READY) assistantState.events else null,
                    mail = gmailState.messages,
                    onOpen = { result ->
                        when {
                            result.taskId != null -> navController.navigate(Routes.task(result.taskId))
                            result.listId != null -> navController.navigate(Routes.list(result.listId))
                            result.expenseId != null -> navController.navigate(Routes.edit(result.expenseId))
                            result.waiting -> { hubTab = HubTab.WAITING; navController.popBackStack() }
                        }
                    },
                )
            }
            composable(Routes.ASSISTANT_SETTINGS) {
                AssistantSettingsScreen(
                    state = assistantState,
                    onConnectGoogle = assistantViewModel::connectGoogle,
                    onDisconnectGoogle = assistantViewModel::disconnectGoogle,
                    onConnectMicrosoft = { activity?.let(assistantViewModel::connectMicrosoft) },
                    onDisconnectMicrosoft = assistantViewModel::disconnectMicrosoft,
                    onDemoModeChange = assistantViewModel::setDemoMode,
                    onOpenPrivacy = { navController.navigate(Routes.PRIVACY) },
                    reminders = ReminderSettings(
                        canNotify = plannerState.canNotify,
                        canScheduleExact = plannerState.canScheduleExact,
                        onFixNotifications = ::fixNotifications,
                        onFixExactAlarms = { NotificationAccess.openExactAlarmSettings(context) },
                        onDeleteAll = plannerViewModel::deleteAllData,
                        digest = digestSettings,
                        onDigestChange = plannerViewModel::setDigestSettings,
                        gmailConnected = gmailState.connected,
                        onOpenGmail = { navController.navigate(Routes.GMAIL) },
                        sound = reminderSound,
                        onSoundChange = { reminderSound = it; ReminderSoundSettings.set(context, it) },
                    ),
                )
            }
            composable(Routes.PRIVACY) {
                PrivacyScreen()
            }
            composable(
                route = Routes.EDIT,
                arguments = listOf(navArgument("id") { type = NavType.LongType; defaultValue = -1L }),
            ) { entry ->
                val id = entry.arguments?.getLong("id")?.takeIf { it >= 0 }
                EditExpenseScreen(
                    expenseId = id,
                    loadExpense = viewModel::loadExpense,
                    knownCategories = remember(list) { ExpenseCalculations.knownCategories(list) },
                    onSave = { input -> viewModel.save(input, existingId = id) },
                    onDelete = viewModel::delete,
                    onDone = { navController.popBackStack() },
                )
            }
        }
        }
    }
    }
}

/** Reads the whole stream, refusing anything bigger than [limit] bytes. */
private fun readLimited(input: java.io.InputStream, limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (true) {
        val n = input.read(buffer)
        if (n < 0) break
        out.write(buffer, 0, n)
        if (out.size() > limit) throw IOException("file too large")
    }
    return out.toByteArray()
}

private tailrec fun android.content.Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** The segmented row above the three expense screens: overview, full list and summaries. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpensesSection(current: String, navController: NavHostController, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
        // Three pills in a glass track; the selected one has a gradient.
        val dark = com.expensetracker.app.ui.theme.LocalDarkTheme.current
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)
                .clip(CircleShape)
                .background(if (dark) androidx.compose.ui.graphics.Color(0x14FFFFFF) else androidx.compose.ui.graphics.Color(0xB3FFFFFF))
                .padding(4.dp),
        ) {
            expenseRoutes.forEach { (route, label) ->
                val isOn = current == route
                Box(
                    Modifier.weight(1f).clip(CircleShape)
                        .background(if (isOn) com.expensetracker.app.ui.theme.Gradients.tab else androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color.Transparent))
                        .selectable(selected = isOn, role = androidx.compose.ui.semantics.Role.Tab) { if (!isOn) navController.navigateToTab(route) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isOn) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        androidx.compose.foundation.layout.Box(Modifier.weight(1f)) { content() }
    }
}

/** Switch tabs without stacking up copies of the same screen. */
private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * The bottom navigation as a floating, rounded glass dock. The selected tab gets a gradient behind a filled icon;
 * the assistant's glows. A raised "+" button in the middle adds a task, a meeting or an expense.
 */
@Composable
private fun FloatingDock(
    selected: (Tab) -> Boolean,
    enabled: Boolean,
    onSelect: (Tab) -> Unit,
    onNewTask: () -> Unit,
    onNewMeeting: () -> Unit,
    onNewExpense: () -> Unit,
) {
    val dark = com.expensetracker.app.ui.theme.LocalDarkTheme.current
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(32.dp)
    // A soft fade behind the dock: lists that scroll on underneath dissolve into the background.
    val base = MaterialTheme.colorScheme.background
    Box(
        Modifier.fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(base.copy(alpha = 0f), base.copy(alpha = 0.85f), base)))
            .navigationBarsPadding().padding(start = 14.dp, end = 14.dp, bottom = 10.dp, top = 22.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Row(
            Modifier.fillMaxWidth().height(68.dp)
                .shadow(16.dp, shape, ambientColor = androidx.compose.ui.graphics.Color(0x336366F1), spotColor = androidx.compose.ui.graphics.Color(0x336366F1))
                .clip(shape)
                .background(if (dark) androidx.compose.ui.graphics.Color(0xE6111827) else androidx.compose.ui.graphics.Color(0xE6FFFFFF))
                .border(1.dp, if (dark) androidx.compose.ui.graphics.Color(0x26FFFFFF) else androidx.compose.ui.graphics.Color(0xFFFFFFFF), shape)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.take(2).forEach { DockItem(it, selected(it), enabled, Modifier.weight(1f)) { onSelect(it) } }
            Box(Modifier.width(72.dp))
            tabs.drop(2).forEach { DockItem(it, selected(it), enabled, Modifier.weight(1f)) { onSelect(it) } }
        }
        AddButton(enabled, onNewTask, onNewMeeting, onNewExpense, Modifier.padding(bottom = 30.dp))
    }
}

@Composable
private fun DockItem(tab: Tab, selected: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val isAssistant = tab.route == Routes.ASSISTANT
    val progress by androidx.compose.animation.core.animateFloatAsState(
        if (selected) 1f else 0f, androidx.compose.animation.core.spring(dampingRatio = 0.7f, stiffness = 500f), label = "dock",
    )
    val brush = if (isAssistant) com.expensetracker.app.ui.theme.Gradients.assistant else com.expensetracker.app.ui.theme.Gradients.tab
    val glow = if (isAssistant) androidx.compose.ui.graphics.Color(0xAA9333EA) else androidx.compose.ui.graphics.Color(0x664F46E5)
    Column(
        modifier.fillMaxHeight()
            .selectable(selected = selected, enabled = enabled, role = androidx.compose.ui.semantics.Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.size(width = 52.dp, height = 32.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer { scaleX = 0.6f + 0.4f * progress; scaleY = 0.6f + 0.4f * progress; alpha = progress }
                    .shadow(if (selected) 10.dp else 0.dp, CircleShape, ambientColor = glow, spotColor = glow)
                    .background(brush, CircleShape),
            )
            Icon(
                if (selected) tab.icon else tab.outlinedIcon,
                contentDescription = null,
                tint = if (selected) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp),
            )
        }
        Text(
            tab.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** The raised "+" in the middle of the dock: a coral gradient with a soft glow, opening a small menu. */
@Composable
private fun AddButton(enabled: Boolean, onNewTask: () -> Unit, onNewMeeting: () -> Unit, onNewExpense: () -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    val turn by androidx.compose.animation.core.animateFloatAsState(if (open) 45f else 0f, label = "plus")
    Box(modifier) {
        Box(
            Modifier.size(60.dp)
                .shadow(18.dp, CircleShape, ambientColor = androidx.compose.ui.graphics.Color(0xCCF43F5E), spotColor = androidx.compose.ui.graphics.Color(0xCCF43F5E))
                .background(com.expensetracker.app.ui.theme.Gradients.coral, CircleShape)
                .border(3.dp, androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f), CircleShape)
                .then(if (enabled) Modifier.pressable({ open = true }, role = androidx.compose.ui.semantics.Role.Button) else Modifier)
                .semantics { contentDescription = "הוספה מהירה" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White,
                modifier = Modifier.size(30.dp).graphicsLayer { rotationZ = turn })
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp)) {
            DropdownMenuItem(text = { Text("משימה") }, leadingIcon = { Icon(Icons.Filled.Check, null) }, onClick = { open = false; onNewTask() })
            DropdownMenuItem(text = { Text("פגישה") }, leadingIcon = { Icon(Icons.Filled.DateRange, null) }, onClick = { open = false; onNewMeeting() })
            DropdownMenuItem(text = { Text("הוצאה") }, leadingIcon = { Icon(Icons.Filled.WalletIcon, null) }, onClick = { open = false; onNewExpense() })
        }
    }
}

/** A floating action with a gradient, a soft glow and its label. */
@Composable
private fun GradientFab(label: String, onClick: () -> Unit) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    Row(
        Modifier.shadow(14.dp, shape, ambientColor = androidx.compose.ui.graphics.Color(0x884F46E5), spotColor = androidx.compose.ui.graphics.Color(0x884F46E5))
            .clip(shape)
            .background(com.expensetracker.app.ui.theme.Gradients.sapphire)
            .pressable(onClick, role = androidx.compose.ui.semantics.Role.Button)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, tint = androidx.compose.ui.graphics.Color.White)
        Text(label, style = MaterialTheme.typography.labelLarge, color = androidx.compose.ui.graphics.Color.White)
    }
}

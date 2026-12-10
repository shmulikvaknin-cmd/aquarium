package com.expensetracker.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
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
import com.expensetracker.app.planner.ui.EditTaskScreen
import com.expensetracker.app.planner.ui.ListDetailScreen
import com.expensetracker.app.planner.ui.PersonalSearchScreen
import com.expensetracker.app.finance.BudgetCheck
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

/** Files bigger than this are refused, so a wrong file can't use up the phone's memory. */
private const val MAX_IMPORT_BYTES = 5 * 1024 * 1024

/** File types offered in the picker. Phones label CSV files differently, so a few are listed. */
private val CSV_MIME_TYPES = arrayOf(
    "text/csv", "text/comma-separated-values", "application/csv", "text/plain", "application/vnd.ms-excel",
)

private object Routes {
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

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab(Routes.HOME, "ראשי", Icons.Filled.Home),
    Tab(Routes.EXPENSES, "הוצאות", Icons.AutoMirrored.Filled.List),
    Tab(Routes.SUMMARY, "סיכומים", Icons.Filled.BarChartIcon),
    Tab(Routes.ASSISTANT, "עוזר", Icons.Filled.DateRange),
)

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
    val budgets by plannerViewModel.budgets.collectAsStateWithLifecycle()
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when {
                            isEditScreen && editingExisting -> "עריכת הוצאה"
                            isEditScreen -> "הוספת הוצאה"
                            route == Routes.EXPENSES -> "כל ההוצאות"
                            route == Routes.SUMMARY -> "סיכומים"
                            isAssistant -> "עוזר אישי"
                            route == Routes.ASSISTANT_SETTINGS -> "הגדרות העוזר"
                            route == Routes.PRIVACY -> "פרטיות"
                            route == Routes.TASK -> if (isNewTask) "משימה חדשה" else "עריכת משימה"
                            route == Routes.LIST -> openListName ?: "רשימה"
                            route == Routes.SEARCH -> "חיפוש"
                            route == Routes.BUDGET -> "תקציב וחשבונות"
                            route == Routes.GMAIL -> "הצעות מ-Gmail"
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
                    } else if (!isSubScreen) {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "אפשרויות נוספות")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("ייצוא לקובץ CSV") },
                                onClick = {
                                    menuOpen = false
                                    if (expenses.isNullOrEmpty()) viewModel.showMessage("אין הוצאות לייצוא.")
                                    else exportLauncher.launch("expenses-${LocalDate.now()}.csv")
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
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { navController.navigateToTab(tab.route) },
                            // The screens are added once expenses finish loading; switching tabs before that would crash.
                            enabled = expenses != null,
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            // Shown once expenses have loaded: before that the edit screen does not exist yet.
            if (!isSubScreen && route != Routes.SUMMARY && !isAssistant && expenses != null) {
                ExtendedFloatingActionButton(
                    onClick = { navController.navigate(Routes.edit(null)) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("הוצאה חדשה") },
                )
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

        NavHost(
            navController = navController,
            startDestination = Routes.HOME,
            // Edge-to-edge ignores adjustResize, so lift the content above the keyboard.
            // consumeWindowInsets avoids adding the bottom bar's height twice.
            modifier = Modifier.padding(padding).consumeWindowInsets(padding).imePadding(),
        ) {
            composable(Routes.HOME) {
                HomeScreen(
                    expenses = list,
                    onExpenseClick = { navController.navigate(Routes.edit(it.id)) },
                    onShowAllClick = { navController.navigateToTab(Routes.EXPENSES) },
                    budgetAlerts = budgetAlerts,
                    onOpenBudget = { navController.navigate(Routes.BUDGET) },
                )
            }
            composable(Routes.EXPENSES) {
                ExpensesScreen(
                    expenses = list,
                    searchQuery = searchQuery,
                    onSearchQueryChange = viewModel::onSearchQueryChange,
                    onExpenseClick = { navController.navigate(Routes.edit(it.id)) },
                    onDelete = viewModel::delete,
                )
            }
            composable(Routes.SUMMARY) {
                SummaryScreen(expenses = list, onOpenBudget = { navController.navigate(Routes.BUDGET) })
            }
            composable(Routes.ASSISTANT) {
                // Calendar events already read, for questions such as "מה יש לי היום?". Null when none are available.
                fun calendar(): CalendarSnapshot? {
                    val window = assistantState.window
                    return if (assistantState.status == AssistantStatus.READY && window != null) {
                        CalendarSnapshot(assistantState.events, window)
                    } else null
                }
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
                        onOpenBudget = { navController.navigate(Routes.BUDGET) },
                        budgetAlerts = budgetAlerts,
                        onAddWaiting = plannerViewModel::addWaiting,
                        onWaitingDone = plannerViewModel::setWaitingDone,
                        onSetWaitingCheck = plannerViewModel::setWaitingCheck,
                        onDeleteWaiting = plannerViewModel::deleteWaiting,
                        onOpenGmail = { navController.navigate(Routes.GMAIL) },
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
                    onEnter = gmailViewModel::refreshMode,
                    onScan = gmailViewModel::scan,
                    onCreateTask = { suggestion ->
                        val m = suggestion.message
                        plannerViewModel.startDraft(
                            TaskItem(
                                title = suggestion.title,
                                dueAt = suggestion.dueAt,
                                notes = "מתוך Gmail – מאת ${m.from}, נושא: ${m.subject}",
                                category = if (suggestion.title.startsWith("לשלם")) BudgetCheck.BILLS_CATEGORY else "",
                            )
                        )
                        navController.navigate(Routes.task(null, draft = true))
                    },
                    onDismiss = gmailViewModel::dismiss,
                    onDisconnect = gmailViewModel::disconnect,
                )
            }
            composable(Routes.BUDGET) {
                BudgetScreen(
                    lines = budgetLines,
                    categories = remember(list) { ExpenseCalculations.knownCategories(list) },
                    bills = BudgetCheck.bills(plannerState.tasks),
                    now = plannerState.now,
                    onSetBudget = plannerViewModel::setBudget,
                    onRemoveBudget = plannerViewModel::removeBudget,
                    onAddBill = {
                        val nineTomorrow = java.time.LocalDate.now().plusDays(1).atTime(9, 0)
                            .atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                        plannerViewModel.startDraft(
                            TaskItem(title = "", dueAt = nineTomorrow, category = BudgetCheck.BILLS_CATEGORY, repeat = Repeat.MONTHLY)
                        )
                        navController.navigate(Routes.task(null, draft = true))
                    },
                    onOpenTask = { navController.navigate(Routes.task(it)) },
                    onToggleBill = plannerViewModel::setDone,
                )
            }
            composable(Routes.SEARCH) {
                PersonalSearchScreen(
                    planner = plannerState,
                    expenses = list,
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

/** Switch tabs without stacking up copies of the same screen. */
private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

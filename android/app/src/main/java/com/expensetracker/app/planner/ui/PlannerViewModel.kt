package com.expensetracker.app.planner.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.expensetracker.app.ExpenseApplication
import com.expensetracker.app.assistant.ui.ChatEntry
import com.expensetracker.app.bridge.FinanceSnapshot
import com.expensetracker.app.planner.command.CalendarSnapshot
import com.expensetracker.app.planner.command.ClarifyOption
import com.expensetracker.app.planner.command.CommandAgent
import com.expensetracker.app.planner.command.CommandContext
import com.expensetracker.app.planner.command.CommandOutcome
import com.expensetracker.app.planner.command.CommandParser
import com.expensetracker.app.planner.command.CommandCorrection
import com.expensetracker.app.planner.command.ParsedCommand
import com.expensetracker.app.planner.command.PlannedAction
import com.expensetracker.app.planner.waiting.WaitingItem
import com.expensetracker.app.planner.waiting.WaitingRepository
import com.expensetracker.app.planner.waiting.WaitingRules
import com.expensetracker.app.planner.open.OpenDraft
import com.expensetracker.app.planner.open.OpenEntry
import com.expensetracker.app.planner.open.OpenGroup
import com.expensetracker.app.planner.open.OpenSource
import com.expensetracker.app.planner.data.DigestSettings
import com.expensetracker.app.planner.data.DigestSettingsStore
import com.expensetracker.app.planner.data.PlannerRepository
import com.expensetracker.app.planner.notify.DigestNotifier
import com.expensetracker.app.planner.logic.PlannerFormat
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import java.time.LocalDate as Day
import java.time.ZoneId

/** A command waiting for the user: approve what was understood, or answer a question. */
sealed interface PendingCommand {
    /** [original] is the command that led here, so "לא בארבע, בחמש" can correct it. */
    data class Confirm(val action: PlannedAction, val summary: String, val original: String = "") : PendingCommand
    data class Clarify(val original: String, val question: String, val options: List<ClarifyOption>, val prefix: String) : PendingCommand
}

data class PlannerUiState(
    val loaded: Boolean = false,
    val tasks: List<TaskItem> = emptyList(),
    val lists: List<PersonalList> = emptyList(),
    val items: List<ListItem> = emptyList(),
    val demo: Boolean = false,
    val chat: List<ChatEntry> = emptyList(),
    val pending: PendingCommand? = null,
    val canNotify: Boolean = true,
    val canScheduleExact: Boolean = true,
    /** Refreshed every minute, so "overdue" stays right while the screen is open. */
    val now: Long = System.currentTimeMillis(),
    /** "ממתין לתשובה" (stage 4). */
    val waiting: List<WaitingItem> = emptyList(),
) {
    /** Open tasks with a reminder time: the ones that need notifications. */
    val hasOpenReminders: Boolean get() = tasks.any { !it.done && it.dueAt != null }
}

private data class LocalState(
    val chat: List<ChatEntry> = emptyList(),
    val pending: PendingCommand? = null,
    val canNotify: Boolean = true,
    val canScheduleExact: Boolean = true,
    val now: Long = System.currentTimeMillis(),
)

/**
 * Tasks, lists and the command box. Commands are understood on the phone by [CommandAgent]; anything that
 * changes data waits in [PlannerUiState.pending] until the user approves it.
 */
class PlannerViewModel(
    private val repository: PlannerRepository,
    /** The expenses, read-only, through the bridge. Used only to answer questions. */
    finance: Flow<FinanceSnapshot>,
    demoMode: StateFlow<Boolean>,
    private val digestStore: DigestSettingsStore? = null,
    private val waitingRepository: WaitingRepository? = null,
    private val scheduleDigests: (DigestSettings) -> Unit = {},
    /** Set by the app shell: deletes the budgets too when the user deletes all data in Settings. */
    private val deleteOtherData: suspend () -> Unit = {},
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : ViewModel() {

    // ---- Waiting for a reply ----

    fun addWaiting(who: String, what: String, checkAt: Long?) {
        val repo = waitingRepository ?: return
        if (who.isBlank() && what.isBlank()) return
        viewModelScope.launch {
            repo.add(WaitingItem(who = who, what = what.ifBlank { "תשובה" }, checkAt = checkAt))
            messageChannel.send("נוסף לרשימת \"ממתין לתשובה\".")
        }
    }

    fun setWaitingDone(item: WaitingItem, done: Boolean) {
        viewModelScope.launch { waitingRepository?.setDone(item, done) }
    }

    fun setWaitingCheck(item: WaitingItem, checkAt: Long?) {
        viewModelScope.launch { waitingRepository?.update(item.copy(checkAt = checkAt)) }
    }

    fun deleteWaiting(item: WaitingItem) {
        viewModelScope.launch {
            waitingRepository?.delete(item)
            messageChannel.send("הפריט נמחק.")
        }
    }

    // ---- "מה פתוח" ----

    /** Adds an open item: a task when it needs the user, a waiting item when a reply is awaited. */
    fun addOpen(draft: OpenDraft) {
        if (draft.title.isBlank()) return
        viewModelScope.launch {
            when (draft.group) {
                OpenGroup.WAITING -> waitingRepository?.add(
                    WaitingItem(who = "", what = draft.title.trim(), checkAt = draft.dueAt,
                        amountAgorot = draft.amountAgorot, nextStep = draft.nextStep.trim())
                )
                else -> repository.saveTask(
                    TaskItem(title = draft.title.trim(), dueAt = draft.dueAt, amountAgorot = draft.amountAgorot,
                        nextStep = draft.nextStep.trim(), done = draft.group == OpenGroup.CLOSED,
                        completedAt = if (draft.group == OpenGroup.CLOSED) clock() else null)
                )
            }
            messageChannel.send("נוסף ל\"מה פתוח\".")
        }
    }

    /** Edits title, date, amount and next step of an open item, in place. */
    fun editOpen(entry: OpenEntry, draft: OpenDraft) {
        if (draft.title.isBlank()) return
        viewModelScope.launch {
            when (entry.source) {
                OpenSource.TASK -> entry.task?.let {
                    repository.saveTask(it.copy(title = draft.title.trim(), dueAt = draft.dueAt,
                        amountAgorot = draft.amountAgorot, nextStep = draft.nextStep.trim()))
                }
                OpenSource.WAITING -> entry.waiting?.let {
                    waitingRepository?.update(it.copy(what = draft.title.trim(), who = "", checkAt = draft.dueAt,
                        amountAgorot = draft.amountAgorot, nextStep = draft.nextStep.trim()))
                }
            }
        }
    }

    /** Moves an item between groups. Between "צריך אותי" and "ממתין לתשובה" the row changes kind, keeping its details. */
    fun moveOpen(entry: OpenEntry, to: OpenGroup) {
        if (entry.group == to) return
        viewModelScope.launch {
            when {
                to == OpenGroup.CLOSED -> applyOpenDone(entry, true)
                entry.group == OpenGroup.CLOSED -> {
                    val reopened = when (entry.source) {
                        OpenSource.TASK -> entry.task?.let { repository.setDone(it, false) }
                        OpenSource.WAITING -> entry.waiting?.let { waitingRepository?.setDone(it, false) }
                    }
                    if ((entry.source == OpenSource.TASK && to == OpenGroup.WAITING) ||
                        (entry.source == OpenSource.WAITING && to == OpenGroup.NEEDS_ME)
                    ) {
                        val fresh = when (entry.source) {
                            OpenSource.TASK -> entry.copy(task = reopened as? TaskItem ?: entry.task?.copy(done = false))
                            OpenSource.WAITING -> entry.copy(waiting = entry.waiting?.copy(done = false, doneAt = null))
                        }
                        convertOpen(fresh, to)
                    }
                }
                else -> convertOpen(entry, to)
            }
        }
    }

    private suspend fun convertOpen(entry: OpenEntry, to: OpenGroup) {
        when (entry.source) {
            OpenSource.TASK -> entry.task?.let { task ->
                waitingRepository?.add(WaitingItem(who = "", what = task.title, notes = task.notes, checkAt = task.dueAt,
                    amountAgorot = task.amountAgorot, nextStep = task.nextStep))
                repository.deleteTask(task)
            }
            OpenSource.WAITING -> entry.waiting?.let { item ->
                repository.saveTask(TaskItem(title = item.title, notes = item.notes, dueAt = item.checkAt,
                    amountAgorot = item.amountAgorot, nextStep = item.nextStep))
                waitingRepository?.delete(item)
            }
        }
    }

    fun setOpenDone(entry: OpenEntry, done: Boolean) {
        viewModelScope.launch { applyOpenDone(entry, done) }
    }

    private suspend fun applyOpenDone(entry: OpenEntry, done: Boolean) {
        when (entry.source) {
            OpenSource.TASK -> entry.task?.let { repository.setDone(it, done) }
            OpenSource.WAITING -> entry.waiting?.let { waitingRepository?.setDone(it, done) }
        }
    }

    /** Saves a confirmed item read from an image, as an event, task or reminder. Expenses go through the shell. */
    fun saveFromImage(request: com.expensetracker.app.planner.image.ImageSaveRequest) {
        if (request.title.isBlank()) return
        viewModelScope.launch {
            val meeting = request.saveAs == com.expensetracker.app.planner.image.ImageSaveAs.EVENT
            repository.saveTask(
                TaskItem(
                    title = request.title, dueAt = request.dueAt,
                    endAt = if (meeting && request.dueAt != null) request.dueAt + 60 * 60_000L else null,
                    kind = if (meeting) com.expensetracker.app.planner.model.TaskKind.MEETING
                    else com.expensetracker.app.planner.model.TaskKind.TASK,
                    address = request.place, amountAgorot = request.amountAgorot,
                    notes = "נוסף מתמונה",
                )
            )
            messageChannel.send(
                when (request.saveAs) {
                    com.expensetracker.app.planner.image.ImageSaveAs.EVENT -> "האירוע נשמר באפליקציה."
                    com.expensetracker.app.planner.image.ImageSaveAs.REMINDER -> "התזכורת נשמרה."
                    else -> "המשימה נשמרה."
                }
            )
            if (request.dueAt != null) promptIfNotificationsOff()
        }
    }

    /** "אישרתי" inside the app, for an acknowledgement reminder. */
    fun acknowledgeTask(task: TaskItem) {
        viewModelScope.launch {
            repository.acknowledge(task)
            messageChannel.send("אושר. התזכורות על זה ייפסקו.")
        }
    }

    /** Opens the editor with a reminder to check on [item]; it is saved only if the user presses "שמירה". */
    fun waitingToReminder(item: WaitingItem) {
        val nineTomorrow = Day.now(zone()).plusDays(1).atTime(9, 0).atZone(zone()).toInstant().toEpochMilli()
        startDraft(WaitingRules.toReminder(item, nineTomorrow))
    }

    /** Opens the task editor with [task] filled in (for example a new monthly bill reminder). Nothing is saved yet. */
    fun startDraft(task: TaskItem) { draft = task }

    /** Morning brief and evening review notifications (off until the user turns them on). */
    val digestSettings: StateFlow<DigestSettings> = digestStore?.settings ?: MutableStateFlow(DigestSettings())

    fun setDigestSettings(value: DigestSettings) {
        val turnedOn = (value.morningOn && !digestSettings.value.morningOn) || (value.eveningOn && !digestSettings.value.eveningOn)
        digestStore?.update(value)
        scheduleDigests(value)
        if (turnedOn) {
            refreshPermissions()
            if (!local.value.canNotify) notificationPromptChannel.trySend(Unit)
        }
    }

    private val local = MutableStateFlow(LocalState(now = clock()))

    val state: StateFlow<PlannerUiState> = combine(
        combine(repository.tasks, repository.lists, repository.items, demoMode, local) { tasks, lists, items, demo, l ->
            PlannerUiState(
                loaded = true, tasks = tasks, lists = lists, items = items, demo = demo, chat = l.chat, pending = l.pending,
                canNotify = l.canNotify, canScheduleExact = l.canScheduleExact, now = l.now,
            )
        },
        waitingRepository?.items ?: kotlinx.coroutines.flow.flowOf(emptyList()),
    ) { s, waiting -> s.copy(waiting = waiting) }.stateIn(viewModelScope, SharingStarted.Eagerly, PlannerUiState())

    private val latestFinance = finance.stateIn(viewModelScope, SharingStarted.Eagerly, FinanceSnapshot.EMPTY)

    private val messageChannel = Channel<String>(Channel.BUFFERED)
    /** Short messages for the snackbar. */
    val messages = messageChannel.receiveAsFlow()

    private val notificationPromptChannel = Channel<Unit>(Channel.CONFLATED)
    /** A reminder was saved while notifications are off: explain and offer to turn them on. */
    val notificationPrompts = notificationPromptChannel.receiveAsFlow()

    private val showChatChannel = Channel<Unit>(Channel.CONFLATED)
    /** An answer was added to the conversation (shown in the "היום" tab). */
    val showChat = showChatChannel.receiveAsFlow()

    /** A task from a command, opened in the edit screen before saving. */
    private var draft: TaskItem? = null
    private var promptedThisSession = false

    init {
        refreshPermissions()
        viewModelScope.launch {
            repository.ensureDefaultLists()
            // Alarms are lost when the app is force-stopped; setting them again is cheap.
            repository.rescheduleAll()
            scheduleDigests(digestSettings.value)
        }
    }

    fun tick() = local.update { it.copy(now = clock()) }

    fun refreshPermissions() = local.update {
        it.copy(canNotify = repository.canNotify(), canScheduleExact = repository.canScheduleExact())
    }

    // ---- Commands ----

    fun submit(text: String, calendar: CalendarSnapshot?) {
        val typed = text.trim()
        if (typed.isEmpty()) return
        val pending = local.value.pending
        addChat(ChatEntry(true, typed))
        // "לא בארבע, בחמש": correct the command waiting for approval or for an answer, then show it again.
        val original = when (pending) {
            is PendingCommand.Confirm -> pending.original
            is PendingCommand.Clarify -> pending.original
            null -> ""
        }
        if (original.isNotEmpty() && CommandCorrection.looksLikeCorrection(typed)) {
            val corrected = CommandCorrection.apply(original, typed)
            if (corrected != null) run(corrected, calendar)
            else answerKeepingPending("לא מצאתי את החלק הזה בבקשה. אפשר לכתוב אותה מחדש, או לנסח את התיקון כמו: \"לא בארבע, בחמש\".")
            return
        }
        // A short answer to a question continues the original command; a whole new command starts over.
        val command = if (pending is PendingCommand.Clarify && isAnswer(typed)) pending.original + pending.prefix + typed else typed
        run(command, calendar)
    }

    fun choose(option: ClarifyOption, calendar: CalendarSnapshot?) {
        addChat(ChatEntry(true, option.label))
        run(option.followUp, calendar)
    }

    private fun isAnswer(typed: String): Boolean {
        val today = Day.now(zone())
        return CommandParser.parse(typed, today) == ParsedCommand.Unknown
    }

    private fun run(command: String, calendar: CalendarSnapshot?) {
        val s = state.value
        val ctx = CommandContext(
            now = clock(), tasks = s.tasks, lists = s.lists, items = s.items,
            expenses = latestFinance.value.records, calendar = calendar, budgetAnswer = latestFinance.value.budgetAnswer,
        )
        when (val outcome = CommandAgent(zone()).handle(command, ctx)) {
            is CommandOutcome.Answer -> answer(outcome.text)
            is CommandOutcome.NotUnderstood -> answer(outcome.text)
            is CommandOutcome.Confirm -> local.update { it.copy(pending = PendingCommand.Confirm(outcome.action, outcome.summary, command)) }
            is CommandOutcome.Clarify -> local.update {
                it.copy(pending = PendingCommand.Clarify(command, outcome.question, outcome.options, outcome.freeTextPrefix))
            }
        }
    }

    /** A reply that leaves the pending command as it is, so it can still be approved or corrected. */
    private fun answerKeepingPending(text: String) {
        addChat(ChatEntry(false, text))
        showChatChannel.trySend(Unit)
    }

    private fun answer(text: String) {
        local.update { it.copy(pending = null) }
        addChat(ChatEntry(false, text))
        showChatChannel.trySend(Unit)
    }

    /** "אישור": carries out the pending action. */
    fun confirm() {
        val pending = local.value.pending as? PendingCommand.Confirm ?: return
        local.update { it.copy(pending = null) }
        viewModelScope.launch {
            val done = repository.perform(pending.action)
            addChat(ChatEntry(false, "✓ $done"))
            messageChannel.send(done)
            if (pending.action is PlannedAction.AddTask && pending.action.task.dueAt != null) promptIfNotificationsOff()
        }
    }

    fun cancelPending() {
        val pending = local.value.pending ?: return
        local.update { it.copy(pending = null) }
        if (pending is PendingCommand.Confirm) addChat(ChatEntry(false, "בוטל. שום דבר לא נשמר."))
    }

    /** "עריכה": opens the edit screen with what was understood, before anything is saved. */
    fun editPending(): Boolean {
        val pending = local.value.pending as? PendingCommand.Confirm ?: return false
        val action = pending.action as? PlannedAction.AddTask ?: return false
        draft = action.task
        local.update { it.copy(pending = null) }
        return true
    }

    /** Removes one item from a pending "add to list" before approving it. */
    fun removePendingItem(index: Int) {
        val pending = local.value.pending as? PendingCommand.Confirm ?: return
        val action = pending.action as? PlannedAction.AddListItems ?: return
        val items = action.items.filterIndexed { i, _ -> i != index }
        if (items.isEmpty()) {
            cancelPending()
            return
        }
        val summary = (if (action.listId == null) "אצור את הרשימה \"${action.listName}\" ואוסיף:\n" else "להוסיף לרשימת ${action.listName}:\n") +
            items.joinToString("\n") { "• $it" }
        local.update { it.copy(pending = pending.copy(action = action.copy(items = items), summary = summary)) }
    }

    fun clearChat() = local.update { it.copy(chat = emptyList()) }

    private fun addChat(entry: ChatEntry) = local.update { it.copy(chat = (it.chat + entry).takeLast(MAX_CHAT)) }

    // ---- Tasks ----

    /** The task to show in the edit screen: a command's draft, an existing task, or a new empty one. */
    suspend fun loadForEdit(id: Long?, fromDraft: Boolean): TaskItem =
        (if (fromDraft) draft.also { draft = null } else null)
            ?: id?.let { repository.task(it) }
            ?: TaskItem(title = "")

    fun saveTask(task: TaskItem, onSaved: () -> Unit) {
        if (task.title.isBlank()) return
        viewModelScope.launch {
            repository.saveTask(task)
            messageChannel.send(if (task.dueAt != null) "התזכורת נשמרה." else "המשימה נשמרה.")
            onSaved()
            if (task.dueAt != null && !task.done) promptIfNotificationsOff()
        }
    }

    fun setDone(task: TaskItem, done: Boolean) {
        viewModelScope.launch {
            val updated = repository.setDone(task, done)
            if (done && task.repeat != Repeat.NONE && updated.dueAt != null) {
                messageChannel.send("בוצע. הפעם הבאה: ${PlannerFormat.due(updated.dueAt, clock(), zone())}")
            }
        }
    }

    fun deleteTask(task: TaskItem, onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.deleteTask(task)
            messageChannel.send("המשימה נמחקה.")
            onDeleted()
        }
    }

    // ---- Lists ----

    fun addList(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            if (state.value.lists.any { it.name == clean }) messageChannel.send("כבר יש רשימה בשם \"$clean\".")
            else repository.addList(clean)
        }
    }

    fun renameList(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { repository.renameList(id, name) }
    }

    fun deleteList(list: PersonalList) {
        viewModelScope.launch {
            repository.deleteList(list.id)
            messageChannel.send("הרשימה \"${list.name}\" נמחקה.")
        }
    }

    /** Adds what was typed; commas add several items at once ("חלב, לחם"). */
    fun addItems(listId: Long, text: String) {
        val items = CommandParser.splitItems(text.trim())
        if (items.isEmpty()) return
        viewModelScope.launch { repository.addItems(listId, items) }
    }

    fun setItemDone(item: ListItem, done: Boolean) {
        viewModelScope.launch { repository.updateItem(item.copy(done = done)) }
    }

    fun renameItem(item: ListItem, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch { repository.updateItem(item.copy(text = text)) }
    }

    fun deleteItem(item: ListItem) {
        viewModelScope.launch { repository.deleteItem(item) }
    }

    fun clearDoneItems(listId: Long) {
        viewModelScope.launch { repository.clearDoneItems(listId) }
    }

    /** Settings: deletes every task and list. Expenses and calendar accounts are not touched. */
    fun deleteAllData() {
        viewModelScope.launch {
            repository.deleteAllData()
            deleteOtherData()
            local.update { it.copy(chat = emptyList(), pending = null) }
            messageChannel.send(
                if (state.value.demo) "נמחקו המשימות והרשימות השמורות. במצב הדגמה מוצגים עדיין נתוני הדוגמה."
                else "כל המשימות, הרשימות והתקציבים נמחקו מהטלפון."
            )
        }
    }

    private fun promptIfNotificationsOff() {
        refreshPermissions()
        if (state.value.demo || local.value.canNotify || promptedThisSession) return
        promptedThisSession = true
        notificationPromptChannel.trySend(Unit)
    }

    companion object {
        private const val MAX_CHAT = 40

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ExpenseApplication
                PlannerViewModel(
                    app.planner.repository, app.financeForAssistant, app.demoMode.enabled,
                    digestStore = app.planner.digestSettings,
                    waitingRepository = app.planner.waiting,
                    scheduleDigests = { DigestNotifier.schedule(app, it) },
                    deleteOtherData = app::deleteBudgets,
                )
            }
        }
    }
}

package com.expensetracker.app.planner.data

import com.expensetracker.app.planner.command.PlannedAction
import com.expensetracker.app.planner.logic.DailyDigest
import com.expensetracker.app.planner.logic.PlannerSearch
import com.expensetracker.app.planner.logic.ReminderRules
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.notify.ReminderScheduler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.ZoneId

/**
 * The single entry point to tasks and lists. In demo mode everything goes to a separate in-memory store and no
 * alarm is set; the real data and alarms are not touched.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PlannerRepository(
    private val realStore: PlannerStore,
    private val scheduler: ReminderScheduler,
    private val demoMode: StateFlow<Boolean>,
    private val demoStoreFactory: () -> PlannerStore,
    private val defaultListsCreated: () -> Boolean,
    private val setDefaultListsCreated: (Boolean) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val waiting: com.expensetracker.app.planner.waiting.WaitingRepository? = null,
) {
    private var demoStore: PlannerStore? = null
    private val defaultsLock = Mutex()

    private fun demo(): PlannerStore = demoStore ?: demoStoreFactory().also { demoStore = it }
    private val isDemo get() = demoMode.value
    private val store get() = if (isDemo) demo() else realStore
    /** Alarms are only for real tasks. */
    private fun scheduleIfReal(task: TaskItem) { if (!isDemo) scheduler.schedule(task) }

    val tasks: Flow<List<TaskItem>> = demoMode.flatMapLatest { if (it) demo().tasks else realStore.tasks }
    val lists: Flow<List<PersonalList>> = demoMode.flatMapLatest { if (it) demo().lists else realStore.lists }
    val items: Flow<List<ListItem>> = demoMode.flatMapLatest { if (it) demo().items else realStore.items }

    fun canNotify() = scheduler.canNotify()
    fun canScheduleExact() = scheduler.canScheduleExact()

    /** Creates the starter lists (קניות, סידורים, עבודה, שיחות) once, on first use. */
    suspend fun ensureDefaultLists() = defaultsLock.withLock {
        if (defaultListsCreated()) return
        if (realStore.allLists().isEmpty()) {
            DEFAULT_LISTS.forEach { realStore.insertList(PersonalList(name = it, createdAt = clock())) }
        }
        setDefaultListsCreated(true)
    }

    // ---- Tasks ----

    suspend fun task(id: Long): TaskItem? = store.task(id)

    /** Always the real data, for notification actions. */
    suspend fun realTask(id: Long): TaskItem? = realStore.task(id)

    /** Inserts ([TaskItem.id] 0) or updates, and sets the reminder. Returns the id. */
    suspend fun saveTask(task: TaskItem): Long {
        val now = clock()
        val old = if (task.id != 0L) store.task(task.id) else null
        val prepared = ReminderRules.edited(old, task.copy(title = task.title.trim()), now)
            .let { if (it.createdAt == 0L) it.copy(createdAt = now) else it }
        val id = if (old == null) store.insertTask(prepared) else prepared.id.also { store.updateTask(prepared) }
        scheduleIfReal(prepared.copy(id = id))
        return id
    }

    suspend fun setDone(task: TaskItem, done: Boolean): TaskItem {
        val now = clock()
        val updated = if (done) ReminderRules.completed(task, now, zone()) else ReminderRules.reopened(task, now)
        store.updateTask(updated)
        scheduleIfReal(updated)
        return updated
    }

    suspend fun deleteTask(task: TaskItem) {
        store.deleteTask(task.id)
        if (!isDemo) scheduler.cancel(task.id)
    }

    /** Puts back a deleted task (undo). */
    suspend fun restoreTask(task: TaskItem) {
        val id = store.insertTask(task)
        scheduleIfReal(task.copy(id = id))
    }

    // ---- Called from notifications and after a restart. Always the real data. ----

    /** A reminder's alarm went off. Returns the task to show, or null when there is nothing to show. */
    suspend fun onReminderFired(taskId: Long): TaskItem? {
        val task = realStore.task(taskId) ?: return null
        if (task.done || task.dueAt == null) return null
        val now = clock()
        val fired = ReminderRules.fired(task, now, zone())
        realStore.updateTask(fired)
        scheduler.schedule(fired)
        return fired
    }

    suspend fun completeFromNotification(taskId: Long) {
        val task = realStore.task(taskId) ?: return
        val updated = ReminderRules.completed(task, clock(), zone())
        realStore.updateTask(updated)
        scheduler.schedule(updated)
    }

    /** "אישרתי" on a notification: stops the acknowledgement reminders, keeps the task open. */
    suspend fun acknowledgeFromNotification(taskId: Long) {
        val task = realStore.task(taskId) ?: return
        val updated = ReminderRules.acknowledged(task, clock())
        realStore.updateTask(updated)
        scheduler.schedule(updated)
    }

    /** "אישרתי" inside the app. */
    suspend fun acknowledge(task: TaskItem) {
        val updated = ReminderRules.acknowledged(task, clock())
        store.updateTask(updated)
        scheduleIfReal(updated)
    }

    suspend fun snoozeFromNotification(taskId: Long, minutes: Int) {
        val task = realStore.task(taskId) ?: return
        val updated = ReminderRules.snoozed(task, clock(), minutes)
        realStore.updateTask(updated)
        scheduler.schedule(updated)
    }

    /** Sets every alarm again (after a restart, an app update, or a change in the exact-alarm setting). */
    suspend fun rescheduleAll() {
        realStore.allTasks().forEach { scheduler.schedule(it) }
    }

    /** The text of a daily notification, from the real tasks (the calendar is not read in the background). */
    suspend fun digestText(morning: Boolean): String {
        val tasks = realStore.allTasks()
        val now = clock()
        return if (morning) DailyDigest.morningText(DailyDigest.morning(tasks, null, now, zone()), now, zone())
        else DailyDigest.eveningText(DailyDigest.evening(tasks, now, zone()))
    }

    // ---- Lists ----

    suspend fun addList(name: String): Long = store.insertList(PersonalList(name = name.trim(), createdAt = clock()))

    suspend fun renameList(id: Long, name: String) = store.renameList(id, name.trim())

    suspend fun deleteList(id: Long) = store.deleteList(id)

    suspend fun addItems(listId: Long, texts: List<String>) {
        val now = clock()
        val clean = texts.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isNotEmpty()) store.insertItems(clean.map { ListItem(listId = listId, text = it, createdAt = now) })
    }

    suspend fun updateItem(item: ListItem) = store.updateItem(item.copy(text = item.text.trim()))

    suspend fun deleteItem(item: ListItem) = store.deleteItem(item.id)

    suspend fun clearDoneItems(listId: Long) = store.deleteDoneItems(listId)

    // ---- Commands ----

    /** Carries out an action the user approved. Returns a short Hebrew confirmation. */
    suspend fun perform(action: PlannedAction): String = when (action) {
        is PlannedAction.AddTask -> {
            saveTask(action.task.copy(id = 0))
            when {
                action.task.isMeeting -> "הפגישה נשמרה באפליקציה (לא ביומן Google)."
                action.task.dueAt != null -> "התזכורת נשמרה."
                else -> "המשימה נשמרה."
            }
        }
        is PlannedAction.AddListItems -> {
            val existing = action.listId ?: PlannerSearch.findList(store.allLists(), action.listName)?.id
            val listId = existing ?: addList(action.listName)
            addItems(listId, action.items)
            val what = if (action.items.size == 1) "\"${action.items.first()}\" נוסף" else "${action.items.size} פריטים נוספו"
            "$what לרשימת ${action.listName}."
        }
        is PlannedAction.AddWaiting -> {
            checkNotNull(waiting).add(action.item)
            "נוסף לרשימת \"ממתין לתשובה\"."
        }
    }

    /** Deletes every task and list (real data, not expenses) and cancels their alarms. The starter lists return. */
    suspend fun deleteAllData() {
        realStore.allTasks().forEach { scheduler.cancel(it.id) }
        realStore.deleteAll()
        waiting?.deleteAll()
        setDefaultListsCreated(false)
        ensureDefaultLists()
    }

    companion object {
        val DEFAULT_LISTS = listOf("קניות", "סידורים", "עבודה", "שיחות")
    }
}

package com.expensetracker.app.planner

import com.expensetracker.app.planner.command.PlannedAction
import com.expensetracker.app.planner.data.InMemoryPlannerStore
import com.expensetracker.app.planner.data.PlannerRepository
import com.expensetracker.app.planner.model.Repeat
import com.expensetracker.app.planner.model.TaskItem
import com.expensetracker.app.planner.notify.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class PlannerRepositoryTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private fun at(text: String) = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()
    private var now = at("2026-12-10T10:00")

    private class FakeScheduler : ReminderScheduler {
        val scheduled = mutableListOf<Long>()
        val cancelled = mutableListOf<Long>()
        override fun schedule(task: TaskItem) { scheduled += task.id }
        override fun cancel(taskId: Long) { cancelled += taskId }
        override fun canNotify() = true
        override fun canScheduleExact() = true
    }

    private val real = InMemoryPlannerStore()
    private val demo = InMemoryPlannerStore()
    private val scheduler = FakeScheduler()
    private val demoMode = MutableStateFlow(false)
    private var defaultsCreated = false
    private val repository = PlannerRepository(
        realStore = real, scheduler = scheduler, demoMode = demoMode, demoStoreFactory = { demo },
        defaultListsCreated = { defaultsCreated }, setDefaultListsCreated = { defaultsCreated = it },
        clock = { now }, zone = { zone },
    )

    @Test
    fun starterListsAreCreatedOnce() = runBlocking {
        repository.ensureDefaultLists()
        repository.deleteList(real.allLists().first().id)
        repository.ensureDefaultLists()
        assertEquals(listOf("סידורים", "עבודה", "שיחות"), real.allLists().map { it.name })
    }

    @Test
    fun approvedCommandSavesAndSchedules() = runBlocking {
        repository.perform(PlannedAction.AddTask(TaskItem(title = "חשבונית", dueAt = at("2026-12-11T09:00"))))
        val saved = real.allTasks().single()
        assertEquals("חשבונית", saved.title)
        assertEquals(listOf(saved.id), scheduler.scheduled)
    }

    @Test
    fun listCommandCreatesMissingList() = runBlocking {
        val message = repository.perform(PlannedAction.AddListItems(null, "כלים", listOf("מברג", "פטיש")))
        assertEquals("2 פריטים נוספו לרשימת כלים.", message)
        val list = real.allLists().single()
        assertEquals("כלים", list.name)
    }

    @Test
    fun demoModeNeverTouchesRealDataOrAlarms() = runBlocking {
        demoMode.value = true
        repository.saveTask(TaskItem(title = "הדגמה", dueAt = at("2026-12-11T09:00")))
        assertTrue(real.allTasks().isEmpty())
        assertEquals(1, demo.allTasks().size)
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun notificationFlow() = runBlocking {
        val id = repository.saveTask(TaskItem(title = "ויטמין", dueAt = at("2026-12-10T10:00"), repeat = Repeat.DAILY))
        now = at("2026-12-10T10:00")
        val shown = repository.onReminderFired(id)
        assertNotNull(shown)
        assertEquals(now, shown!!.lastNotifiedAt)

        repository.completeFromNotification(id)
        assertEquals(at("2026-12-11T10:00"), real.task(id)!!.dueAt)

        repository.snoozeFromNotification(id, 10)
        assertEquals(at("2026-12-10T10:10"), real.task(id)!!.snoozedUntil)
    }

    @Test
    fun firedReminderForDeletedOrDoneTaskShowsNothing() = runBlocking {
        assertNull(repository.onReminderFired(999))
        val id = repository.saveTask(TaskItem(title = "x", dueAt = at("2026-12-10T11:00")))
        repository.setDone(real.task(id)!!, true)
        assertNull(repository.onReminderFired(id))
    }

    @Test
    fun deleteAllRemovesTasksAndCancelsAlarms() = runBlocking {
        val id = repository.saveTask(TaskItem(title = "x", dueAt = at("2026-12-11T09:00")))
        repository.addItems(repository.addList("קניות"), listOf("חלב"))
        repository.deleteAllData()
        assertTrue(real.allTasks().isEmpty())
        assertTrue(scheduler.cancelled.contains(id))
        // Only the empty starter lists come back.
        assertEquals(PlannerRepository.DEFAULT_LISTS, real.allLists().map { it.name })
    }
}

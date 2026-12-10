package com.expensetracker.app.planner.data

import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.TaskItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Where tasks and lists are kept: the database, or memory for demo mode. */
interface PlannerStore {
    val tasks: Flow<List<TaskItem>>
    val lists: Flow<List<PersonalList>>
    val items: Flow<List<ListItem>>

    suspend fun allTasks(): List<TaskItem>
    suspend fun task(id: Long): TaskItem?
    suspend fun insertTask(task: TaskItem): Long
    suspend fun updateTask(task: TaskItem)
    suspend fun deleteTask(id: Long)

    suspend fun allLists(): List<PersonalList>
    suspend fun insertList(list: PersonalList): Long
    suspend fun renameList(id: Long, name: String)
    suspend fun deleteList(id: Long)

    suspend fun insertItems(items: List<ListItem>)
    suspend fun updateItem(item: ListItem)
    suspend fun deleteItem(id: Long)
    suspend fun deleteDoneItems(listId: Long)

    suspend fun deleteAll()
}

/** The real data, in the app's Room database on the phone. */
class RoomPlannerStore(private val dao: PlannerDao) : PlannerStore {
    override val tasks = dao.observeTasks()
    override val lists = dao.observeLists()
    override val items = dao.observeItems()

    override suspend fun allTasks() = dao.allTasks()
    override suspend fun task(id: Long) = dao.task(id)
    override suspend fun insertTask(task: TaskItem) = dao.insertTask(task.copy(id = 0))
    override suspend fun updateTask(task: TaskItem) = dao.updateTask(task)
    override suspend fun deleteTask(id: Long) = dao.deleteTask(id)

    override suspend fun allLists() = dao.allLists()
    override suspend fun insertList(list: PersonalList) = dao.insertList(list.copy(id = 0))
    override suspend fun renameList(id: Long, name: String) = dao.renameList(id, name)
    override suspend fun deleteList(id: Long) = dao.deleteList(id)

    override suspend fun insertItems(items: List<ListItem>) = dao.insertItems(items.map { it.copy(id = 0) })
    override suspend fun updateItem(item: ListItem) = dao.updateItem(item)
    override suspend fun deleteItem(id: Long) = dao.deleteItem(id)
    override suspend fun deleteDoneItems(listId: Long) = dao.deleteDoneItems(listId)

    override suspend fun deleteAll() = dao.deleteAll()
}

/** Demo mode and tests: kept in memory only, gone when the app closes. */
class InMemoryPlannerStore(
    initialTasks: List<TaskItem> = emptyList(),
    initialLists: List<PersonalList> = emptyList(),
    initialItems: List<ListItem> = emptyList(),
) : PlannerStore {
    private val taskFlow = MutableStateFlow(initialTasks)
    private val listFlow = MutableStateFlow(initialLists)
    private val itemFlow = MutableStateFlow(initialItems)
    private var nextId = (initialTasks.map { it.id } + initialLists.map { it.id } + initialItems.map { it.id }).maxOrNull()?.plus(1) ?: 1L

    override val tasks: Flow<List<TaskItem>> = taskFlow
    override val lists: Flow<List<PersonalList>> = listFlow
    override val items: Flow<List<ListItem>> = itemFlow

    @Synchronized private fun newId() = nextId++

    override suspend fun allTasks() = taskFlow.value
    override suspend fun task(id: Long) = taskFlow.value.firstOrNull { it.id == id }
    override suspend fun insertTask(task: TaskItem): Long {
        val id = newId()
        taskFlow.update { it + task.copy(id = id) }
        return id
    }
    override suspend fun updateTask(task: TaskItem) = taskFlow.update { list -> list.map { if (it.id == task.id) task else it } }
    override suspend fun deleteTask(id: Long) = taskFlow.update { list -> list.filterNot { it.id == id } }

    override suspend fun allLists() = listFlow.value
    override suspend fun insertList(list: PersonalList): Long {
        val id = newId()
        listFlow.update { it + list.copy(id = id) }
        return id
    }
    override suspend fun renameList(id: Long, name: String) = listFlow.update { l -> l.map { if (it.id == id) it.copy(name = name) else it } }
    override suspend fun deleteList(id: Long) {
        itemFlow.update { l -> l.filterNot { it.listId == id } }
        listFlow.update { l -> l.filterNot { it.id == id } }
    }

    override suspend fun insertItems(items: List<ListItem>) = itemFlow.update { it + items.map { item -> item.copy(id = newId()) } }
    override suspend fun updateItem(item: ListItem) = itemFlow.update { l -> l.map { if (it.id == item.id) item else it } }
    override suspend fun deleteItem(id: Long) = itemFlow.update { l -> l.filterNot { it.id == id } }
    override suspend fun deleteDoneItems(listId: Long) = itemFlow.update { l -> l.filterNot { it.listId == listId && it.done } }

    override suspend fun deleteAll() {
        itemFlow.value = emptyList()
        listFlow.value = emptyList()
        taskFlow.value = emptyList()
    }
}

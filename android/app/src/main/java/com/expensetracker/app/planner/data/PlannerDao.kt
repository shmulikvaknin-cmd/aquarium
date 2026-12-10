package com.expensetracker.app.planner.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.TaskItem
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannerDao {

    @Query("SELECT * FROM tasks ORDER BY id")
    fun observeTasks(): Flow<List<TaskItem>>

    @Query("SELECT * FROM tasks ORDER BY id")
    suspend fun allTasks(): List<TaskItem>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun task(id: Long): TaskItem?

    @Insert
    suspend fun insertTask(task: TaskItem): Long

    @Update
    suspend fun updateTask(task: TaskItem)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("SELECT * FROM personal_lists ORDER BY id")
    fun observeLists(): Flow<List<PersonalList>>

    @Query("SELECT * FROM personal_lists ORDER BY id")
    suspend fun allLists(): List<PersonalList>

    @Insert
    suspend fun insertList(list: PersonalList): Long

    @Query("UPDATE personal_lists SET name = :name WHERE id = :id")
    suspend fun renameList(id: Long, name: String)

    @Query("DELETE FROM personal_lists WHERE id = :id")
    suspend fun deleteListRow(id: Long)

    @Query("DELETE FROM list_items WHERE listId = :listId")
    suspend fun deleteItemsOf(listId: Long)

    /** Deletes a list together with its items. */
    @Transaction
    suspend fun deleteList(id: Long) {
        deleteItemsOf(id)
        deleteListRow(id)
    }

    @Query("SELECT * FROM list_items ORDER BY id")
    fun observeItems(): Flow<List<ListItem>>

    @Insert
    suspend fun insertItems(items: List<ListItem>)

    @Update
    suspend fun updateItem(item: ListItem)

    @Query("DELETE FROM list_items WHERE id = :id")
    suspend fun deleteItem(id: Long)

    @Query("DELETE FROM list_items WHERE listId = :listId AND done = 1")
    suspend fun deleteDoneItems(listId: Long)

    @Query("DELETE FROM tasks")
    suspend fun deleteAllTasks()

    @Query("DELETE FROM list_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM personal_lists")
    suspend fun deleteAllLists()

    /** Deletes every task, list and list item. Expenses are in another table and are not touched. */
    @Transaction
    suspend fun deleteAll() {
        deleteAllItems()
        deleteAllLists()
        deleteAllTasks()
    }
}

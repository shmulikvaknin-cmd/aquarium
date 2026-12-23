package com.expensetracker.app.planner.waiting

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update

/** Something the user is waiting for: a reply from someone, or a result. Stored only on the phone. */
@Entity(tableName = "waiting_items")
data class WaitingItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** From whom (may be empty for a result, e.g. "תוצאות בדיקה"). */
    val who: String,
    /** What is awaited. */
    val what: String,
    val notes: String = "",
    /** When to check again. Null: no date. */
    val checkAt: Long? = null,
    val done: Boolean = false,
    val doneAt: Long? = null,
    val createdAt: Long = 0,
    /** Added in database version 6, for the "מה פתוח" screen. */
    val amountAgorot: Long? = null,
    @androidx.room.ColumnInfo(defaultValue = "") val nextStep: String = "",
) {
    val title: String get() = listOf(what.ifBlank { "תשובה" }, who.takeIf { it.isNotBlank() }?.let { "מ$it" }).filterNotNull().joinToString(" ")
}

@Dao
interface WaitingDao {
    @Query("SELECT * FROM waiting_items ORDER BY id")
    fun observe(): Flow<List<WaitingItem>>

    @Insert
    suspend fun insert(item: WaitingItem): Long

    @Update
    suspend fun update(item: WaitingItem)

    @Query("DELETE FROM waiting_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM waiting_items")
    suspend fun deleteAll()
}

/** The "ממתין לתשובה" list. In demo mode a separate in-memory list is used, so real data is not touched. */
@OptIn(ExperimentalCoroutinesApi::class)
class WaitingRepository(
    private val dao: WaitingDao,
    private val demoMode: StateFlow<Boolean>,
    private val demoItems: () -> List<WaitingItem> = { emptyList() },
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val demo by lazy { MutableStateFlow(demoItems()) }
    private var nextDemoId = 10_000L

    val items: Flow<List<WaitingItem>> = demoMode.flatMapLatest { if (it) demo else dao.observe() }

    suspend fun add(item: WaitingItem): Long {
        val prepared = item.copy(who = item.who.trim(), what = item.what.trim(), createdAt = clock())
        return if (demoMode.value) (nextDemoId++).also { id -> demo.update { it + prepared.copy(id = id) } }
        else dao.insert(prepared)
    }

    suspend fun update(item: WaitingItem) {
        if (demoMode.value) demo.update { list -> list.map { if (it.id == item.id) item else it } } else dao.update(item)
    }

    suspend fun setDone(item: WaitingItem, done: Boolean) = update(item.copy(done = done, doneAt = if (done) clock() else null))

    suspend fun delete(item: WaitingItem) {
        if (demoMode.value) demo.update { list -> list.filterNot { it.id == item.id } } else dao.delete(item.id)
    }

    suspend fun deleteAll() = dao.deleteAll()
}

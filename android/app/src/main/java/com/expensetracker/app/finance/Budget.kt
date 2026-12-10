package com.expensetracker.app.finance

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * A monthly budget the user set, stored only on the phone. [category] is an expense category, or
 * [TOTAL] ("") for a budget over all expenses. The app only compares; it never pays or moves money.
 */
@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val category: String,
    val monthlyAgorot: Long,
) {
    companion object {
        const val TOTAL = ""
    }
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY category")
    fun observe(): Flow<List<Budget>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: Budget)

    @Query("DELETE FROM budgets WHERE category = :category")
    suspend fun delete(category: String)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}

class BudgetRepository(private val dao: BudgetDao) {
    val budgets: Flow<List<Budget>> = dao.observe()
    suspend fun set(category: String, monthlyAgorot: Long) = dao.upsert(Budget(category.trim(), monthlyAgorot))
    suspend fun remove(category: String) = dao.delete(category)
    suspend fun deleteAll() = dao.deleteAll()
}

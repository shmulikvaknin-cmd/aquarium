package com.expensetracker.app.planner

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.expensetracker.app.data.ExpenseDatabase
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.TaskItem
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Upgrading from version 1 (expenses only) keeps every expense and adds empty task and list tables. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class DatabaseMigrationTest {

    @Test
    fun version1ExpensesSurviveTheUpgrade() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "migration-test.db"
        context.deleteDatabase(name)

        // A database exactly as version 1 of the app created it.
        val path = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `expenses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`amountAgorot` INTEGER NOT NULL, `category` TEXT NOT NULL, `description` TEXT NOT NULL, `date` TEXT NOT NULL)"
            )
            listOf(Triple(4550L, "אוכל", "2026-12-01"), Triple(12000L, "דלק", "2026-12-03")).forEach { (amount, category, date) ->
                db.insert("expenses", null, ContentValues().apply {
                    put("amountAgorot", amount); put("category", category); put("description", "בדיקה"); put("date", date)
                })
            }
            db.version = 1
        }

        val database = ExpenseDatabase.create(context, name)
        try {
            val expenses = database.expenseDao().observeAll().first()
            assertEquals(listOf(12000L, 4550L), expenses.map { it.amountAgorot })
            assertEquals(listOf("דלק", "אוכל"), expenses.map { it.category })

            val planner = database.plannerDao()
            assertEquals(0, planner.allTasks().size)
            val listId = planner.insertList(PersonalList(name = "קניות"))
            planner.insertTask(TaskItem(title = "לשלוח חשבונית", dueAt = 1L))
            assertEquals("קניות", planner.allLists().single { it.id == listId }.name)
            assertEquals("לשלוח חשבונית", planner.allTasks().single().title)
            // Version 3: budgets.
            database.budgetDao().upsert(com.expensetracker.app.finance.Budget("אוכל", 150000))
            assertEquals(150000L, database.budgetDao().observe().first().single().monthlyAgorot)
            // Version 4: the waiting list.
            database.waitingDao().insert(com.expensetracker.app.planner.waiting.WaitingItem(who = "דני", what = "הצעה"))
            assertEquals("דני", database.waitingDao().observe().first().single().who)
            // Expenses are untouched by the new tables.
            assertEquals(2, database.expenseDao().observeAll().first().size)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}

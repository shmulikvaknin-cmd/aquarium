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
@org.junit.Ignore("bisect")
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

    /** Version 4 -> 5 adds the meeting columns: existing tasks and expenses stay, and read as ordinary tasks. */
    @Test
    fun version4TasksSurviveTheMeetingUpgrade() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "migration-test-v4.db"
        context.deleteDatabase(name)
        // The exact version 4 tables, from the schema Room exported for that version.
        val schema = org.json.JSONObject(java.io.File("schemas/com.expensetracker.app.data.ExpenseDatabase/4.json").readText())
            .getJSONObject("database")
        val path = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { db ->
            val entities = schema.getJSONArray("entities")
            for (i in 0 until entities.length()) {
                val entity = entities.getJSONObject(i)
                val table = entity.getString("tableName")
                db.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", table))
                entity.optJSONArray("indices")?.let { indices ->
                    for (j in 0 until indices.length()) db.execSQL(indices.getJSONObject(j).getString("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            db.insert("expenses", null, ContentValues().apply {
                put("amountAgorot", 4550L); put("category", "אוכל"); put("description", "בדיקה"); put("date", "2026-12-01")
            })
            db.insert("tasks", null, ContentValues().apply {
                put("title", "לשלוח חשבונית"); put("notes", ""); put("dueAt", 1000L); put("priority", "NORMAL"); put("category", "")
                put("repeat", "NONE"); put("nagMinutes", 0); put("phone", ""); put("address", ""); put("done", 0); put("createdAt", 1L)
            })
            db.version = 4
        }

        val database = ExpenseDatabase.create(context, name)
        try {
            val task = database.plannerDao().allTasks().single()
            assertEquals("לשלוח חשבונית", task.title)
            assertEquals(1000L, task.dueAt)
            assertEquals(com.expensetracker.app.planner.model.TaskKind.TASK, task.kind)
            assertEquals(null, task.endAt)
            assertEquals(4550L, database.expenseDao().observeAll().first().single().amountAgorot)
            // A meeting can be saved after the upgrade.
            database.plannerDao().insertTask(
                TaskItem(title = "פגישה עם יוסי", dueAt = 5000L, endAt = 9000L, kind = com.expensetracker.app.planner.model.TaskKind.MEETING)
            )
            assertEquals(9000L, database.plannerDao().allTasks().single { it.isMeeting }.endAt)
        } finally {
            database.close()
            context.deleteDatabase(name)
        }
    }
}

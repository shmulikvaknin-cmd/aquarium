package com.expensetracker.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.expensetracker.app.planner.data.PlannerDao
import com.expensetracker.app.planner.model.ListItem
import com.expensetracker.app.planner.model.PersonalList
import com.expensetracker.app.planner.model.TaskItem

/**
 * Version 1: expenses only. Version 2 adds the assistant's tasks and lists in new tables;
 * the expenses table is not changed (see [DatabaseMigrations]). Version 3 adds monthly budgets, version 4 the waiting list, version 5 meetings, version 6 acknowledgement reminders and open-item fields.
 */
@Database(
    entities = [Expense::class, TaskItem::class, PersonalList::class, ListItem::class, com.expensetracker.app.finance.Budget::class,
        com.expensetracker.app.planner.waiting.WaitingItem::class],
    version = 6,
    exportSchema = true,
)
abstract class ExpenseDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao

    abstract fun plannerDao(): PlannerDao

    abstract fun budgetDao(): com.expensetracker.app.finance.BudgetDao

    abstract fun waitingDao(): com.expensetracker.app.planner.waiting.WaitingDao

    companion object {
        const val DATABASE_NAME = "expenses.db"

        fun create(context: Context, name: String = DATABASE_NAME): ExpenseDatabase =
            Room.databaseBuilder(context.applicationContext, ExpenseDatabase::class.java, name)
                // Only real migrations: there is no destructive fallback, so expenses are never dropped.
                .addMigrations(*DatabaseMigrations.ALL)
                .build()
    }
}

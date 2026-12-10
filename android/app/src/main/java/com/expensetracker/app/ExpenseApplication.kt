package com.expensetracker.app

import android.app.Application
import com.expensetracker.app.assistant.AssistantContainer
import com.expensetracker.app.assistant.data.DemoModeSetting
import com.expensetracker.app.data.ExpenseDatabase
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.planner.PlannerContainer

/** Creates the database once, for the whole app. */
class ExpenseApplication : Application() {

    /** One database: the expenses, plus the assistant's tasks and lists in their own tables. */
    val database: ExpenseDatabase by lazy { ExpenseDatabase.create(this) }

    val repository: ExpenseRepository by lazy { ExpenseRepository(database.expenseDao()) }

    val demoMode: DemoModeSetting by lazy { DemoModeSetting(this) }

    /** The personal assistant (calendar). Created only when its screen is first opened. */
    val assistant: AssistantContainer by lazy { AssistantContainer(this, demoMode) }

    /** Monthly budgets (stage 3). Only compared with expenses; nothing is paid. */
    val budgets: com.expensetracker.app.finance.BudgetRepository by lazy { com.expensetracker.app.finance.BudgetRepository(database.budgetDao()) }

    /** Gmail, read-only (stage 5). A separate Google connection from the calendar. */
    val gmail: com.expensetracker.app.gmail.GmailRepository by lazy { com.expensetracker.app.gmail.GmailRepository(this) }

    /** Tasks, reminders and lists. Also used by reminder notifications in the background. */
    val planner: PlannerContainer by lazy { PlannerContainer(this, database, demoMode) }
}

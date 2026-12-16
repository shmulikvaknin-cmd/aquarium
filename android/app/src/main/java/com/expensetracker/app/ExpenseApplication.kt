package com.expensetracker.app

import android.app.Application
import com.expensetracker.app.assistant.AssistantContainer
import com.expensetracker.app.assistant.data.DemoModeSetting
import com.expensetracker.app.bridge.FinanceSnapshot
import com.expensetracker.app.data.ExpenseDatabase
import com.expensetracker.app.data.ExpenseRepository
import com.expensetracker.app.finance.FinanceExport
import com.expensetracker.app.planner.PlannerContainer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/**
 * The app shell: creates the database once and connects the two parts of the app.
 * The expense tracker and the personal assistant do not import each other's code; the only thing the
 * assistant gets from the expenses is [financeForAssistant] (see bridge/FinanceBridge.kt).
 */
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
    val planner: PlannerContainer by lazy { PlannerContainer(this, database.plannerDao(), database.waitingDao(), demoMode) }

    /** "Delete all data" in Settings also deletes the budgets (the expenses themselves are kept). */
    suspend fun deleteBudgets() = budgets.deleteAll()

    /** The read-only view of the expenses and budgets that the assistant may use to answer questions. */
    val financeForAssistant: Flow<FinanceSnapshot> by lazy {
        combine(repository.expenses, budgets.budgets) { expenses, budgets -> FinanceExport.snapshot(expenses, budgets) }
    }
}

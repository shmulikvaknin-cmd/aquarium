package com.expensetracker.app.finance

import com.expensetracker.app.bridge.FinanceSnapshot
import com.expensetracker.app.bridge.SpendingRecord
import com.expensetracker.app.data.Expense

/** Builds the read-only view of the expenses that the assistant may see (see bridge/FinanceBridge.kt). */
object FinanceExport {

    fun record(e: Expense) = SpendingRecord(e.id, e.amountAgorot, e.category, e.description, e.date)

    fun records(expenses: List<Expense>): List<SpendingRecord> = expenses.map(::record)

    fun snapshot(expenses: List<Expense>, budgets: List<Budget>) = FinanceSnapshot(
        records = records(expenses),
        budgetAnswer = { month -> BudgetCheck.answer(BudgetCheck.lines(budgets, expenses, month)) },
    )
}

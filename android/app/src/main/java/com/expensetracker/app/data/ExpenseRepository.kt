package com.expensetracker.app.data

import kotlinx.coroutines.flow.Flow

/** The single entry point to stored expenses. The UI never talks to Room directly. */
class ExpenseRepository(private val dao: ExpenseDao) {

    val expenses: Flow<List<Expense>> = dao.observeAll()

    suspend fun getById(id: Long): Expense? = dao.getById(id)

    suspend fun add(expense: Expense): Long = dao.insert(expense.copy(id = 0))

    /** Adds many expenses at once (CSV import), each with a new id. */
    suspend fun addAll(expenses: List<Expense>) = dao.insertAll(expenses.map { it.copy(id = 0) })

    suspend fun update(expense: Expense) = dao.update(expense)

    suspend fun delete(expense: Expense) = dao.delete(expense)

    /** Puts back a deleted expense with its original id (used by "undo"). */
    suspend fun restore(expense: Expense) {
        dao.insert(expense)
    }
}

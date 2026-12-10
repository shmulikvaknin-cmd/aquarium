package com.expensetracker.app

import android.app.Application
import com.expensetracker.app.data.ExpenseDatabase
import com.expensetracker.app.data.ExpenseRepository

/** Creates the database once, for the whole app. */
class ExpenseApplication : Application() {

    val repository: ExpenseRepository by lazy {
        ExpenseRepository(ExpenseDatabase.create(this).expenseDao())
    }
}

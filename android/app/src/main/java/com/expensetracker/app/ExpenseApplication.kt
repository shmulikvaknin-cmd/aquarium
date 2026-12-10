package com.expensetracker.app

import android.app.Application
import com.expensetracker.app.assistant.AssistantContainer
import com.expensetracker.app.data.ExpenseDatabase
import com.expensetracker.app.data.ExpenseRepository

/** Creates the database once, for the whole app. */
class ExpenseApplication : Application() {

    val repository: ExpenseRepository by lazy {
        ExpenseRepository(ExpenseDatabase.create(this).expenseDao())
    }

    /** The personal assistant (calendar). Created only when its screen is first opened. */
    val assistant: AssistantContainer by lazy { AssistantContainer(this) }
}

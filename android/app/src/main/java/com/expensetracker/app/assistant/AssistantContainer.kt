package com.expensetracker.app.assistant

import android.content.Context
import com.expensetracker.app.assistant.api.GoogleCalendarApi
import com.expensetracker.app.assistant.auth.GoogleAuthService
import com.expensetracker.app.assistant.auth.SecureStore
import com.expensetracker.app.assistant.data.AssistantRepository

/** Creates the assistant's parts once for the whole app. Separate from the expense tracker's database. */
class AssistantContainer(context: Context) {
    val repository: AssistantRepository by lazy {
        AssistantRepository(
            context = context,
            googleAuth = GoogleAuthService(context),
            googleApi = GoogleCalendarApi(),
            secureStore = SecureStore(context),
        )
    }
}

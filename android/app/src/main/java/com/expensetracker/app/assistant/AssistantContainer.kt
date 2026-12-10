package com.expensetracker.app.assistant

import android.content.Context
import com.expensetracker.app.assistant.api.GoogleCalendarApi
import com.expensetracker.app.assistant.api.MicrosoftCalendarApi
import com.expensetracker.app.assistant.auth.GoogleAuthService
import com.expensetracker.app.assistant.auth.MicrosoftAuthService
import com.expensetracker.app.assistant.auth.SecureStore
import com.expensetracker.app.assistant.data.AssistantRepository
import com.expensetracker.app.assistant.data.DemoModeSetting

/** Creates the assistant's parts once for the whole app. Separate from the expense tracker's database. */
class AssistantContainer(context: Context, demoMode: DemoModeSetting) {
    val repository: AssistantRepository by lazy {
        AssistantRepository(
            context = context,
            googleAuth = GoogleAuthService(context),
            googleApi = GoogleCalendarApi(),
            microsoftAuth = MicrosoftAuthService(context),
            microsoftApi = MicrosoftCalendarApi(),
            secureStore = SecureStore(context),
            demoMode = demoMode,
        )
    }
}

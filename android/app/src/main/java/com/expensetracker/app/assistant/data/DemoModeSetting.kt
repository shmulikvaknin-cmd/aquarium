package com.expensetracker.app.assistant.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Demo mode on or off, shared by the calendar and by tasks and lists. Stored in the assistant's settings file. */
class DemoModeSetting(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(AssistantRepository.SETTINGS_FILE, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(prefs.getBoolean(KEY, false))

    val enabled: StateFlow<Boolean> = state.asStateFlow()

    fun set(enabled: Boolean) {
        prefs.edit { putBoolean(KEY, enabled) }
        state.value = enabled
    }

    private companion object {
        const val KEY = "demo_mode"
    }
}

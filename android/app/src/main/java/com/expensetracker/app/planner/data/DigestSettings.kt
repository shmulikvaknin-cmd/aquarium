package com.expensetracker.app.planner.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether and when to notify about the morning brief and the evening review. Both start off. */
data class DigestSettings(
    val morningOn: Boolean = false,
    val morningMinute: Int = 7 * 60 + 30,
    val eveningOn: Boolean = false,
    val eveningMinute: Int = 21 * 60,
)

/** Stores [DigestSettings] on the phone (no account data). */
class DigestSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    val settings: StateFlow<DigestSettings> = state.asStateFlow()

    private fun read() = DigestSettings(
        morningOn = prefs.getBoolean(KEY_MORNING_ON, false),
        morningMinute = prefs.getInt(KEY_MORNING_MINUTE, DigestSettings().morningMinute),
        eveningOn = prefs.getBoolean(KEY_EVENING_ON, false),
        eveningMinute = prefs.getInt(KEY_EVENING_MINUTE, DigestSettings().eveningMinute),
    )

    fun update(value: DigestSettings) {
        prefs.edit {
            putBoolean(KEY_MORNING_ON, value.morningOn)
            putInt(KEY_MORNING_MINUTE, value.morningMinute)
            putBoolean(KEY_EVENING_ON, value.eveningOn)
            putInt(KEY_EVENING_MINUTE, value.eveningMinute)
        }
        state.value = value
    }

    private companion object {
        const val PREFS = "digest_settings"
        const val KEY_MORNING_ON = "morning_on"
        const val KEY_MORNING_MINUTE = "morning_minute"
        const val KEY_EVENING_ON = "evening_on"
        const val KEY_EVENING_MINUTE = "evening_minute"
    }
}

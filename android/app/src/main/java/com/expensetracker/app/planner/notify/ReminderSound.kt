package com.expensetracker.app.planner.notify

import android.content.Context
import androidx.core.content.edit

/** How a reminder (task, reminder or meeting) sounds when its time comes. Chosen in the assistant settings. */
enum class ReminderSound(val label: String, val description: String, val channelId: String) {
    RING(
        "צלצול (כמו שעון מעורר)",
        "מצלצל בצליל השעון המעורר של הטלפון, גם כשהטלפון על שקט או רטט, וממשיך לצלצל עד שנוגעים בהתראה או לוחצים \"בוצע\" / \"הזכר שוב\".",
        "reminders_ring",
    ),
    NORMAL("צליל התראה רגיל", "צליל התראה קצר אחד, לפי מצב הצלצול של הטלפון.", "reminders"),
    SILENT("בלי צליל", "ההתראה מופיעה בלי צליל ובלי רטט.", "reminders_silent"),
}

/** The chosen [ReminderSound], saved on the phone only. Ringing is the default. */
object ReminderSoundSettings {
    private const val PREFS = "reminder_sound"
    private const val KEY = "sound"

    fun get(context: Context): ReminderSound {
        val name = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return ReminderSound.entries.firstOrNull { it.name == name } ?: ReminderSound.RING
    }

    fun set(context: Context, sound: ReminderSound) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY, sound.name) }
    }
}

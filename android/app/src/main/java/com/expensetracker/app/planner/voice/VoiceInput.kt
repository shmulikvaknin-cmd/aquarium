package com.expensetracker.app.planner.voice

import android.content.Context
import androidx.core.content.edit
import android.content.Intent
import android.speech.RecognizerIntent

/**
 * Speech to text through the phone's own speech-recognition screen (usually Google's). The app gets back only the
 * text; it does not record audio itself, so it needs no microphone permission and keeps no recordings.
 * The recognition service usually sends the audio to its servers. Offline is not requested: Google's dialog
 * refuses Hebrew ("תכונת החיפוש הקולי לא זמינה") on phones without an offline Hebrew pack.
 * No language is forced either: on a Samsung phone the same dialog refused an explicit "he-IL" while voice search
 * in the Google app worked, so the phone's own voice-search language is used (Hebrew when that is how it is set).
 */
object VoiceInput {

    fun intent(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, "דבר עכשיו")

    /** Whether the phone has a speech-recognition screen to open. */
    fun isAvailable(context: Context): Boolean =
        intent().resolveActivity(context.packageManager) != null

    /** The recognised text from the result, or null when nothing was heard or the user cancelled. */
    fun text(data: Intent?): String? =
        data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    private const val PREFS = "voice_settings"
    private const val EXPLAINED = "explained"

    /** The explanation about where speech is processed is shown before the first use. */
    fun wasExplained(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(EXPLAINED, false)

    fun markExplained(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean(EXPLAINED, true) }
    }

    const val EXPLANATION =
        "הזיהוי הקולי נעשה במסך זיהוי הדיבור של הטלפון (בדרך כלל של Google), ולא באפליקציה. " +
            "בדרך כלל השירות שולח את הדיבור לשרתים שלו (של Google) כדי להמיר אותו לטקסט, ולכן צריך חיבור לאינטרנט.\n\n" +
            "האפליקציה מקבלת רק את הטקסט, לא מקליטה ולא שומרת קול, ולא צריכה הרשאת מיקרופון. " +
            "פקודה קולית לא מבצעת כלום לבד: תמיד יוצג מה הובן, ותצטרך ללחוץ \"אישור\"."
}

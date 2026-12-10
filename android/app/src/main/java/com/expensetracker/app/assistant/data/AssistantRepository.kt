package com.expensetracker.app.assistant.data

import android.app.PendingIntent
import android.content.Context
import androidx.core.content.edit
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.expensetracker.app.assistant.agent.EventWindow
import com.expensetracker.app.assistant.api.CalendarApiException
import com.expensetracker.app.assistant.api.GoogleCalendarApi
import com.expensetracker.app.assistant.auth.GoogleAuthFailure
import com.expensetracker.app.assistant.auth.GoogleAuthResult
import com.expensetracker.app.assistant.auth.GoogleAuthService
import com.expensetracker.app.assistant.auth.SecureStore
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import java.time.Instant
import java.time.ZoneId

/** Result of loading events, one case for each state the screen shows. */
sealed interface LoadResult {
    data class Success(val events: List<CalendarEvent>, val source: CalendarSource, val window: EventWindow) : LoadResult
    /** No account connected and demo mode is off. */
    data object NotConnected : LoadResult
    /** Connected before, but Google needs the user to approve access again. */
    data class NeedsPermission(val pendingIntent: PendingIntent?) : LoadResult
    data object Offline : LoadResult
    data class Failed(val message: String) : LoadResult
}

/** Result of pressing "connect" in the settings screen. */
sealed interface ConnectResult {
    data class Connected(val accountName: String?) : ConnectResult
    data class NeedsConsent(val pendingIntent: PendingIntent) : ConnectResult
    data class Failed(val message: String) : ConnectResult
}

/** What the user chose to keep between app launches. Nothing here is secret. */
data class AssistantSettings(val demoMode: Boolean, val googleConnected: Boolean, val googleAccount: String?)

/**
 * Picks where events come from (demo data or Google Calendar) and turns failures into clear states.
 * Read-only: no method here can change anything in the user's calendar.
 */
class AssistantRepository(
    context: Context,
    private val googleAuth: GoogleAuthService,
    private val googleApi: GoogleCalendarApi,
    private val secureStore: SecureStore,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(SETTINGS_FILE, Context.MODE_PRIVATE)

    /** Held in memory only, for "disconnect" (revoke). Never written to disk or logs. */
    @Volatile private var lastGoogleToken: String? = null

    fun settings(): AssistantSettings = AssistantSettings(
        demoMode = prefs.getBoolean(KEY_DEMO, false),
        googleConnected = prefs.getBoolean(KEY_GOOGLE_CONNECTED, false),
        googleAccount = if (prefs.getBoolean(KEY_GOOGLE_CONNECTED, false)) secureStore.getString(KEY_GOOGLE_ACCOUNT) else null,
    )

    fun setDemoMode(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DEMO, enabled) }
    }

    /** Events from now's day start for [DAYS_AHEAD] days. Demo mode wins over a connected account. */
    suspend fun load(now: Instant, zone: ZoneId): LoadResult {
        val today = now.atZone(zone).toLocalDate()
        val window = EventWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(DAYS_AHEAD).atStartOfDay(zone).toInstant())
        val settings = settings()

        if (settings.demoMode) return LoadResult.Success(DemoEvents.create(now, zone), CalendarSource.DEMO, window)
        if (!settings.googleConnected) return LoadResult.NotConnected
        if (!isOnline()) return LoadResult.Offline

        return when (val auth = googleAuth.authorize(settings.googleAccount)) {
            is GoogleAuthResult.NeedsConsent -> LoadResult.NeedsPermission(auth.pendingIntent)
            is GoogleAuthResult.Failed -> when (auth.reason) {
                GoogleAuthFailure.NETWORK -> LoadResult.Offline
                GoogleAuthFailure.CANCELLED -> LoadResult.NeedsPermission(null)
                else -> LoadResult.Failed(authFailureMessage(auth.reason))
            }
            is GoogleAuthResult.Authorized -> fetchGoogle(auth, window, zone, retry = true, settings.googleAccount)
        }
    }

    private suspend fun fetchGoogle(
        auth: GoogleAuthResult.Authorized, window: EventWindow, zone: ZoneId, retry: Boolean, account: String?,
    ): LoadResult {
        lastGoogleToken = auth.accessToken
        return try {
            val events = googleApi.listEvents(auth.accessToken, window.from, window.to, zone)
            LoadResult.Success(events, CalendarSource.GOOGLE, window)
        } catch (e: CalendarApiException.Unauthorized) {
            // Token expired or was revoked: throw it away and try once with a fresh one.
            googleAuth.clearToken(auth.accessToken)
            lastGoogleToken = null
            if (!retry) return LoadResult.NeedsPermission(null)
            when (val again = googleAuth.authorize(account)) {
                is GoogleAuthResult.Authorized -> fetchGoogle(again, window, zone, retry = false, account)
                is GoogleAuthResult.NeedsConsent -> LoadResult.NeedsPermission(again.pendingIntent)
                is GoogleAuthResult.Failed -> LoadResult.NeedsPermission(null)
            }
        } catch (e: CalendarApiException.Forbidden) {
            LoadResult.Failed(
                "Google סירב לבקשה (403). ייתכן ש-Google Calendar API לא הופעל בפרויקט ב-Google Cloud, " +
                    "שהחשבון לא נוסף כמשתמש בדיקה, או שמנהל הארגון חוסם אפליקציות חיצוניות."
            )
        } catch (e: CalendarApiException.Network) {
            LoadResult.Offline
        } catch (e: CalendarApiException.Http) {
            LoadResult.Failed("שגיאה מהשרת של Google (קוד ${e.code}). נסה שוב מאוחר יותר.")
        } catch (e: org.json.JSONException) {
            LoadResult.Failed("התשובה מ-Google לא הייתה בפורמט הצפוי.")
        }
    }

    /** Starts connecting Google. Shows Google's own account and consent screen if needed. */
    suspend fun connectGoogle(): ConnectResult {
        if (!isOnline()) return ConnectResult.Failed("אין חיבור לאינטרנט. התחבר לרשת ונסה שוב.")
        return handleConnect(googleAuth.authorize(accountName = null))
    }

    /** Called with the result of Google's consent screen. */
    fun finishGoogleConnect(data: Intent?): ConnectResult = handleConnect(googleAuth.resultFromIntent(data))

    private fun handleConnect(result: GoogleAuthResult): ConnectResult = when (result) {
        is GoogleAuthResult.NeedsConsent -> ConnectResult.NeedsConsent(result.pendingIntent)
        is GoogleAuthResult.Failed -> ConnectResult.Failed(authFailureMessage(result.reason))
        is GoogleAuthResult.Authorized -> {
            lastGoogleToken = result.accessToken
            result.accountName?.let { secureStore.putString(KEY_GOOGLE_ACCOUNT, it) }
            prefs.edit { putBoolean(KEY_GOOGLE_CONNECTED, true) }
            ConnectResult.Connected(result.accountName)
        }
    }

    /**
     * Disconnects Google: asks Google to revoke the app's access, then forgets the account on the phone.
     * Returns true if Google confirmed the revocation (if not, the local data is removed anyway).
     */
    suspend fun disconnectGoogle(): Boolean {
        val account = secureStore.getString(KEY_GOOGLE_ACCOUNT)
        val revoked = if (isOnline()) googleAuth.revoke(account, lastGoogleToken) else false
        lastGoogleToken = null
        secureStore.remove(KEY_GOOGLE_ACCOUNT)
        prefs.edit { putBoolean(KEY_GOOGLE_CONNECTED, false) }
        return revoked
    }

    private fun isOnline(): Boolean {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun authFailureMessage(reason: GoogleAuthFailure): String = when (reason) {
        GoogleAuthFailure.CANCELLED -> "החיבור בוטל. לא ניתנה הרשאה לקריאת היומן."
        GoogleAuthFailure.NETWORK -> "אין חיבור לאינטרנט. התחבר לרשת ונסה שוב."
        GoogleAuthFailure.NOT_CONFIGURED ->
            "האפליקציה עדיין לא רשומה ב-Google Cloud (לקוח OAuth מסוג Android עם שם החבילה וטביעת SHA-1). ראה את ההוראות ב-README."
        GoogleAuthFailure.PLAY_SERVICES -> "נדרשים שירותי Google Play מעודכנים בטלפון."
        GoogleAuthFailure.OTHER -> "החיבור ל-Google נכשל. נסה שוב."
    }

    companion object {
        const val SETTINGS_FILE = "assistant_settings"
        const val DAYS_AHEAD = 8L
        private const val KEY_DEMO = "demo_mode"
        private const val KEY_GOOGLE_CONNECTED = "google_connected"
        private const val KEY_GOOGLE_ACCOUNT = "google_account"
    }
}

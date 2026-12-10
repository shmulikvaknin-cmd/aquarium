package com.expensetracker.app.assistant.data

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.edit
import com.expensetracker.app.assistant.agent.EventWindow
import com.expensetracker.app.assistant.api.CalendarApiException
import com.expensetracker.app.assistant.api.GoogleCalendarApi
import com.expensetracker.app.assistant.api.MicrosoftCalendarApi
import com.expensetracker.app.assistant.auth.GoogleAuthFailure
import com.expensetracker.app.assistant.auth.GoogleAuthResult
import com.expensetracker.app.assistant.auth.GoogleAuthService
import com.expensetracker.app.assistant.auth.MicrosoftAuthFailure
import com.expensetracker.app.assistant.auth.MicrosoftAuthResult
import com.expensetracker.app.assistant.auth.MicrosoftAuthService
import com.expensetracker.app.assistant.auth.SecureStore
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import java.time.Instant
import java.time.ZoneId

/** Result of loading events, one case for each state the screen shows. */
sealed interface LoadResult {
    /**
     * Events from every source that could be read. [problems] lists sources that failed while others worked,
     * and [permissionNeeded] is set when one of them needs the user to approve access again.
     */
    data class Success(
        val events: List<CalendarEvent>,
        val sources: List<CalendarSource>,
        val window: EventWindow,
        val problems: List<String> = emptyList(),
        val permissionNeeded: NeedsPermission? = null,
    ) : LoadResult
    /** No account connected and demo mode is off. */
    data object NotConnected : LoadResult
    /** Connected before, but [source] needs the user to approve access again. [pendingIntent] is Google's screen. */
    data class NeedsPermission(val source: CalendarSource, val pendingIntent: PendingIntent? = null) : LoadResult
    data object Offline : LoadResult
    data class Failed(val message: String) : LoadResult
}

/** Result of pressing "connect" in the settings screen. */
sealed interface ConnectResult {
    data class Connected(val source: CalendarSource, val accountName: String?) : ConnectResult
    data class NeedsConsent(val pendingIntent: PendingIntent) : ConnectResult
    data class Failed(val message: String) : ConnectResult
}

/** What the user chose to keep between app launches. Nothing here is secret. */
data class AssistantSettings(
    val demoMode: Boolean = false,
    val googleConnected: Boolean = false,
    val googleAccount: String? = null,
    /** False when this build has no Microsoft app registration (see ASSISTANT.md). */
    val microsoftConfigured: Boolean = false,
    val microsoftConnected: Boolean = false,
    val microsoftAccount: String? = null,
) {
    val anyConnected: Boolean get() = googleConnected || microsoftConnected
}

/**
 * Picks where events come from (demo data, Google Calendar, Outlook Calendar) and turns failures into clear states.
 * Read-only: no method here can change anything in the user's calendars.
 */
class AssistantRepository(
    context: Context,
    private val googleAuth: GoogleAuthService,
    private val googleApi: GoogleCalendarApi,
    private val microsoftAuth: MicrosoftAuthService,
    private val microsoftApi: MicrosoftCalendarApi,
    private val secureStore: SecureStore,
) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(SETTINGS_FILE, Context.MODE_PRIVATE)

    /** Held in memory only, for "disconnect" (revoke). Never written to disk or logs. */
    @Volatile private var lastGoogleToken: String? = null

    fun settings(): AssistantSettings {
        val google = prefs.getBoolean(KEY_GOOGLE_CONNECTED, false)
        val microsoft = microsoftAuth.isConfigured && prefs.getBoolean(KEY_MICROSOFT_CONNECTED, false)
        return AssistantSettings(
            demoMode = prefs.getBoolean(KEY_DEMO, false),
            googleConnected = google,
            googleAccount = if (google) secureStore.getString(KEY_GOOGLE_ACCOUNT) else null,
            microsoftConfigured = microsoftAuth.isConfigured,
            microsoftConnected = microsoft,
            microsoftAccount = if (microsoft) secureStore.getString(KEY_MICROSOFT_ACCOUNT) else null,
        )
    }

    fun setDemoMode(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_DEMO, enabled) }
    }

    /** Events from the start of today for [DAYS_AHEAD] days. Demo mode wins over connected accounts. */
    suspend fun load(now: Instant, zone: ZoneId): LoadResult {
        val today = now.atZone(zone).toLocalDate()
        val window = EventWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(DAYS_AHEAD).atStartOfDay(zone).toInstant())
        val settings = settings()

        if (settings.demoMode) return LoadResult.Success(DemoEvents.create(now, zone), listOf(CalendarSource.DEMO), window)
        if (!settings.anyConnected) return LoadResult.NotConnected
        if (!isOnline()) return LoadResult.Offline

        // Both calendars are read at the same time; one failing does not hide the other.
        val results = coroutineScope {
            val google = if (settings.googleConnected) async { loadGoogle(settings.googleAccount, window, zone) } else null
            val microsoft = if (settings.microsoftConnected) async { loadMicrosoft(window, zone) } else null
            listOfNotNull(google?.await(), microsoft?.await())
        }
        return combine(results, window)
    }

    // ---------- Google ----------

    private suspend fun loadGoogle(account: String?, window: EventWindow, zone: ZoneId): SourceResult {
        val source = CalendarSource.GOOGLE
        return when (val auth = googleAuth.authorize(account)) {
            is GoogleAuthResult.NeedsConsent -> SourceResult.Problem(source, LoadResult.NeedsPermission(source, auth.pendingIntent))
            is GoogleAuthResult.Failed -> SourceResult.Problem(
                source,
                when (auth.reason) {
                    GoogleAuthFailure.NETWORK -> LoadResult.Offline
                    GoogleAuthFailure.CANCELLED -> LoadResult.NeedsPermission(source)
                    else -> LoadResult.Failed(googleFailureMessage(auth.reason))
                },
            )
            is GoogleAuthResult.Authorized -> fetchGoogle(auth, window, zone, retry = true, account)
        }
    }

    private suspend fun fetchGoogle(
        auth: GoogleAuthResult.Authorized, window: EventWindow, zone: ZoneId, retry: Boolean, account: String?,
    ): SourceResult {
        val source = CalendarSource.GOOGLE
        lastGoogleToken = auth.accessToken
        return try {
            SourceResult.Events(source, googleApi.listEvents(auth.accessToken, window.from, window.to, zone))
        } catch (e: CalendarApiException.Unauthorized) {
            // Token expired or was revoked: throw it away and try once with a fresh one.
            googleAuth.clearToken(auth.accessToken)
            lastGoogleToken = null
            if (!retry) return SourceResult.Problem(source, LoadResult.NeedsPermission(source))
            when (val again = googleAuth.authorize(account)) {
                is GoogleAuthResult.Authorized -> fetchGoogle(again, window, zone, retry = false, account)
                is GoogleAuthResult.NeedsConsent -> SourceResult.Problem(source, LoadResult.NeedsPermission(source, again.pendingIntent))
                is GoogleAuthResult.Failed -> SourceResult.Problem(source, LoadResult.NeedsPermission(source))
            }
        } catch (e: CalendarApiException.Forbidden) {
            SourceResult.Problem(
                source,
                LoadResult.Failed(
                    "Google סירב לבקשה (403). ייתכן ש-Google Calendar API לא הופעל בפרויקט ב-Google Cloud, " +
                        "שהחשבון לא נוסף כמשתמש בדיקה, או שמנהל הארגון חוסם אפליקציות חיצוניות."
                ),
            )
        } catch (e: CalendarApiException.Network) {
            SourceResult.Problem(source, LoadResult.Offline)
        } catch (e: CalendarApiException.Http) {
            SourceResult.Problem(source, LoadResult.Failed("שגיאה מהשרת של Google (קוד ${e.code}). נסה שוב מאוחר יותר."))
        } catch (e: org.json.JSONException) {
            SourceResult.Problem(source, LoadResult.Failed("התשובה מ-Google לא הייתה בפורמט הצפוי."))
        }
    }

    /** Starts connecting Google. Shows Google's own account and consent screen if needed. */
    suspend fun connectGoogle(): ConnectResult {
        if (!isOnline()) return ConnectResult.Failed(NO_INTERNET)
        return handleGoogleConnect(googleAuth.authorize(accountName = null))
    }

    /** Called with the result of Google's consent screen. */
    fun finishGoogleConnect(data: Intent?): ConnectResult = handleGoogleConnect(googleAuth.resultFromIntent(data))

    private fun handleGoogleConnect(result: GoogleAuthResult): ConnectResult = when (result) {
        is GoogleAuthResult.NeedsConsent -> ConnectResult.NeedsConsent(result.pendingIntent)
        is GoogleAuthResult.Failed -> ConnectResult.Failed(googleFailureMessage(result.reason))
        is GoogleAuthResult.Authorized -> {
            lastGoogleToken = result.accessToken
            result.accountName?.let { secureStore.putString(KEY_GOOGLE_ACCOUNT, it) }
            prefs.edit { putBoolean(KEY_GOOGLE_CONNECTED, true) }
            ConnectResult.Connected(CalendarSource.GOOGLE, result.accountName)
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

    // ---------- Microsoft ----------

    private suspend fun loadMicrosoft(window: EventWindow, zone: ZoneId): SourceResult {
        val source = CalendarSource.MICROSOFT
        return when (val auth = microsoftAuth.acquireSilently()) {
            is MicrosoftAuthResult.Authorized -> fetchMicrosoft(auth, window, zone, retry = true)
            MicrosoftAuthResult.NeedsInteraction -> SourceResult.Problem(source, LoadResult.NeedsPermission(source))
            is MicrosoftAuthResult.Failed -> SourceResult.Problem(
                source,
                when (auth.reason) {
                    MicrosoftAuthFailure.NETWORK -> LoadResult.Offline
                    MicrosoftAuthFailure.CANCELLED -> LoadResult.NeedsPermission(source)
                    else -> LoadResult.Failed(microsoftFailureMessage(auth.reason))
                },
            )
        }
    }

    private suspend fun fetchMicrosoft(
        auth: MicrosoftAuthResult.Authorized, window: EventWindow, zone: ZoneId, retry: Boolean,
    ): SourceResult {
        val source = CalendarSource.MICROSOFT
        return try {
            SourceResult.Events(source, microsoftApi.listEvents(auth.accessToken, window.from, window.to, zone))
        } catch (e: CalendarApiException.Unauthorized) {
            if (!retry) return SourceResult.Problem(source, LoadResult.NeedsPermission(source))
            when (val again = microsoftAuth.refreshSilently()) {
                is MicrosoftAuthResult.Authorized -> fetchMicrosoft(again, window, zone, retry = false)
                else -> SourceResult.Problem(source, LoadResult.NeedsPermission(source))
            }
        } catch (e: CalendarApiException.Forbidden) {
            SourceResult.Problem(
                source,
                LoadResult.Failed(
                    "Microsoft סירב לבקשה (403). ייתכן שההרשאה Calendars.Read לא נוספה לאפליקציה ב-Microsoft Entra, " +
                        "או שלחשבון אין תיבת דואר ויומן ב-Exchange Online."
                ),
            )
        } catch (e: CalendarApiException.Network) {
            SourceResult.Problem(source, LoadResult.Offline)
        } catch (e: CalendarApiException.Http) {
            SourceResult.Problem(source, LoadResult.Failed("שגיאה מהשרת של Microsoft (קוד ${e.code}). נסה שוב מאוחר יותר."))
        } catch (e: org.json.JSONException) {
            SourceResult.Problem(source, LoadResult.Failed("התשובה מ-Microsoft לא הייתה בפורמט הצפוי."))
        }
    }

    /** Opens Microsoft's sign-in page. [activity] is needed to show it and is not kept. */
    suspend fun connectMicrosoft(activity: Activity): ConnectResult {
        if (!microsoftAuth.isConfigured) return ConnectResult.Failed(microsoftFailureMessage(MicrosoftAuthFailure.NOT_CONFIGURED))
        if (!isOnline()) return ConnectResult.Failed(NO_INTERNET)
        return when (val result = microsoftAuth.signIn(activity)) {
            is MicrosoftAuthResult.Authorized -> {
                result.username?.let { secureStore.putString(KEY_MICROSOFT_ACCOUNT, it) }
                prefs.edit { putBoolean(KEY_MICROSOFT_CONNECTED, true) }
                ConnectResult.Connected(CalendarSource.MICROSOFT, result.username)
            }
            MicrosoftAuthResult.NeedsInteraction -> ConnectResult.Failed(microsoftFailureMessage(MicrosoftAuthFailure.OTHER))
            is MicrosoftAuthResult.Failed -> ConnectResult.Failed(microsoftFailureMessage(result.reason))
        }
    }

    /** Signs out of Microsoft on this phone: the account and its tokens are removed from MSAL's cache. */
    suspend fun disconnectMicrosoft(): Boolean {
        val removed = microsoftAuth.signOut()
        secureStore.remove(KEY_MICROSOFT_ACCOUNT)
        prefs.edit { putBoolean(KEY_MICROSOFT_CONNECTED, false) }
        return removed
    }

    // ---------- Shared ----------

    private fun isOnline(): Boolean {
        val manager = appContext.getSystemService(ConnectivityManager::class.java) ?: return true
        val caps = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun googleFailureMessage(reason: GoogleAuthFailure): String = when (reason) {
        GoogleAuthFailure.CANCELLED -> "החיבור בוטל. לא ניתנה הרשאה לקריאת היומן."
        GoogleAuthFailure.NETWORK -> NO_INTERNET
        GoogleAuthFailure.NOT_CONFIGURED ->
            "האפליקציה עדיין לא רשומה ב-Google Cloud (לקוח OAuth מסוג Android עם שם החבילה וטביעת SHA-1). ראה ASSISTANT.md."
        GoogleAuthFailure.PLAY_SERVICES -> "נדרשים שירותי Google Play מעודכנים בטלפון."
        GoogleAuthFailure.OTHER -> "החיבור ל-Google נכשל. נסה שוב."
    }

    private fun microsoftFailureMessage(reason: MicrosoftAuthFailure): String = when (reason) {
        MicrosoftAuthFailure.CANCELLED -> "החיבור בוטל. לא ניתנה הרשאה לקריאת יומן Outlook."
        MicrosoftAuthFailure.NETWORK -> NO_INTERNET
        MicrosoftAuthFailure.NOT_CONFIGURED ->
            "האפליקציה עדיין לא רשומה ב-Microsoft Entra, או שמזהה האפליקציה וטביעת החתימה לא תואמים. ראה ASSISTANT.md."
        MicrosoftAuthFailure.ADMIN_CONSENT_REQUIRED ->
            "הארגון שלך דורש שמנהל מערכת יאשר את האפליקציה לפני שאפשר לחבר את חשבון העבודה."
        MicrosoftAuthFailure.OTHER -> "החיבור ל-Microsoft נכשל. נסה שוב."
    }

    /** What one calendar gave back. */
    sealed interface SourceResult {
        val source: CalendarSource
        data class Events(override val source: CalendarSource, val events: List<CalendarEvent>) : SourceResult
        data class Problem(override val source: CalendarSource, val result: LoadResult) : SourceResult
    }

    companion object {
        const val SETTINGS_FILE = "assistant_settings"
        const val DAYS_AHEAD = 8L
        private const val NO_INTERNET = "אין חיבור לאינטרנט. התחבר לרשת ונסה שוב."
        private const val KEY_DEMO = "demo_mode"
        private const val KEY_GOOGLE_CONNECTED = "google_connected"
        private const val KEY_GOOGLE_ACCOUNT = "google_account"
        private const val KEY_MICROSOFT_CONNECTED = "microsoft_connected"
        private const val KEY_MICROSOFT_ACCOUNT = "microsoft_account"

        /**
         * Merges the results of the connected calendars. If at least one worked, its events are shown and the
         * others are listed as problems. If none worked, the most actionable state wins:
         * approve access, then no internet, then an error message.
         */
        fun combine(results: List<SourceResult>, window: EventWindow): LoadResult {
            val worked = results.filterIsInstance<SourceResult.Events>()
            val problems = results.filterIsInstance<SourceResult.Problem>()
            if (worked.isNotEmpty()) {
                return LoadResult.Success(
                    events = worked.flatMap { it.events },
                    sources = worked.map { it.source },
                    window = window,
                    problems = problems.map { problemText(it) },
                    permissionNeeded = problems.firstNotNullOfOrNull { it.result as? LoadResult.NeedsPermission },
                )
            }
            val states = problems.map { it.result }
            return states.firstOrNull { it is LoadResult.NeedsPermission }
                ?: states.firstOrNull { it is LoadResult.Offline }
                ?: states.firstOrNull()
                ?: LoadResult.NotConnected
        }

        private fun problemText(problem: SourceResult.Problem): String {
            val name = problem.source.label
            return when (val r = problem.result) {
                is LoadResult.NeedsPermission -> "$name: נדרש אישור גישה מחדש."
                LoadResult.Offline -> "$name: אין חיבור לאינטרנט."
                is LoadResult.Failed -> "$name: ${r.message}"
                else -> "$name: לא נקרא."
            }
        }
    }
}

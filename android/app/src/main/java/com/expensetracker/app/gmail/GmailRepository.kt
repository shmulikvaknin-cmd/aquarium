package com.expensetracker.app.gmail

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import com.expensetracker.app.assistant.api.CalendarApiException
import com.expensetracker.app.assistant.auth.GoogleAuthFailure
import com.expensetracker.app.assistant.auth.GoogleAuthResult
import com.expensetracker.app.assistant.auth.GoogleAuthService
import com.expensetracker.app.assistant.auth.SecureStore
import java.time.Instant
import java.time.temporal.ChronoUnit

sealed interface GmailResult {
    data class Messages(val messages: List<MailMessage>) : GmailResult
    class NeedsConsent(val pendingIntent: android.app.PendingIntent) : GmailResult
    data class Failed(val message: String) : GmailResult
}

/**
 * Gmail, read-only, as a separate Google connection from the calendar (its own consent and disconnect).
 * The access token stays in memory; only the account name is saved, encrypted with the Android Keystore.
 * Messages are not stored on the phone and are not sent anywhere.
 */
class GmailRepository(
    context: Context,
    private val auth: GoogleAuthService = GoogleAuthService(context, GoogleAuthService.GMAIL_READONLY),
    private val api: GmailApi = GmailApi(),
    private val secure: SecureStore = SecureStore(context),
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var token: String? = null

    val isConnected: Boolean get() = prefs.getBoolean(KEY_CONNECTED, false)

    /** Connects (when [connect]) or refreshes access, then reads the last week's inbox metadata. */
    suspend fun fetch(): GmailResult = handle(auth.authorize(secure.getString(KEY_ACCOUNT)))

    suspend fun fromConsent(data: Intent?): GmailResult = handle(auth.resultFromIntent(data))

    private suspend fun handle(result: GoogleAuthResult): GmailResult = when (result) {
        is GoogleAuthResult.NeedsConsent -> GmailResult.NeedsConsent(result.pendingIntent)
        is GoogleAuthResult.Failed -> GmailResult.Failed(failureText(result.reason))
        is GoogleAuthResult.Authorized -> {
            token = result.accessToken
            result.accountName?.let { secure.putString(KEY_ACCOUNT, it) }
            prefs.edit { putBoolean(KEY_CONNECTED, true) }
            read(result.accessToken, retry = true)
        }
    }

    private suspend fun read(accessToken: String, retry: Boolean): GmailResult = try {
        GmailResult.Messages(api.recent(accessToken))
    } catch (e: CalendarApiException.Unauthorized) {
        auth.clearToken(accessToken)
        token = null
        if (retry) when (val again = auth.authorize(secure.getString(KEY_ACCOUNT))) {
            is GoogleAuthResult.Authorized -> { token = again.accessToken; read(again.accessToken, retry = false) }
            is GoogleAuthResult.NeedsConsent -> GmailResult.NeedsConsent(again.pendingIntent)
            is GoogleAuthResult.Failed -> GmailResult.Failed(failureText(again.reason))
        } else GmailResult.Failed("Google דחה את הגישה. נסה לחבר מחדש.")
    } catch (e: CalendarApiException.Forbidden) {
        GmailResult.Failed("אין הרשאה לקרוא את Gmail. ודא ש-Gmail API מופעל בפרויקט Google Cloud ושההרשאה gmail.readonly נוספה.")
    } catch (e: CalendarApiException.Network) {
        GmailResult.Failed("אין חיבור לאינטרנט.")
    } catch (e: CalendarApiException) {
        GmailResult.Failed("לא הצלחתי לקרוא את Gmail.")
    }

    /** Revokes access on Google's side and forgets the account on the phone. Returns true if Google confirmed. */
    suspend fun disconnect(): Boolean {
        val ok = auth.revoke(secure.getString(KEY_ACCOUNT), token)
        token = null
        secure.remove(KEY_ACCOUNT)
        prefs.edit { putBoolean(KEY_CONNECTED, false) }
        return ok
    }

    private fun failureText(reason: GoogleAuthFailure) = when (reason) {
        GoogleAuthFailure.CANCELLED -> "החיבור בוטל. לא ניתנה הרשאה לקריאת Gmail."
        GoogleAuthFailure.NETWORK -> "אין חיבור לאינטרנט."
        GoogleAuthFailure.NOT_CONFIGURED -> "האפליקציה עדיין לא רשומה ב-Google Cloud עבור Gmail. ראה ASSISTANT.md."
        GoogleAuthFailure.PLAY_SERVICES -> "נדרשים שירותי Google Play מעודכנים."
        GoogleAuthFailure.OTHER -> "החיבור ל-Gmail נכשל."
    }

    companion object {
        private const val PREFS = "gmail_settings"
        private const val KEY_CONNECTED = "connected"
        private const val KEY_ACCOUNT = "gmail_account"

        /** Sample messages for demo mode (no account needed). */
        fun demoMessages(now: Instant): List<MailMessage> = listOf(
            MailMessage("d1", "חברת החשמל", "חשבונית לתשלום – דצמבר", "החשבונית לתקופה זו מוכנה. יש לשלם עד ה-20 לחודש.", now.minus(1, ChronoUnit.DAYS)),
            MailMessage("d2", "דני כהן", "הצעת המחיר", "היי, תוכל לשלוח לי את הצעת המחיר המעודכנת עד יום חמישי? תודה", now.minus(3, ChronoUnit.HOURS)),
            MailMessage("d3", "ועד הבית", "אסיפת דיירים", "נא לאשר הגעה לאסיפה ב-28/12 בשעה 20:00.", now.minus(2, ChronoUnit.DAYS)),
            MailMessage("d4", "newsletter@shop.example", "מבצעי סוף שנה", "עד 50% הנחה על כל החנות!", now.minus(5, ChronoUnit.HOURS)),
            MailMessage("d5", "רינה", "תמונות מהטיול", "מצרפת את התמונות מהסופ\"ש, היה כיף!", now.minus(4, ChronoUnit.DAYS)),
        )
    }
}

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
 * Gmail, as a separate Google connection from the calendar (its own consent and disconnect).
 *
 * - Reading (gmail.readonly) is asked when the user connects.
 * - Sending (gmail.send) and moving to trash (gmail.modify) are asked only the first time the user does that,
 *   and every send or trash goes through [GuardedMailActions] with the user's approval.
 * - Access tokens stay in memory; only the account address is saved, encrypted with the Android Keystore.
 * - Messages are not stored on the phone and are not sent to any other service.
 */
class GmailRepository(
    context: Context,
    private val auth: GoogleAuthService = GoogleAuthService(context, GoogleAuthService.GMAIL_READONLY, GoogleAuthService.GMAIL_ALL),
    private val sendAuth: GoogleAuthService = GoogleAuthService(context, GoogleAuthService.GMAIL_SEND),
    private val trashAuth: GoogleAuthService = GoogleAuthService(context, GoogleAuthService.GMAIL_MODIFY),
    private val api: GmailApi = GmailApi(),
    private val writeApi: GmailWriteApi = GmailWriteApi(),
    private val secure: SecureStore = SecureStore(context),
) : MailWriter {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private var token: String? = null

    val isConnected: Boolean get() = prefs.getBoolean(KEY_CONNECTED, false)

    /** The connected account's address, or null. Shown on every confirmation screen. */
    val account: String? get() = secure.getString(KEY_ACCOUNT)

    /** True once Google granted sending / trash (so the app knows whether Google will ask again). */
    fun granted(kind: WriteKind): Boolean = prefs.getBoolean(grantKey(kind), false)

    /** Connects (the first time) or refreshes access, then reads the inbox or the user's [search]. */
    suspend fun fetch(search: String = ""): GmailResult = handle(auth.authorize(account), search)

    suspend fun fromConsent(data: Intent?, search: String = ""): GmailResult = handle(auth.resultFromIntent(data), search)

    private suspend fun handle(result: GoogleAuthResult, search: String): GmailResult = when (result) {
        is GoogleAuthResult.NeedsConsent -> GmailResult.NeedsConsent(result.pendingIntent)
        is GoogleAuthResult.Failed -> GmailResult.Failed(failureText(result.reason))
        is GoogleAuthResult.Authorized -> {
            token = result.accessToken
            val name = result.accountName ?: account ?: runCatching { api.profileEmail(result.accessToken) }.getOrNull()
            name?.let { secure.putString(KEY_ACCOUNT, it) }
            prefs.edit { putBoolean(KEY_CONNECTED, true) }
            read(result.accessToken, search, retry = true)
        }
    }

    private suspend fun read(accessToken: String, search: String, retry: Boolean): GmailResult = try {
        GmailResult.Messages(api.list(accessToken, search))
    } catch (e: CalendarApiException.Unauthorized) {
        auth.clearToken(accessToken)
        token = null
        if (retry) when (val again = auth.authorize(account)) {
            is GoogleAuthResult.Authorized -> { token = again.accessToken; read(again.accessToken, search, retry = false) }
            is GoogleAuthResult.NeedsConsent -> GmailResult.NeedsConsent(again.pendingIntent)
            is GoogleAuthResult.Failed -> GmailResult.Failed(failureText(again.reason))
        } else GmailResult.Failed("Google דחה את הגישה. נסה לחבר מחדש.")
    } catch (e: CalendarApiException) {
        GmailResult.Failed(readError(e))
    }

    /** The text of one message, when the user opens it. Kept in memory by the screen only. */
    suspend fun body(id: String): Result<String> {
        val t = token ?: when (val a = auth.authorize(account)) {
            is GoogleAuthResult.Authorized -> a.accessToken.also { token = it }
            else -> return Result.failure(IllegalStateException("החיבור ל-Gmail פג. לחץ על רענון."))
        }
        return try {
            Result.success(api.body(t, id) ?: "(להודעה הזו אין טקסט שאפשר להציג.)")
        } catch (e: CalendarApiException) {
            if (e is CalendarApiException.Unauthorized) { auth.clearToken(t); token = null }
            Result.failure(IllegalStateException(readError(e)))
        }
    }

    // ---- MailWriter: used only by GuardedMailActions ----

    override suspend fun authorize(kind: WriteKind): WriterAuth = toWriterAuth(kind, serviceFor(kind).authorize(account))

    /** After Google's screen for sending / trash closes. */
    fun writeConsentResult(kind: WriteKind, data: Intent?): WriterAuth = toWriterAuth(kind, serviceFor(kind).resultFromIntent(data))

    private fun toWriterAuth(kind: WriteKind, result: GoogleAuthResult): WriterAuth = when (result) {
        is GoogleAuthResult.Authorized -> {
            prefs.edit { putBoolean(grantKey(kind), true) }
            WriterAuth.Token(result.accessToken)
        }
        is GoogleAuthResult.NeedsConsent -> WriterAuth.NeedsConsent(result.pendingIntent)
        is GoogleAuthResult.Failed -> WriterAuth.Failed(
            if (result.reason == GoogleAuthFailure.CANCELLED) {
                if (kind == WriteKind.SEND) "לא ניתנה הרשאת שליחה. ההודעה לא נשלחה." else "לא ניתנה הרשאה. שום הודעה לא הועברה לאשפה."
            } else failureText(result.reason)
        )
    }

    override suspend fun accountOf(accessToken: String): String? = api.profileEmail(accessToken)

    override suspend fun send(accessToken: String, draft: MailDraft, from: String) =
        writeApi.send(accessToken, OutgoingMail.raw(draft, from), draft.threadId)

    override suspend fun trash(accessToken: String, id: String) = writeApi.trash(accessToken, id)

    private fun serviceFor(kind: WriteKind) = if (kind == WriteKind.SEND) sendAuth else trashAuth

    /** Revokes all of the app's Gmail access on Google's side and forgets the account. True if Google confirmed. */
    suspend fun disconnect(): Boolean {
        val ok = auth.revoke(account, token)
        token = null
        secure.remove(KEY_ACCOUNT)
        prefs.edit { clear() }
        return ok
    }

    private fun readError(e: CalendarApiException) = when (e) {
        is CalendarApiException.Forbidden ->
            "אין הרשאה לקרוא את Gmail. ודא ש-Gmail API מופעל בפרויקט Google Cloud ושההרשאה gmail.readonly נוספה."
        is CalendarApiException.Network -> "אין חיבור לאינטרנט."
        else -> "לא הצלחתי לקרוא את Gmail."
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
        private fun grantKey(kind: WriteKind) = "granted_${kind.name.lowercase()}"

        const val DEMO_ACCOUNT = "demo@example.com"

        /** Sample messages for demo mode (no account needed). */
        fun demoMessages(now: Instant): List<MailMessage> = listOf(
            MailMessage("d1", "חברת החשמל", "חשבונית לתשלום – דצמבר", "החשבונית לתקופה זו מוכנה. יש לשלם עד ה-20 לחודש.", now.minus(1, ChronoUnit.DAYS), "billing@electric.example"),
            MailMessage("d2", "דני כהן", "הצעת המחיר", "היי, תוכל לשלוח לי את הצעת המחיר המעודכנת עד יום חמישי? תודה", now.minus(3, ChronoUnit.HOURS), "dani@example.com", "t2", "<d2@example.com>"),
            MailMessage("d3", "ועד הבית", "אסיפת דיירים", "נא לאשר הגעה לאסיפה ב-28/12 בשעה 20:00.", now.minus(2, ChronoUnit.DAYS), "vaad@example.com"),
            MailMessage("d4", "newsletter@shop.example", "מבצעי סוף שנה", "עד 50% הנחה על כל החנות!", now.minus(5, ChronoUnit.HOURS), "newsletter@shop.example"),
            MailMessage("d5", "רינה", "תמונות מהטיול", "מצרפת את התמונות מהסופ\"ש, היה כיף!", now.minus(4, ChronoUnit.DAYS), "rina@example.com"),
        )

        fun demoBody(m: MailMessage): String = when (m.id) {
            "d1" -> "שלום,\n\nהחשבונית לתקופה זו מוכנה. סכום לתשלום: 412.30 ₪.\nיש לשלם עד ה-20 לחודש.\n\nתודה,\nחברת החשמל (דוגמה)"
            "d2" -> "היי,\n\nתוכל לשלוח לי את הצעת המחיר המעודכנת עד יום חמישי?\nאני צריך להציג אותה בישיבה.\n\nתודה,\nדני"
            "d3" -> "שלום לכל הדיירים,\n\nנא לאשר הגעה לאסיפה ב-28/12 בשעה 20:00 בלובי.\n\nועד הבית"
            else -> m.snippet
        }
    }
}

/** Demo mode: the same approval checks, but nothing leaves the phone. */
class DemoMailWriter : MailWriter {
    override suspend fun authorize(kind: WriteKind): WriterAuth = WriterAuth.Token("demo")
    override suspend fun accountOf(accessToken: String): String = GmailRepository.DEMO_ACCOUNT
    override suspend fun send(accessToken: String, draft: MailDraft, from: String) = Unit
    override suspend fun trash(accessToken: String, id: String) = Unit
}

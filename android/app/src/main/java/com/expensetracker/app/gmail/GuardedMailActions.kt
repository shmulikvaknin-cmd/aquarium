package com.expensetracker.app.gmail

import android.app.PendingIntent
import com.expensetracker.app.assistant.api.CalendarApiException

enum class WriteKind { SEND, TRASH }

sealed interface WriterAuth {
    class Token(val accessToken: String) : WriterAuth {
        override fun toString() = "Token(<hidden>)"
    }
    class NeedsConsent(val pendingIntent: PendingIntent) : WriterAuth
    data class Failed(val message: String) : WriterAuth
}

/** What [GuardedMailActions] needs from Gmail (the real account, or the demo). */
interface MailWriter {
    /** A token with the permission for [kind]; asks Google for it the first time. */
    suspend fun authorize(kind: WriteKind): WriterAuth

    /** The address of the account [accessToken] belongs to, as Google reports it. */
    suspend fun accountOf(accessToken: String): String?

    suspend fun send(accessToken: String, draft: MailDraft, from: String)

    suspend fun trash(accessToken: String, id: String)
}

sealed interface MailActionResult {
    data class Done(val message: String, val trashedIds: List<String> = emptyList()) : MailActionResult
    class NeedsConsent(val pendingIntent: PendingIntent) : MailActionResult
    /** The app refused: no valid approval, or a different account. Nothing was sent or moved. */
    data class Refused(val message: String) : MailActionResult
    data class Failed(val message: String, val trashedIds: List<String> = emptyList()) : MailActionResult
}

/**
 * The single way the app sends a message or moves one to the trash. Every call checks, in this order:
 * 1. a valid approval from the confirmation screen for exactly these details ([MailActionGuard]);
 * 2. Google's permission for this kind of action (asked the first time, after the app explained it);
 * 3. that the token belongs to the account shown on the confirmation screen.
 * Only then is the approval used up and the request made.
 */
class GuardedMailActions(private val guard: MailActionGuard, private val writer: MailWriter) {

    suspend fun run(action: MailAction, approval: MailApproval?): MailActionResult {
        if (!guard.isValid(approval, action)) {
            return MailActionResult.Refused("לא בוצע: אין אישור תקף לפעולה הזו. יש לאשר שוב במסך האישור.")
        }
        val kind = if (action is MailAction.Send) WriteKind.SEND else WriteKind.TRASH
        val token = when (val auth = writer.authorize(kind)) {
            is WriterAuth.NeedsConsent -> return MailActionResult.NeedsConsent(auth.pendingIntent)
            is WriterAuth.Failed -> return MailActionResult.Failed(auth.message)
            is WriterAuth.Token -> auth.accessToken
        }
        val actual = try {
            writer.accountOf(token)
        } catch (e: CalendarApiException) {
            return MailActionResult.Failed(errorText(e))
        }
        if (actual == null || !actual.equals(action.account, ignoreCase = true)) {
            guard.consume(approval, action)
            return MailActionResult.Refused("לא בוצע: החשבון המחובר ב-Google שונה מהחשבון שהוצג במסך האישור.")
        }
        if (!guard.consume(approval, action)) {
            return MailActionResult.Refused("לא בוצע: האישור כבר נוצל או פג תוקפו.")
        }
        return when (action) {
            is MailAction.Send -> try {
                writer.send(token, action.draft, action.account)
                MailActionResult.Done("ההודעה נשלחה אל ${action.draft.to}.")
            } catch (e: CalendarApiException) {
                MailActionResult.Failed("ההודעה לא נשלחה. " + errorText(e))
            }
            is MailAction.Trash -> {
                val done = mutableListOf<String>()
                for (m in action.messages) {
                    try {
                        writer.trash(token, m.id)
                        done += m.id
                    } catch (e: CalendarApiException) {
                        val left = action.messages.size - done.size
                        return MailActionResult.Failed(
                            "הועברו לאשפה ${done.size} מתוך ${action.messages.size}. $left לא הועברו. " + errorText(e), done,
                        )
                    }
                }
                MailActionResult.Done(
                    if (done.size == 1) "ההודעה הועברה לאשפה. אפשר לשחזר אותה מהאשפה ב-Gmail במשך 30 יום."
                    else "${done.size} הודעות הועברו לאשפה. אפשר לשחזר אותן מהאשפה ב-Gmail במשך 30 יום.",
                    done,
                )
            }
        }
    }

    private fun errorText(e: CalendarApiException) = when (e) {
        is CalendarApiException.Network -> "אין חיבור לאינטרנט."
        is CalendarApiException.Unauthorized -> "Google דחה את הגישה. נסה לחבר מחדש."
        is CalendarApiException.Forbidden -> "אין הרשאה לפעולה. ודא שההרשאה נוספה ב-Google Cloud."
        else -> "Google החזיר שגיאה."
    }
}

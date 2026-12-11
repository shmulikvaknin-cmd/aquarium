package com.expensetracker.app.gmail

import java.security.MessageDigest

/** How the user said yes. Only the confirmation screen's own button counts. */
enum class ApprovalSource {
    /** "אשר ושלח" or "העבר לאשפה" on the confirmation screen, with all the details shown. */
    CONFIRM_BUTTON,
    /** A spoken command. Never enough to send or move to trash. */
    VOICE,
    /** A typed word such as "בסדר" or "כן". Never enough to send or move to trash. */
    TEXT,
}

/** A change in Gmail that waits for the user's approval. [account] is the account shown on the screen. */
sealed interface MailAction {
    val account: String

    data class Send(val draft: MailDraft, override val account: String) : MailAction

    /** One or more messages to move to the trash (never deleted for good). All of them are shown before approval. */
    data class Trash(val messages: List<MailMessage>, override val account: String) : MailAction
}

/**
 * One approval for one exact action. Made only by [MailActionGuard.approve]; it can be used once, for a few
 * minutes, and only for the same details (recipient, subject, body / the same messages, and the same account).
 */
class MailApproval internal constructor(internal val fingerprint: String, internal val issuedAt: Long) {
    override fun toString() = "MailApproval(<hidden>)"
}

/**
 * The app-side lock on sending and moving to trash. Google's permission (gmail.send / gmail.modify) allows more
 * than the app does, so the app itself refuses to act without a fresh approval from the confirmation screen.
 */
class MailActionGuard(private val clock: () -> Long = System::currentTimeMillis) {

    private val used = mutableSetOf<MailApproval>()

    /** Why the action can't be approved, or null if it can. */
    fun problem(action: MailAction): String? = when (action) {
        is MailAction.Send -> when {
            action.account.isBlank() -> "לא ידוע מאיזה חשבון לשלוח. חבר את Gmail מחדש."
            action.draft.to.isBlank() -> "חסר נמען."
            action.draft.to.contains(',') || action.draft.to.contains(';') -> "אפשר לשלוח לנמען אחד בלבד."
            !MailAddress.isValid(action.draft.to) -> "כתובת הנמען לא תקינה."
            action.draft.subject.isBlank() && action.draft.body.isBlank() -> "ההודעה ריקה."
            else -> null
        }
        is MailAction.Trash -> when {
            action.account.isBlank() -> "לא ידוע באיזה חשבון. חבר את Gmail מחדש."
            action.messages.isEmpty() -> "לא נבחרו הודעות."
            action.messages.map { it.id }.toSet().size != action.messages.size -> "אותה הודעה נבחרה פעמיים."
            action.messages.size > MAX_TRASH -> "אפשר להעביר לאשפה עד $MAX_TRASH הודעות בפעם אחת."
            else -> null
        }
    }

    /** The user pressed the button on the confirmation screen that shows [action]. Null if that isn't enough. */
    fun approve(action: MailAction, source: ApprovalSource): MailApproval? {
        if (source != ApprovalSource.CONFIRM_BUTTON) return null
        if (problem(action) != null) return null
        return MailApproval(fingerprint(action), clock())
    }

    /** True if [approval] was given for exactly [action], is fresh, and was not used yet. Does not use it up. */
    fun isValid(approval: MailApproval?, action: MailAction): Boolean =
        approval != null && approval !in used && problem(action) == null &&
            approval.fingerprint == fingerprint(action) && clock() - approval.issuedAt in 0..MAX_AGE_MS

    /** Uses [approval] up. Returns false (and does nothing) if it is not valid for [action]. */
    fun consume(approval: MailApproval?, action: MailAction): Boolean {
        if (!isValid(approval, action)) return false
        used += approval!!
        return true
    }

    companion object {
        const val MAX_AGE_MS = 5 * 60_000L
        const val MAX_TRASH = 25

        fun fingerprint(action: MailAction): String {
            val parts = when (action) {
                is MailAction.Send -> listOf("send", action.account.lowercase(), action.draft.to.trim().lowercase(),
                    action.draft.subject, action.draft.body, action.draft.threadId, action.draft.inReplyTo)
                is MailAction.Trash -> listOf("trash", action.account.lowercase()) + action.messages.map { it.id }
            }
            val text = parts.joinToString("") { "${it.length}:$it;" }
            return MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
        }
    }
}

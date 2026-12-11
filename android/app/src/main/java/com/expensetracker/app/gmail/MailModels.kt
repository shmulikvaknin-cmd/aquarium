package com.expensetracker.app.gmail

import java.time.Instant

/**
 * The few fields read from one Gmail message: sender, subject, date and Gmail's short snippet.
 * The full text is read only when the user opens a message (see [GmailApi.body]) and is kept in memory only.
 * Attachments are never read. Nothing here is saved on the phone.
 */
data class MailMessage(
    val id: String,
    val from: String,
    val subject: String,
    val snippet: String,
    val date: Instant,
    /** The sender's e-mail address (for "השב"). Empty when Gmail did not give one. */
    val fromAddress: String = "",
    val threadId: String = "",
    /** The Message-ID header, so a reply is shown in the same conversation. */
    val messageId: String = "",
)

/** A message that looks like it needs action, with a suggested task. Nothing is created until the user approves. */
data class MailSuggestion(
    val message: MailMessage,
    val reasons: List<String>,
    val title: String,
    /** A date found in the message (09:00 on that day), or null. */
    val dueAt: Long?,
)

/** A message the user is writing. It is sent only from the confirmation screen ("אשר ושלח"). */
data class MailDraft(
    val to: String = "",
    val subject: String = "",
    val body: String = "",
    /** Set when replying, so Gmail keeps the reply in the same conversation. */
    val threadId: String = "",
    val inReplyTo: String = "",
)

package com.expensetracker.app.gmail

import java.time.Instant

/**
 * The few fields read from one Gmail message: sender, subject, date and Gmail's short snippet.
 * The body and attachments are not requested. Messages are kept in memory only, never saved.
 */
data class MailMessage(
    val id: String,
    val from: String,
    val subject: String,
    val snippet: String,
    val date: Instant,
)

/** A message that looks like it needs action, with a suggested task. Nothing is created until the user approves. */
data class MailSuggestion(
    val message: MailMessage,
    val reasons: List<String>,
    val title: String,
    /** A date found in the message (09:00 on that day), or null. */
    val dueAt: Long?,
)

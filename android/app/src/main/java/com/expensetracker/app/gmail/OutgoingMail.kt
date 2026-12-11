package com.expensetracker.app.gmail

import android.util.Base64

/** Turns an approved [MailDraft] into the RFC 2822 text Gmail expects, encoded as base64url ("raw"). */
object OutgoingMail {

    fun raw(draft: MailDraft, from: String): String {
        val headers = buildList {
            if (from.isNotBlank()) add("From: $from")
            add("To: ${clean(draft.to)}")
            add("Subject: ${encodeHeader(clean(draft.subject))}")
            if (draft.inReplyTo.isNotBlank()) {
                add("In-Reply-To: ${clean(draft.inReplyTo)}")
                add("References: ${clean(draft.inReplyTo)}")
            }
            add("MIME-Version: 1.0")
            add("Content-Type: text/plain; charset=UTF-8")
            add("Content-Transfer-Encoding: base64")
        }
        val body = Base64.encodeToString(draft.body.toByteArray(Charsets.UTF_8), Base64.DEFAULT).replace("\n", "\r\n")
        val message = headers.joinToString("\r\n") + "\r\n\r\n" + body
        return Base64.encodeToString(message.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    /** No line breaks in a header: they could add hidden recipients. */
    private fun clean(value: String) = value.replace(Regex("[\\r\\n]+"), " ").trim()

    private fun encodeHeader(value: String): String =
        if (value.all { it.code in 32..126 }) value
        else "=?UTF-8?B?" + Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP) + "?="
}

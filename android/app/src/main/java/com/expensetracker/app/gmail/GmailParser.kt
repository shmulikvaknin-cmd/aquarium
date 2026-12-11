package com.expensetracker.app.gmail

import android.util.Base64
import org.json.JSONObject
import java.time.Instant

/** Reads Gmail API JSON. Only the fields asked for are expected; anything broken is skipped. */
object GmailParser {

    /** messages.list → message ids. */
    fun ids(json: String): List<String> {
        val array = JSONObject(json).optJSONArray("messages") ?: return emptyList()
        return (0 until array.length()).mapNotNull { array.optJSONObject(it)?.optString("id")?.takeIf { id -> id.isNotBlank() } }
    }

    /** messages.get?format=metadata → a [MailMessage], or null if it can't be read. */
    fun message(json: String): MailMessage? = runCatching {
        val root = JSONObject(json)
        val id = root.getString("id")
        val headers = root.optJSONObject("payload")?.optJSONArray("headers")
        fun header(name: String): String {
            if (headers == null) return ""
            for (i in 0 until headers.length()) {
                val h = headers.optJSONObject(i) ?: continue
                if (h.optString("name").equals(name, ignoreCase = true)) return h.optString("value")
            }
            return ""
        }
        MailMessage(
            id = id,
            from = displayName(header("From")),
            subject = header("Subject").ifBlank { "(ללא נושא)" },
            snippet = htmlUnescape(root.optString("snippet")),
            date = Instant.ofEpochMilli(root.optString("internalDate").toLongOrNull() ?: 0L),
            fromAddress = address(header("From")),
            threadId = root.optString("threadId"),
            messageId = header("Message-ID").ifBlank { header("Message-Id") },
        )
    }.getOrNull()

    /** "דני כהן <dani@example.com>" → "dani@example.com"; a bare valid address stays as it is; otherwise "". */
    fun address(from: String): String {
        val inside = Regex("<([^<>\\s]+)>").find(from)?.groupValues?.get(1) ?: from.trim()
        return if (MailAddress.isValid(inside)) inside else ""
    }

    /** users/me/profile → the signed-in account's address. */
    fun profileEmail(json: String): String? = runCatching { JSONObject(json).getString("emailAddress") }.getOrNull()

    /**
     * messages.get?format=full → the readable text of the message: the text/plain part, or the text/html part
     * with the tags removed. Attachments are skipped. At most [MAX_BODY] characters.
     */
    fun body(json: String): String? = runCatching {
        val payload = JSONObject(json).optJSONObject("payload") ?: return@runCatching null
        val plain = findPart(payload, "text/plain")
        val text = plain?.let(::decode) ?: findPart(payload, "text/html")?.let(::decode)?.let(::htmlToText)
        text?.replace("\r\n", "\n")?.trim()?.take(MAX_BODY)
    }.getOrNull()

    private fun findPart(part: JSONObject, mime: String): String? {
        val isAttachment = part.optString("filename").isNotBlank()
        if (!isAttachment && part.optString("mimeType").equals(mime, ignoreCase = true)) {
            part.optJSONObject("body")?.optString("data")?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val parts = part.optJSONArray("parts") ?: return null
        for (i in 0 until parts.length()) {
            findPart(parts.optJSONObject(i) ?: continue, mime)?.let { return it }
        }
        return null
    }

    private fun decode(data: String): String =
        String(Base64.decode(data, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8)

    /** A plain-text view of an HTML mail: no scripts or styles, line breaks kept. Nothing is loaded from the web. */
    fun htmlToText(html: String): String = htmlUnescape(
        html.replace(Regex("(?is)<(script|style|head)[^>]*>.*?</\\1>"), "")
            .replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</tr>|</h\\d>|</li>"), "\n")
            .replace(Regex("<[^>]+>"), "")
            .replace("&nbsp;", " ")
    ).lines().joinToString("\n") { it.trim() }.replace(Regex("\n{3,}"), "\n\n")

    const val MAX_BODY = 20_000

    /** "דני כהן <dani@example.com>" → "דני כהן"; a bare address stays as it is. */
    fun displayName(from: String): String {
        val name = from.substringBefore('<').trim().trim('"')
        return name.ifBlank { from.trim().removePrefix("<").removeSuffix(">") }
    }

    private fun htmlUnescape(text: String) = text
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
}

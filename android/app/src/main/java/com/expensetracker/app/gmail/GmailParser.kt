package com.expensetracker.app.gmail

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
        )
    }.getOrNull()

    /** "דני כהן <dani@example.com>" → "דני כהן"; a bare address stays as it is. */
    fun displayName(from: String): String {
        val name = from.substringBefore('<').trim().trim('"')
        return name.ifBlank { from.trim().removePrefix("<").removeSuffix(">") }
    }

    private fun htmlUnescape(text: String) = text
        .replace("&quot;", "\"").replace("&#39;", "'").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
}

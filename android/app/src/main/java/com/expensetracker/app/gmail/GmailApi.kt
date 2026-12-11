package com.expensetracker.app.gmail

import com.expensetracker.app.assistant.api.httpGetWithBearer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

/**
 * Reads Gmail with GET requests only: this class cannot send, change, label or delete anything.
 * Writing (send and move to trash, after the user approves) is in [GmailWriteApi].
 */
class GmailApi(private val baseUrl: String = "https://gmail.googleapis.com/gmail/v1/users/me") {

    /** The inbox (or a search the user typed): sender, subject, date and snippet of up to [max] messages. */
    suspend fun list(accessToken: String, search: String = "", max: Int = MAX_MESSAGES): List<MailMessage> = withContext(Dispatchers.IO) {
        val q = enc(query(search))
        val ids = GmailParser.ids(
            httpGetWithBearer("$baseUrl/messages?q=$q&maxResults=$max&fields=${enc("messages(id)")}", accessToken)
        )
        ids.mapNotNull { id ->
            val url = "$baseUrl/messages/${enc(id)}?format=metadata" +
                "&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date&metadataHeaders=Message-ID" +
                "&fields=${enc("id,threadId,snippet,internalDate,payload/headers")}"
            GmailParser.message(httpGetWithBearer(url, accessToken))
        }
    }

    /** The text of one message, read only when the user opens it. Attachments are not downloaded. */
    suspend fun body(accessToken: String, id: String): String? = withContext(Dispatchers.IO) {
        GmailParser.body(httpGetWithBearer("$baseUrl/messages/${enc(id)}?format=full&fields=${enc("payload")}", accessToken))
    }

    /** The address of the account the token belongs to, to check it before sending or moving to trash. */
    suspend fun profileEmail(accessToken: String): String? = withContext(Dispatchers.IO) {
        GmailParser.profileEmail(httpGetWithBearer("$baseUrl/profile?fields=emailAddress", accessToken))
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    companion object {
        const val MAX_MESSAGES = 25
        /** The last 7 days of the inbox, without promotions and social mail. */
        const val QUERY = "in:inbox newer_than:7d -category:promotions -category:social"

        /** No search: the last week's inbox. A search: Gmail's own search, in the inbox, not in trash or spam. */
        fun query(search: String): String = search.trim().let { if (it.isEmpty()) QUERY else "in:inbox $it" }
    }
}

package com.expensetracker.app.gmail

import com.expensetracker.app.assistant.api.httpGetWithBearer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

/**
 * Reads recent inbox messages with the Gmail API, read-only. Only GET requests are made: this class cannot
 * send, change, label or delete anything. Only metadata (From, Subject, Date) and the snippet are requested.
 */
class GmailApi(private val baseUrl: String = "https://gmail.googleapis.com/gmail/v1/users/me") {

    suspend fun recent(accessToken: String, max: Int = MAX_MESSAGES): List<MailMessage> = withContext(Dispatchers.IO) {
        val q = URLEncoder.encode(QUERY, "UTF-8")
        val ids = GmailParser.ids(
            httpGetWithBearer("$baseUrl/messages?q=$q&maxResults=$max&fields=${enc("messages(id)")}", accessToken)
        )
        ids.mapNotNull { id ->
            val url = "$baseUrl/messages/${enc(id)}?format=metadata" +
                "&metadataHeaders=From&metadataHeaders=Subject&metadataHeaders=Date" +
                "&fields=${enc("id,snippet,internalDate,payload/headers")}"
            GmailParser.message(httpGetWithBearer(url, accessToken))
        }
    }

    private fun enc(value: String) = URLEncoder.encode(value, "UTF-8")

    companion object {
        const val MAX_MESSAGES = 25
        /** The last 7 days of the inbox, without promotions and social mail. */
        const val QUERY = "in:inbox newer_than:7d -category:promotions -category:social"
    }
}

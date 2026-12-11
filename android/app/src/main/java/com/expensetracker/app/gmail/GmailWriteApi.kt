package com.expensetracker.app.gmail

import com.expensetracker.app.assistant.api.CalendarApiException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * The only two changes the app can make in Gmail: send one message, and move one message to the trash.
 *
 * There is no permanent delete and no emptying of the trash: [allowed] accepts only the paths "messages/send" and
 * "messages/{id}/trash", and every request is checked against it before it is made. This class is called only
 * by [GuardedMailActions], after the user approved on the confirmation screen.
 */
class GmailWriteApi(private val baseUrl: String = "https://gmail.googleapis.com/gmail/v1/users/me") {

    suspend fun send(accessToken: String, raw: String, threadId: String) {
        val body = JSONObject().put("raw", raw).apply { if (threadId.isNotBlank()) put("threadId", threadId) }
        post(accessToken, "messages/send", body.toString())
    }

    suspend fun trash(accessToken: String, id: String) {
        post(accessToken, "messages/${URLEncoder.encode(id, "UTF-8")}/trash", null)
    }

    private suspend fun post(accessToken: String, path: String, json: String?) = withContext(Dispatchers.IO) {
        require(allowed(path)) { "Gmail action not allowed" }
        val connection = URL("$baseUrl/$path").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.connectTimeout = 15_000
            connection.readTimeout = 30_000
            connection.useCaches = false
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Authorization", "Bearer $accessToken")
            connection.setRequestProperty("Accept", "application/json")
            connection.doOutput = true
            connection.setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            connection.outputStream.use { it.write((json ?: "").toByteArray(Charsets.UTF_8)) }
            when (val code = connection.responseCode) {
                in 200..299 -> Unit
                401 -> throw CalendarApiException.Unauthorized()
                403 -> throw CalendarApiException.Forbidden()
                else -> throw CalendarApiException.Http(code)
            }
        } catch (e: IOException) {
            throw CalendarApiException.Network(e)
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        private val trashPath = Regex("^messages/[A-Za-z0-9_-]+/trash$")

        /** Send, or move one message to the trash. Nothing else (no delete, no labels, no emptying the trash). */
        fun allowed(path: String): Boolean = path == "messages/send" || trashPath.matches(path)
    }
}

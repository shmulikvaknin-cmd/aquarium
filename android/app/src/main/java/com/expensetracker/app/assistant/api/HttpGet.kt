package com.expensetracker.app.assistant.api

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * One authenticated GET request, shared by the calendar clients. GET only: nothing here can change data.
 * Errors are turned into [CalendarApiException]s that never contain the token or the response body.
 */
internal fun httpGetWithBearer(url: String, accessToken: String, extraHeaders: Map<String, String> = emptyMap()): String {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 15_000
        connection.readTimeout = 20_000
        connection.useCaches = false
        connection.instanceFollowRedirects = false // never forward the token to another address
        connection.setRequestProperty("Authorization", "Bearer $accessToken")
        connection.setRequestProperty("Accept", "application/json")
        extraHeaders.forEach { (name, value) -> connection.setRequestProperty(name, value) }
        when (val code = connection.responseCode) {
            in 200..299 -> return connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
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

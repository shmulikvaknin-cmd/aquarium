package com.expensetracker.app.assistant.auth

import android.accounts.Account
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationClient
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

sealed interface GoogleAuthResult {
    /** [toString] hides the token so it can never end up in a log by accident. */
    class Authorized(val accessToken: String, val accountName: String?) : GoogleAuthResult {
        override fun toString() = "Authorized(token=<hidden>)"
    }

    /** Google needs the user to choose an account or approve access: launch [pendingIntent]. */
    class NeedsConsent(val pendingIntent: PendingIntent) : GoogleAuthResult

    data class Failed(val reason: GoogleAuthFailure) : GoogleAuthResult
}

enum class GoogleAuthFailure {
    /** The user closed the Google screen. */
    CANCELLED,
    /** No network while talking to Google. */
    NETWORK,
    /** The OAuth client is not set up for this app's package name and signing certificate (SHA-1). */
    NOT_CONFIGURED,
    /** Google Play services is missing or too old on this phone. */
    PLAY_SERVICES,
    OTHER,
}

/**
 * Google OAuth with the official Google Identity Services Authorization API.
 *
 * - The app never sees the Google password: the user signs in on Google's own screen.
 * - No client secret is needed or used. Google recognises the app by package name + signing certificate,
 *   registered as an "Android" OAuth client in Google Cloud Console.
 * - Access tokens are short-lived, kept in memory only, and refreshed by Google Play services.
 */
class GoogleAuthService(
    context: Context,
    /** The one scope this connection asks for. The calendar and Gmail are separate connections. */
    private val scope: String = CALENDAR_EVENTS_READONLY,
    /** What a disconnect revokes. For Gmail: reading, and also sending and trash if they were granted later. */
    revokeScopes: List<String> = listOf(scope),
) {
    private val scopes = listOf(Scope(scope))
    private val scopesToRevoke = revokeScopes.map(::Scope)


    private val appContext = context.applicationContext
    private val client: AuthorizationClient by lazy { Identity.getAuthorizationClient(appContext) }

    private fun request(account: Account?): AuthorizationRequest =
        AuthorizationRequest.Builder()
            .setRequestedScopes(scopes)
            .apply { if (account != null) setAccount(account) }
            .build()

    /** Asks for access. If the user already agreed, this returns a token without showing anything. */
    suspend fun authorize(accountName: String?): GoogleAuthResult = try {
        val account = accountName?.let { Account(it, ACCOUNT_TYPE) }
        toResult(client.authorize(request(account)).await())
    } catch (e: Exception) {
        GoogleAuthResult.Failed(failureOf(e))
    }

    /** Reads the answer after the Google consent screen (launched from [GoogleAuthResult.NeedsConsent]) closes. */
    fun resultFromIntent(data: Intent?): GoogleAuthResult = try {
        toResult(client.getAuthorizationResultFromIntent(data))
    } catch (e: Exception) {
        GoogleAuthResult.Failed(failureOf(e))
    }

    /** Throws away a token Google rejected, so the next [authorize] fetches a fresh one. */
    suspend fun clearToken(token: String) {
        runCatching { client.clearToken(ClearTokenRequest.builder().setToken(token).build()).await() }
    }

    /**
     * Disconnects: revokes the app's access to the calendar on Google's side (the same as removing the app
     * at myaccount.google.com/permissions). Returns true if Google confirmed the revocation.
     */
    suspend fun revoke(accountName: String?, currentToken: String?): Boolean {
        if (accountName != null) {
            val ok = runCatching {
                client.revokeAccess(
                    RevokeAccessRequest.builder()
                        .setAccount(Account(accountName, ACCOUNT_TYPE))
                        .setScopes(scopesToRevoke)
                        .build()
                ).await()
            }.isSuccess
            if (ok) {
                currentToken?.let { clearToken(it) }
                return true
            }
        }
        // Fallback: Google's documented OAuth revoke endpoint, with the current access token.
        val token = currentToken ?: return false
        val ok = revokeOverHttp(token)
        clearToken(token)
        return ok
    }

    private suspend fun revokeOverHttp(token: String): Boolean = withContext(Dispatchers.IO) {
        val connection = URL("https://oauth2.googleapis.com/revoke").openConnection() as HttpURLConnection
        try {
            connection.requestMethod = "POST"
            connection.doOutput = true
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            connection.outputStream.use { it.write("token=${URLEncoder.encode(token, "UTF-8")}".toByteArray()) }
            connection.responseCode in 200..299
        } catch (e: IOException) {
            false
        } finally {
            connection.disconnect()
        }
    }

    private fun toResult(result: AuthorizationResult): GoogleAuthResult {
        if (result.hasResolution()) {
            val intent = result.pendingIntent ?: return GoogleAuthResult.Failed(GoogleAuthFailure.OTHER)
            return GoogleAuthResult.NeedsConsent(intent)
        }
        val token = result.accessToken ?: return GoogleAuthResult.Failed(GoogleAuthFailure.OTHER)
        if (!result.grantedScopes.contains(scope)) {
            // The user unticked the permission on the consent screen.
            return GoogleAuthResult.Failed(GoogleAuthFailure.CANCELLED)
        }
        val accountName = runCatching { result.toGoogleSignInAccount()?.account?.name }.getOrNull()
        return GoogleAuthResult.Authorized(token, accountName)
    }

    private fun failureOf(e: Exception): GoogleAuthFailure = when ((e as? ApiException)?.statusCode) {
        CommonStatusCodes.CANCELED -> GoogleAuthFailure.CANCELLED
        CommonStatusCodes.NETWORK_ERROR -> GoogleAuthFailure.NETWORK
        CommonStatusCodes.DEVELOPER_ERROR -> GoogleAuthFailure.NOT_CONFIGURED
        CommonStatusCodes.API_NOT_CONNECTED, CommonStatusCodes.SERVICE_VERSION_UPDATE_REQUIRED,
        CommonStatusCodes.SERVICE_DISABLED -> GoogleAuthFailure.PLAY_SERVICES
        else -> GoogleAuthFailure.OTHER
    }

    companion object {
        /** Read-only access to calendar events. */
        const val CALENDAR_EVENTS_READONLY = "https://www.googleapis.com/auth/calendar.events.readonly"
        /** Read-only access to Gmail (stage 5, a separate connection). No sending, changing or deleting. */
        const val GMAIL_READONLY = "https://www.googleapis.com/auth/gmail.readonly"
        /** Send only (asked the first time the user sends). It can't read, change or delete messages. */
        const val GMAIL_SEND = "https://www.googleapis.com/auth/gmail.send"
        /**
         * Asked the first time the user moves a message to the trash: Google's smallest permission that allows
         * moving to trash without allowing permanent delete. It also allows more (reading, labels, sending), so the
         * app itself limits what it does with it (see GuardedMailActions).
         */
        const val GMAIL_MODIFY = "https://www.googleapis.com/auth/gmail.modify"
        val GMAIL_ALL = listOf(GMAIL_READONLY, GMAIL_SEND, GMAIL_MODIFY)
        private const val ACCOUNT_TYPE = "com.google"
    }
}

/** Waits for a Google Play services task without blocking a thread. */
private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { cont.resume(it) }
    addOnFailureListener { cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}

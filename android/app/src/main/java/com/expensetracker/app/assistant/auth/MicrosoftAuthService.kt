package com.expensetracker.app.assistant.auth

import android.app.Activity
import android.content.Context
import com.expensetracker.app.BuildConfig
import com.microsoft.identity.client.AcquireTokenSilentParameters
import com.microsoft.identity.client.AuthenticationCallback
import com.microsoft.identity.client.IAuthenticationResult
import com.microsoft.identity.client.ISingleAccountPublicClientApplication
import com.microsoft.identity.client.Prompt
import com.microsoft.identity.client.PublicClientApplication
import com.microsoft.identity.client.SignInParameters
import com.microsoft.identity.client.exception.MsalClientException
import com.microsoft.identity.client.exception.MsalDeclinedScopeException
import com.microsoft.identity.client.exception.MsalException
import com.microsoft.identity.client.exception.MsalUiRequiredException
import com.microsoft.identity.client.exception.MsalUserCancelException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import kotlin.coroutines.resume

sealed interface MicrosoftAuthResult {
    /** [toString] hides the token so it can never end up in a log by accident. */
    class Authorized(val accessToken: String, val username: String?) : MicrosoftAuthResult {
        override fun toString() = "Authorized(token=<hidden>)"
    }

    /** Microsoft needs the user to sign in or approve again (expired, revoked, or new consent required). */
    data object NeedsInteraction : MicrosoftAuthResult

    data class Failed(val reason: MicrosoftAuthFailure) : MicrosoftAuthResult
}

enum class MicrosoftAuthFailure {
    CANCELLED,
    NETWORK,
    /** No client ID / signature hash in this build, or they don't match the app registration. */
    NOT_CONFIGURED,
    /** The organisation requires an administrator to approve the app first. */
    ADMIN_CONSENT_REQUIRED,
    OTHER,
}

/**
 * Microsoft sign-in with MSAL for Android (Microsoft identity platform), as a public client:
 * - Delegated access on behalf of the signed-in user, only the Calendars.Read permission. No admin permissions.
 * - The password is typed only on Microsoft's page (browser or Microsoft Authenticator). The app never sees it.
 * - No client secret. The client ID is a public identifier and comes from local.properties at build time.
 * - MSAL keeps the tokens in its own cache, encrypted with an Android Keystore key. PII logging is off.
 */
class MicrosoftAuthService(context: Context) {

    private val appContext = context.applicationContext
    private val mutex = Mutex()
    @Volatile private var app: ISingleAccountPublicClientApplication? = null

    val isConfigured: Boolean = BuildConfig.MSAL_CLIENT_ID.isNotEmpty() && BuildConfig.MSAL_SIGNATURE_HASH.isNotEmpty()

    /** Opens Microsoft's sign-in and consent page. [activity] is used only for the duration of this call. */
    suspend fun signIn(activity: Activity): MicrosoftAuthResult {
        val pca = clientOrNull() ?: return MicrosoftAuthResult.Failed(MicrosoftAuthFailure.NOT_CONFIGURED)
        val signedIn = runCatching { withContext(Dispatchers.IO) { pca.currentAccount.currentAccount } }.getOrNull() != null
        return suspendCancellableCoroutine { cont ->
            val callback = object : AuthenticationCallback {
                override fun onSuccess(result: IAuthenticationResult) = cont.resume(toResult(result))
                override fun onError(exception: MsalException) = cont.resume(failureOf(exception))
                override fun onCancel() = cont.resume(MicrosoftAuthResult.Failed(MicrosoftAuthFailure.CANCELLED))
            }
            val params = SignInParameters.builder()
                .withActivity(activity)
                .withScopes(SCOPES)
                .withPrompt(Prompt.SELECT_ACCOUNT)
                .withCallback(callback)
                .build()
            try {
                // Already signed in (for example consent was revoked): ask again for the same account.
                if (signedIn) pca.signInAgain(params) else pca.signIn(params)
            } catch (e: MsalException) {
                cont.resume(failureOf(e))
            }
        }
    }

    /** A token without showing anything, if the user signed in before and the consent is still valid. */
    suspend fun acquireSilently(): MicrosoftAuthResult {
        val pca = clientOrNull() ?: return MicrosoftAuthResult.Failed(MicrosoftAuthFailure.NOT_CONFIGURED)
        return withContext(Dispatchers.IO) {
            try {
                val account = pca.currentAccount.currentAccount ?: return@withContext MicrosoftAuthResult.NeedsInteraction
                val params = AcquireTokenSilentParameters.Builder()
                    .forAccount(account)
                    .fromAuthority(account.authority)
                    .withScopes(SCOPES)
                    .build()
                toResult(pca.acquireTokenSilent(params))
            } catch (e: MsalException) {
                failureOf(e)
            }
        }
    }

    /** Forces a new token next time (after Graph rejected the current one). */
    suspend fun refreshSilently(): MicrosoftAuthResult {
        val pca = clientOrNull() ?: return MicrosoftAuthResult.Failed(MicrosoftAuthFailure.NOT_CONFIGURED)
        return withContext(Dispatchers.IO) {
            try {
                val account = pca.currentAccount.currentAccount ?: return@withContext MicrosoftAuthResult.NeedsInteraction
                val params = AcquireTokenSilentParameters.Builder()
                    .forAccount(account)
                    .fromAuthority(account.authority)
                    .withScopes(SCOPES)
                    .forceRefresh(true)
                    .build()
                toResult(pca.acquireTokenSilent(params))
            } catch (e: MsalException) {
                failureOf(e)
            }
        }
    }

    /**
     * Signs out: removes the account and its tokens from MSAL's cache on this phone.
     * Microsoft has no API for an app to withdraw the user's consent; the user does that on Microsoft's
     * account page (see the message shown after disconnecting).
     */
    suspend fun signOut(): Boolean {
        val pca = clientOrNull() ?: return true
        return withContext(Dispatchers.IO) { runCatching { pca.signOut() }.getOrDefault(false) }
    }

    private suspend fun clientOrNull(): ISingleAccountPublicClientApplication? {
        if (!isConfigured) return null
        app?.let { return it }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                app ?: runCatching {
                    PublicClientApplication.createSingleAccountPublicClientApplication(appContext, writeConfig())
                }.getOrNull()?.also { app = it }
            }
        }
    }

    /** MSAL reads its settings from a JSON file. It is written to app-private storage that is never backed up. */
    private fun writeConfig(): File {
        val hash = BuildConfig.MSAL_SIGNATURE_HASH
        val config = JSONObject()
            .put("client_id", BuildConfig.MSAL_CLIENT_ID)
            .put("authorization_user_agent", "DEFAULT")
            .put("redirect_uri", "msauth://${appContext.packageName}/${URLEncoder.encode(hash, "UTF-8")}")
            .put("account_mode", "SINGLE")
            .put("broker_redirect_uri_registered", true)
            .put(
                "authorities",
                JSONArray().put(
                    JSONObject()
                        .put("type", "AAD")
                        .put("audience", JSONObject().put("type", "AzureADandPersonalMicrosoftAccount").put("tenant_id", "common"))
                )
            )
            .put("logging", JSONObject().put("pii_enabled", false).put("logcat_enabled", false).put("log_level", "ERROR"))
        val file = File(appContext.noBackupFilesDir, "msal_config.json")
        file.writeText(config.toString())
        return file
    }

    private fun toResult(result: IAuthenticationResult): MicrosoftAuthResult {
        val granted = result.scope.orEmpty().any { it.endsWith(CALENDARS_READ, ignoreCase = true) }
        if (!granted) return MicrosoftAuthResult.Failed(MicrosoftAuthFailure.CANCELLED)
        return MicrosoftAuthResult.Authorized(result.accessToken, result.account?.username)
    }

    private fun failureOf(e: MsalException): MicrosoftAuthResult {
        val code = e.errorCode.orEmpty()
        val message = e.message.orEmpty()
        fun has(codes: List<String>) = codes.any { message.contains(it) }
        return when {
            e is MsalUserCancelException || e is MsalDeclinedScopeException || has(DECLINED_CODES) ->
                MicrosoftAuthResult.Failed(MicrosoftAuthFailure.CANCELLED)
            e is MsalUiRequiredException || code == MsalClientException.NO_CURRENT_ACCOUNT ->
                MicrosoftAuthResult.NeedsInteraction
            code == MsalClientException.DEVICE_NETWORK_NOT_AVAILABLE || code == MsalClientException.IO_ERROR ->
                MicrosoftAuthResult.Failed(MicrosoftAuthFailure.NETWORK)
            has(ADMIN_CODES) -> MicrosoftAuthResult.Failed(MicrosoftAuthFailure.ADMIN_CONSENT_REQUIRED)
            code == MsalClientException.REDIRECT_URI_VALIDATION_ERROR ||
                code == MsalClientException.APP_MANIFEST_VALIDATION_ERROR ||
                has(NOT_CONFIGURED_CODES) -> MicrosoftAuthResult.Failed(MicrosoftAuthFailure.NOT_CONFIGURED)
            else -> MicrosoftAuthResult.Failed(MicrosoftAuthFailure.OTHER)
        }
    }

    companion object {
        private const val CALENDARS_READ = "Calendars.Read"
        /** The only permission requested (MSAL adds the standard openid, profile and offline_access sign-in scopes). */
        val SCOPES = listOf("https://graph.microsoft.com/$CALENDARS_READ")

        /** The organisation requires an administrator to approve the app (user consent is blocked). */
        private val ADMIN_CODES = listOf("AADSTS90094", "AADSTS90095")
        /** The user declined the consent page. */
        private val DECLINED_CODES = listOf("AADSTS65004")
        /** App not found in the directory, or redirect URI not registered. */
        private val NOT_CONFIGURED_CODES = listOf("AADSTS700016", "AADSTS50011", "AADSTS50194")
    }
}

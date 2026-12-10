package com.expensetracker.app.gmail

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.expensetracker.app.ExpenseApplication
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class GmailUiState(
    val connected: Boolean = false,
    val demo: Boolean = false,
    val busy: Boolean = false,
    /** Read in this session only; cleared on disconnect. */
    val messages: List<MailMessage> = emptyList(),
    val suggestions: List<MailSuggestion> = emptyList(),
    val scanned: Boolean = false,
    val error: String? = null,
    val info: String? = null,
)

/** The Gmail suggestions screen. Reading happens only when the user presses a button; nothing is written to Gmail. */
class GmailViewModel(
    private val repository: GmailRepository?,
    private val demoMode: StateFlow<Boolean>,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : ViewModel() {

    private val _state = MutableStateFlow(GmailUiState(connected = repository?.isConnected == true, demo = demoMode.value))
    val state: StateFlow<GmailUiState> = _state.asStateFlow()

    private val dismissed = mutableSetOf<String>()

    private val consentChannel = Channel<PendingIntent>(Channel.BUFFERED)
    val consentRequests = consentChannel.receiveAsFlow()

    fun refreshMode() = _state.update { it.copy(demo = demoMode.value, connected = repository?.isConnected == true) }

    /** "חיבור Gmail" or "סריקה": reads the last 7 days of the inbox (metadata and snippet only). */
    fun scan() {
        refreshMode()
        if (_state.value.busy) return
        if (demoMode.value) {
            show(GmailRepository.demoMessages(Instant.now()))
            return
        }
        val repo = repository ?: return
        _state.update { it.copy(busy = true, error = null, info = null) }
        viewModelScope.launch { handle(repo.fetch()) }
    }

    fun onConsentResult(resultCode: Int, data: Intent?) {
        val repo = repository ?: return
        if (resultCode != Activity.RESULT_OK) {
            _state.update { it.copy(busy = false, error = "החיבור בוטל. לא ניתנה הרשאה לקריאת Gmail.") }
            return
        }
        viewModelScope.launch { handle(repo.fromConsent(data)) }
    }

    private suspend fun handle(result: GmailResult) {
        when (result) {
            is GmailResult.NeedsConsent -> consentChannel.send(result.pendingIntent)
            is GmailResult.Failed -> _state.update { it.copy(busy = false, error = result.message, connected = repository?.isConnected == true) }
            is GmailResult.Messages -> show(result.messages)
        }
    }

    private fun show(messages: List<MailMessage>) {
        val suggestions = MailSuggestions.suggest(messages, LocalDate.now(zone()), zone()).filter { it.message.id !in dismissed }
        _state.update {
            it.copy(
                busy = false, connected = repository?.isConnected == true || demoMode.value, messages = messages,
                suggestions = suggestions, scanned = true, error = null,
            )
        }
    }

    fun dismiss(suggestion: MailSuggestion) {
        dismissed += suggestion.message.id
        _state.update { s -> s.copy(suggestions = s.suggestions.filterNot { it.message.id == suggestion.message.id }) }
    }

    fun disconnect() {
        val repo = repository ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val ok = repo.disconnect()
            dismissed.clear()
            _state.value = GmailUiState(
                connected = false, demo = demoMode.value,
                info = if (ok) "Gmail נותק והגישה בוטלה ב-Google." else
                    "Gmail נותק מהטלפון. כדי לוודא שהגישה בוטלה, היכנס ל-myaccount.google.com/permissions.",
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ExpenseApplication
                GmailViewModel(app.gmail, app.demoMode.enabled)
            }
        }
    }
}

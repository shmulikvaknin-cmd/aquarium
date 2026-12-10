package com.expensetracker.app.assistant.ui

import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.expensetracker.app.ExpenseApplication
import com.expensetracker.app.assistant.agent.AssistantAgent
import com.expensetracker.app.assistant.agent.DailyBrief
import com.expensetracker.app.assistant.agent.EventWindow
import com.expensetracker.app.assistant.data.AssistantRepository
import com.expensetracker.app.assistant.data.AssistantSettings
import com.expensetracker.app.assistant.data.ConnectResult
import com.expensetracker.app.assistant.data.LoadResult
import com.expensetracker.app.assistant.model.CalendarEvent
import com.expensetracker.app.assistant.model.CalendarSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId

enum class AssistantStatus { LOADING, READY, NOT_CONNECTED, NEEDS_PERMISSION, OFFLINE, ERROR }

data class ChatEntry(val fromUser: Boolean, val text: String)

data class AssistantUiState(
    val status: AssistantStatus = AssistantStatus.LOADING,
    /** Calendars the shown events came from. */
    val sources: List<CalendarSource> = emptyList(),
    val events: List<CalendarEvent> = emptyList(),
    val window: EventWindow? = null,
    val brief: DailyBrief? = null,
    val errorMessage: String? = null,
    /** Set when a calendar needs the user to approve access again (full screen, or next to other events). */
    val permissionNeeded: LoadResult.NeedsPermission? = null,
    /** Calendars that could not be read while others could. */
    val problems: List<String> = emptyList(),
    val chat: List<ChatEntry> = emptyList(),
    val settings: AssistantSettings = AssistantSettings(),
    /** True while connecting or disconnecting an account. */
    val accountBusy: Boolean = false,
    val lastUpdated: Instant? = null,
)

/**
 * State for the assistant screens. Everything the assistant answers is computed on the phone by
 * [AssistantAgent]; no event content is sent to any AI service.
 */
class AssistantViewModel(
    private val repository: AssistantRepository,
    private val clock: () -> Instant = Instant::now,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
) : ViewModel() {

    private val _state = MutableStateFlow(AssistantUiState())
    val state: StateFlow<AssistantUiState> = _state.asStateFlow()

    private val messageChannel = Channel<String>(Channel.BUFFERED)
    /** Short messages for the snackbar. */
    val messages = messageChannel.receiveAsFlow()

    private val consentChannel = Channel<PendingIntent>(Channel.BUFFERED)
    /** Google screens (account choice / consent) the UI should open right away. */
    val consentRequests = consentChannel.receiveAsFlow()

    private var loadJob: Job? = null
    private var loadedOnce = false

    /** Loads once, when the assistant screen is first shown. */
    fun ensureLoaded() {
        if (!loadedOnce) refresh()
    }

    fun refresh() {
        loadedOnce = true
        loadJob?.cancel()
        _state.update { it.copy(status = AssistantStatus.LOADING, settings = repository.settings(), errorMessage = null) }
        loadJob = viewModelScope.launch {
            val result = repository.load(clock(), zone())
            _state.update { current ->
                val base = current.copy(settings = repository.settings(), permissionNeeded = null, problems = emptyList(), errorMessage = null)
                when (result) {
                    is LoadResult.Success -> base.copy(
                        status = AssistantStatus.READY,
                        sources = result.sources,
                        events = result.events,
                        problems = result.problems,
                        permissionNeeded = result.permissionNeeded,
                        window = result.window,
                        brief = AssistantAgent(zone()).brief(result.events, clock()),
                        lastUpdated = clock(),
                        // A new source means old answers may be about other events.
                        chat = if (current.sources == result.sources) current.chat else emptyList(),
                    )
                    LoadResult.NotConnected -> base.cleared(AssistantStatus.NOT_CONNECTED)
                    is LoadResult.NeedsPermission -> base.cleared(AssistantStatus.NEEDS_PERMISSION).copy(permissionNeeded = result)
                    LoadResult.Offline -> base.cleared(AssistantStatus.OFFLINE)
                    is LoadResult.Failed -> base.cleared(AssistantStatus.ERROR).copy(errorMessage = result.message)
                }
            }
        }
    }

    /** Recomputes the daily brief (for example "next meeting in 10 minutes") from events already read. */
    fun tick() {
        _state.update { s ->
            if (s.status == AssistantStatus.READY) s.copy(brief = AssistantAgent(zone()).brief(s.events, clock())) else s
        }
    }

    fun ask(question: String) {
        val text = question.trim()
        if (text.isEmpty()) return
        val s = _state.value
        val reply = when {
            s.status != AssistantStatus.READY || s.window == null ->
                "אין לי עדיין אירועים לענות עליהם. חבר חשבון Google או Microsoft בהגדרות, או הפעל את מצב ההדגמה."
            else -> AssistantAgent(zone()).answer(text, s.events, clock(), s.window).text
        }
        _state.update { it.copy(chat = (it.chat + ChatEntry(true, text) + ChatEntry(false, reply)).takeLast(MAX_CHAT)) }
    }

    fun clearChat() {
        _state.update { it.copy(chat = emptyList()) }
    }

    fun setDemoMode(enabled: Boolean) {
        repository.setDemoMode(enabled)
        refresh()
    }

    fun connectGoogle() {
        if (_state.value.accountBusy) return
        _state.update { it.copy(accountBusy = true) }
        viewModelScope.launch { handleConnect(repository.connectGoogle()) }
    }

    /** Called when Google's account/consent screen closes. */
    fun onConsentResult(resultCode: Int, data: Intent?) {
        if (resultCode != Activity.RESULT_OK) {
            _state.update { it.copy(accountBusy = false) }
            viewModelScope.launch { messageChannel.send("החיבור בוטל. לא ניתנה הרשאה לקריאת היומן.") }
            refresh()
            return
        }
        viewModelScope.launch { handleConnect(repository.finishGoogleConnect(data)) }
    }

    /** Opens the right sign-in screen to approve access again. [activity] is only needed for Microsoft. */
    fun requestPermissionAgain(activity: Activity) {
        val needed = _state.value.permissionNeeded
        when {
            needed?.source == CalendarSource.MICROSOFT -> connectMicrosoft(activity)
            needed?.pendingIntent != null -> {
                _state.update { it.copy(accountBusy = true) }
                viewModelScope.launch { consentChannel.send(needed.pendingIntent) }
            }
            else -> connectGoogle()
        }
    }

    /** Opens Microsoft's sign-in page. [activity] is passed through for this call only and not stored. */
    fun connectMicrosoft(activity: Activity) {
        if (_state.value.accountBusy) return
        _state.update { it.copy(accountBusy = true) }
        viewModelScope.launch { handleConnect(repository.connectMicrosoft(activity)) }
    }

    fun disconnectMicrosoft() {
        if (_state.value.accountBusy) return
        _state.update { it.copy(accountBusy = true) }
        viewModelScope.launch {
            repository.disconnectMicrosoft()
            _state.update { it.copy(accountBusy = false) }
            messageChannel.send(
                "חשבון Microsoft נותק והאסימונים נמחקו מהטלפון. כדי לבטל גם את ההרשאה אצל Microsoft: " +
                    "בחשבון אישי ב-account.live.com/consent/Manage, ובחשבון עבודה ב-myapps.microsoft.com."
            )
            refresh()
        }
    }

    private suspend fun handleConnect(result: ConnectResult) {
        when (result) {
            is ConnectResult.NeedsConsent -> consentChannel.send(result.pendingIntent) // stays busy until it returns
            is ConnectResult.Connected -> {
                _state.update { it.copy(accountBusy = false) }
                val name = if (result.source == CalendarSource.MICROSOFT) "Microsoft" else "Google"
                messageChannel.send("חשבון $name חובר. האפליקציה יכולה לקרוא את אירועי היומן בלבד.")
                refresh()
            }
            is ConnectResult.Failed -> {
                _state.update { it.copy(accountBusy = false) }
                messageChannel.send(result.message)
                refresh()
            }
        }
    }

    fun disconnectGoogle() {
        if (_state.value.accountBusy) return
        _state.update { it.copy(accountBusy = true) }
        viewModelScope.launch {
            val revoked = repository.disconnectGoogle()
            _state.update { it.copy(accountBusy = false) }
            messageChannel.send(
                if (revoked) "חשבון Google נותק והגישה בוטלה אצל Google."
                else "החשבון נותק מהאפליקציה. לא הצלחתי לאשר את ביטול הגישה מול Google, " +
                    "אפשר להסיר את הגישה ידנית ב-myaccount.google.com/permissions."
            )
            refresh()
        }
    }

    private fun AssistantUiState.cleared(status: AssistantStatus) =
        copy(status = status, sources = emptyList(), events = emptyList(), window = null, brief = null, chat = emptyList())

    companion object {
        private const val MAX_CHAT = 40

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ExpenseApplication
                AssistantViewModel(app.assistant.repository)
            }
        }
    }
}

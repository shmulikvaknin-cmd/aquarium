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

enum class MailTab(val label: String) { INBOX("הודעות"), SUGGESTIONS("הצעות למשימות") }

/** A message the user opened. Its text is kept in memory only while it is shown. */
data class OpenedMail(val message: MailMessage, val body: String? = null, val loading: Boolean = true, val error: String? = null)

/** The confirmation screen: everything that will happen is shown, and nothing happens until the user presses its button. */
sealed interface MailConfirm {
    val action: MailAction
    /** True when Google will ask for an extra permission after the button is pressed. */
    val asksPermission: Boolean

    data class Send(override val action: MailAction.Send, override val asksPermission: Boolean) : MailConfirm
    data class Trash(override val action: MailAction.Trash, override val asksPermission: Boolean) : MailConfirm
}

data class GmailUiState(
    val connected: Boolean = false,
    val demo: Boolean = false,
    val busy: Boolean = false,
    val account: String? = null,
    /** Read in this session only; cleared on disconnect. */
    val messages: List<MailMessage> = emptyList(),
    val suggestions: List<MailSuggestion> = emptyList(),
    val scanned: Boolean = false,
    val error: String? = null,
    val info: String? = null,
    val tab: MailTab = MailTab.INBOX,
    val search: String = "",
    /** The search the list shows ("" = the last week's inbox). */
    val shownSearch: String = "",
    /** The explanation of the read permission, before Google's screen. */
    val explainConnect: Boolean = false,
    val opened: OpenedMail? = null,
    val draft: MailDraft? = null,
    val draftError: String? = null,
    val confirm: MailConfirm? = null,
    val selected: Set<String> = emptySet(),
    /** The outcome of the last send / trash, shown until dismissed. */
    val result: String? = null,
    val resultOk: Boolean = true,
)

/**
 * Gmail: reading happens only when the user presses a button. Sending and moving to trash happen only from the
 * confirmation screen, through [GuardedMailActions].
 */
class GmailViewModel(
    private val repository: GmailRepository?,
    private val demoMode: StateFlow<Boolean>,
    private val zone: () -> ZoneId = ZoneId::systemDefault,
    private val guard: MailActionGuard = MailActionGuard(),
) : ViewModel() {

    private val _state = MutableStateFlow(initial())
    val state: StateFlow<GmailUiState> = _state.asStateFlow()

    private val dismissed = mutableSetOf<String>()
    private val demoTrashed = mutableSetOf<String>()
    private val realActions = repository?.let { GuardedMailActions(guard, it) }
    private val demoActions = GuardedMailActions(guard, DemoMailWriter())

    private enum class ConsentFor { READ, SEND, TRASH }
    private var consentFor = ConsentFor.READ
    private var pendingRun: Pair<MailAction, MailApproval>? = null

    private val consentChannel = Channel<PendingIntent>(Channel.BUFFERED)
    val consentRequests = consentChannel.receiveAsFlow()

    private fun initial() = GmailUiState(
        connected = repository?.isConnected == true, demo = demoMode.value,
        account = if (demoMode.value) GmailRepository.DEMO_ACCOUNT else repository?.account,
    )

    fun refreshMode() {
        val demo = demoMode.value
        if (demo != _state.value.demo) {
            // Switching between demo and the real account: never mix their messages.
            _state.value = initial()
            return
        }
        _state.update { it.copy(connected = repository?.isConnected == true, account = if (demo) GmailRepository.DEMO_ACCOUNT else repository?.account) }
    }

    // ---- reading ----

    /** "חיבור Gmail" / "רענון": explains the permission first if the account is not connected yet. */
    fun scan() {
        refreshMode()
        val s = _state.value
        if (s.busy) return
        if (!s.demo && !s.connected) {
            _state.update { it.copy(explainConnect = true) }
            return
        }
        load(s.search)
    }

    fun confirmConnect() {
        _state.update { it.copy(explainConnect = false) }
        load(_state.value.search)
    }

    fun cancelConnect() = _state.update { it.copy(explainConnect = false, info = "לא חוברת. שום הודעה לא נקראה.") }

    fun setSearch(text: String) = _state.update { it.copy(search = text) }

    fun runSearch() = scan()

    fun clearSearch() {
        _state.update { it.copy(search = "") }
        if (_state.value.scanned) scan()
    }

    fun setTab(tab: MailTab) = _state.update { it.copy(tab = tab) }

    private fun load(search: String) {
        if (demoMode.value) {
            val q = search.trim()
            val all = GmailRepository.demoMessages(Instant.now()).filter { it.id !in demoTrashed }
            show(if (q.isEmpty()) all else all.filter { q in it.from || q in it.subject || q in it.snippet }, q)
            return
        }
        val repo = repository ?: return
        consentFor = ConsentFor.READ
        _state.update { it.copy(busy = true, error = null, info = null) }
        viewModelScope.launch { handle(repo.fetch(search), search.trim()) }
    }

    private suspend fun handle(result: GmailResult, search: String) {
        when (result) {
            is GmailResult.NeedsConsent -> consentChannel.send(result.pendingIntent)
            is GmailResult.Failed -> _state.update { it.copy(busy = false, error = result.message, connected = repository?.isConnected == true) }
            is GmailResult.Messages -> show(result.messages, search)
        }
    }

    private fun show(messages: List<MailMessage>, search: String) {
        val suggestions = MailSuggestions.suggest(messages, LocalDate.now(zone()), zone()).filter { it.message.id !in dismissed }
        _state.update {
            it.copy(
                busy = false, connected = repository?.isConnected == true || demoMode.value, messages = messages,
                suggestions = suggestions, scanned = true, error = null, shownSearch = search,
                account = if (demoMode.value) GmailRepository.DEMO_ACCOUNT else repository?.account,
                selected = it.selected.filter { id -> messages.any { m -> m.id == id } }.toSet(),
            )
        }
    }

    fun open(message: MailMessage) {
        _state.update { it.copy(opened = OpenedMail(message)) }
        if (demoMode.value) {
            _state.update { it.copy(opened = OpenedMail(message, GmailRepository.demoBody(message), loading = false)) }
            return
        }
        val repo = repository ?: return
        viewModelScope.launch {
            val body = repo.body(message.id)
            _state.update { s ->
                if (s.opened?.message?.id != message.id) s
                else s.copy(opened = OpenedMail(message, body.getOrNull(), loading = false, error = body.exceptionOrNull()?.message))
            }
        }
    }

    fun closeMessage() = _state.update { it.copy(opened = null) }

    /** A task suggestion for one message: the rule-based one, or a plain "לטפל" task. Saved only from the editor. */
    fun suggestionFor(message: MailMessage): MailSuggestion =
        MailSuggestions.suggestOne(message, LocalDate.now(zone()), zone())
            ?: MailSuggestion(message, listOf("בחרת בהודעה"), "לטפל: ${message.subject} (${message.from})", null)

    fun dismiss(suggestion: MailSuggestion) {
        dismissed += suggestion.message.id
        _state.update { s -> s.copy(suggestions = s.suggestions.filterNot { it.message.id == suggestion.message.id }) }
    }

    // ---- writing a message ----

    fun compose() = _state.update { it.copy(draft = MailDraft(), draftError = null, result = null) }

    fun reply(message: MailMessage) = _state.update {
        it.copy(
            draft = MailDraft(
                to = message.fromAddress,
                subject = if (message.subject.startsWith("Re:", ignoreCase = true)) message.subject else "Re: ${message.subject}",
                threadId = message.threadId, inReplyTo = message.messageId,
            ),
            draftError = if (message.fromAddress.isBlank()) "לא נמצאה כתובת השולח. הקלד את הכתובת." else null,
            result = null,
        )
    }

    fun editDraft(draft: MailDraft) = _state.update { it.copy(draft = draft, draftError = null) }

    fun cancelDraft() = _state.update { it.copy(draft = null, draftError = null, confirm = null) }

    /** "המשך לאישור": checks the draft and opens the confirmation screen. Nothing is sent here. */
    fun reviewDraft() {
        val s = _state.value
        val draft = s.draft ?: return
        val action = MailAction.Send(draft.copy(to = draft.to.trim()), accountFor(s))
        val problem = guard.problem(action)
        if (problem != null) {
            _state.update { it.copy(draftError = problem) }
            return
        }
        _state.update { it.copy(confirm = MailConfirm.Send(action, asksPermission = !s.demo && repository?.granted(WriteKind.SEND) != true)) }
    }

    // ---- moving to trash ----

    fun toggleSelected(id: String) = _state.update { s ->
        s.copy(selected = if (id in s.selected) s.selected - id else s.selected + id)
    }

    fun clearSelection() = _state.update { it.copy(selected = emptySet()) }

    /** Opens the confirmation screen for [messages] (every one of them is listed there). Nothing is moved here. */
    fun reviewTrash(messages: List<MailMessage>) {
        val s = _state.value
        val action = MailAction.Trash(messages, accountFor(s))
        val problem = guard.problem(action)
        if (problem != null) {
            _state.update { it.copy(result = problem, resultOk = false) }
            return
        }
        _state.update { it.copy(confirm = MailConfirm.Trash(action, asksPermission = !s.demo && repository?.granted(WriteKind.TRASH) != true)) }
    }

    fun reviewTrashSelected() {
        val s = _state.value
        reviewTrash(s.messages.filter { it.id in s.selected })
    }

    // ---- the confirmation screen ----

    /** "ביטול": nothing is sent or moved; a draft stays so it can be fixed. */
    fun cancelConfirm() {
        pendingRun = null
        _state.update { it.copy(confirm = null) }
    }

    /** "אשר ושלח" / "העבר לאשפה" on the confirmation screen: the only way to approve. */
    fun approveShown() {
        val confirm = _state.value.confirm ?: return
        if (_state.value.busy) return
        val approval = guard.approve(confirm.action, ApprovalSource.CONFIRM_BUTTON) ?: return
        run(confirm.action, approval)
    }

    private fun run(action: MailAction, approval: MailApproval) {
        val actions = if (demoMode.value) demoActions else realActions ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            when (val r = actions.run(action, approval)) {
                is MailActionResult.NeedsConsent -> {
                    consentFor = if (action is MailAction.Send) ConsentFor.SEND else ConsentFor.TRASH
                    pendingRun = action to approval
                    consentChannel.send(r.pendingIntent)
                }
                is MailActionResult.Done -> finished(action, r.message, true, r.trashedIds)
                is MailActionResult.Failed -> finished(action, r.message, false, r.trashedIds)
                is MailActionResult.Refused -> finished(action, r.message, false, emptyList())
            }
        }
    }

    private fun finished(action: MailAction, message: String, ok: Boolean, trashed: List<String>) {
        pendingRun = null
        if (demoMode.value) demoTrashed += trashed
        _state.update { s ->
            s.copy(
                busy = false, confirm = null, result = (if (s.demo) "מצב הדגמה: " else "") + message +
                    (if (s.demo && ok) " (שום דבר לא נשלח או הועבר באמת.)" else ""),
                resultOk = ok,
                draft = if (action is MailAction.Send && ok) null else s.draft,
                messages = s.messages.filterNot { it.id in trashed },
                suggestions = s.suggestions.filterNot { it.message.id in trashed },
                selected = s.selected - trashed.toSet(),
                opened = s.opened?.takeIf { it.message.id !in trashed },
            )
        }
    }

    fun dismissResult() = _state.update { it.copy(result = null) }

    fun onConsentResult(resultCode: Int, data: Intent?) {
        val repo = repository ?: return
        when (consentFor) {
            ConsentFor.READ -> {
                if (resultCode != Activity.RESULT_OK) {
                    _state.update { it.copy(busy = false, error = "החיבור בוטל. לא ניתנה הרשאה לקריאת Gmail.") }
                    return
                }
                viewModelScope.launch { handle(repo.fromConsent(data, _state.value.search), _state.value.search.trim()) }
            }
            ConsentFor.SEND, ConsentFor.TRASH -> {
                val kind = if (consentFor == ConsentFor.SEND) WriteKind.SEND else WriteKind.TRASH
                val pending = pendingRun
                pendingRun = null
                consentFor = ConsentFor.READ
                val shown = _state.value.confirm?.action
                val auth = if (resultCode == Activity.RESULT_OK) repo.writeConsentResult(kind, data) else null
                when {
                    pending == null || shown != pending.first ->
                        _state.update { it.copy(busy = false, confirm = null, result = "לא בוצע: מסך האישור נסגר.", resultOk = false) }
                    auth !is WriterAuth.Token -> {
                        val text = (auth as? WriterAuth.Failed)?.message
                            ?: if (kind == WriteKind.SEND) "לא ניתנה הרשאת שליחה. ההודעה לא נשלחה." else "לא ניתנה הרשאה. שום הודעה לא הועברה לאשפה."
                        _state.update { it.copy(busy = false, confirm = null, result = text, resultOk = false) }
                    }
                    // Google granted the permission while the same details were still on the confirmation screen.
                    else -> run(pending.first, pending.second)
                }
            }
        }
    }

    fun disconnect() {
        val repo = repository ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            val ok = repo.disconnect()
            dismissed.clear()
            pendingRun = null
            _state.value = GmailUiState(
                connected = false, demo = demoMode.value,
                info = if (ok) "Gmail נותק והגישה בוטלה ב-Google." else
                    "Gmail נותק מהטלפון. כדי לוודא שהגישה בוטלה, היכנס ל-myaccount.google.com/permissions.",
            )
        }
    }

    private fun accountFor(s: GmailUiState) = if (s.demo) GmailRepository.DEMO_ACCOUNT else repository?.account.orEmpty()

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as ExpenseApplication
                GmailViewModel(app.gmail, app.demoMode.enabled)
            }
        }
    }
}

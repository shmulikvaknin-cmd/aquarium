package com.expensetracker.app.gmail

import android.app.PendingIntent
import android.content.Intent
import android.util.Base64
import org.robolectric.RuntimeEnvironment
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** Sending and moving to trash must be impossible without a fresh approval from the confirmation screen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MailActionGuardTest {

    private var now = 1_000_000L
    private val guard = MailActionGuard { now }
    private val writer = FakeWriter()
    private val actions = GuardedMailActions(guard, writer)

    private val account = "me@example.com"
    private val draft = MailDraft(to = "dani@example.com", subject = "הצעת מחיר", body = "מצורפת ההצעה.\nתודה")
    private val send = MailAction.Send(draft, account)
    private val a = MailMessage("a1", "דני", "נושא א", "", Instant.EPOCH)
    private val b = MailMessage("b2", "רינה", "נושא ב", "", Instant.EPOCH)
    private val c = MailMessage("c3", "ועד", "נושא ג", "", Instant.EPOCH)

    class FakeWriter : MailWriter {
        var accountName: String = "me@example.com"
        var needsConsent = false
        val sent = mutableListOf<MailDraft>()
        val trashed = mutableListOf<String>()
        override suspend fun authorize(kind: WriteKind): WriterAuth =
            if (needsConsent) WriterAuth.NeedsConsent(
                PendingIntent.getActivity(RuntimeEnvironment.getApplication(), 0, Intent(), PendingIntent.FLAG_IMMUTABLE)
            ) else WriterAuth.Token("token")
        override suspend fun accountOf(accessToken: String) = accountName
        override suspend fun send(accessToken: String, draft: MailDraft, from: String) { sent += draft }
        override suspend fun trash(accessToken: String, id: String) { trashed += id }
    }

    private fun run(action: MailAction, approval: MailApproval?) = runBlocking { actions.run(action, approval) }

    @Test
    fun nothingIsSentWithoutApproval() {
        val r = run(send, null)
        assertTrue(r is MailActionResult.Refused)
        assertTrue(writer.sent.isEmpty())
    }

    @Test
    fun voiceOrAVagueWordIsNotAnApproval() {
        assertNull(guard.approve(send, ApprovalSource.VOICE))
        assertNull(guard.approve(send, ApprovalSource.TEXT))
        assertTrue(run(send, guard.approve(send, ApprovalSource.VOICE)) is MailActionResult.Refused)
        assertTrue(writer.sent.isEmpty())
    }

    @Test
    fun confirmButtonSendsOnceAndOnlyWhatWasShown() {
        val approval = guard.approve(send, ApprovalSource.CONFIRM_BUTTON)
        assertNotNull(approval)
        // The same approval can't send a different body, recipient or from a different account.
        assertTrue(run(send.copy(draft = draft.copy(body = "משהו אחר")), approval) is MailActionResult.Refused)
        assertTrue(run(send.copy(draft = draft.copy(to = "other@example.com")), approval) is MailActionResult.Refused)
        assertTrue(run(send.copy(account = "other@example.com"), approval) is MailActionResult.Refused)
        assertTrue(writer.sent.isEmpty())

        val done = run(send, approval)
        assertTrue(done is MailActionResult.Done)
        assertEquals(listOf(draft), writer.sent)
        // Used once: pressing again needs a new approval.
        assertTrue(run(send, approval) is MailActionResult.Refused)
        assertEquals(1, writer.sent.size)
    }

    @Test
    fun anOldApprovalIsRefused() {
        val approval = guard.approve(send, ApprovalSource.CONFIRM_BUTTON)
        now += MailActionGuard.MAX_AGE_MS + 1
        assertTrue(run(send, approval) is MailActionResult.Refused)
        assertTrue(writer.sent.isEmpty())
    }

    @Test
    fun missingOrBadRecipientCanNotBeApproved() {
        for (to in listOf("", "   ", "dani", "dani@", "a@b.com, c@d.com", "a@b.com;c@d.com")) {
            val action = MailAction.Send(draft.copy(to = to), account)
            assertNotNull("to=$to", guard.problem(action))
            assertNull("to=$to", guard.approve(action, ApprovalSource.CONFIRM_BUTTON))
        }
        assertEquals("חסר נמען.", guard.problem(MailAction.Send(draft.copy(to = ""), account)))
        assertNotNull(guard.problem(MailAction.Send(draft, account = "")))
    }

    @Test
    fun aDifferentSignedInAccountIsRefused() {
        writer.accountName = "someone.else@example.com"
        val r = run(send, guard.approve(send, ApprovalSource.CONFIRM_BUTTON))
        assertTrue(r is MailActionResult.Refused)
        assertTrue((r as MailActionResult.Refused).message.contains("החשבון"))
        assertTrue(writer.sent.isEmpty())
    }

    @Test
    fun googlesPermissionScreenDoesNotUseUpTheApproval() {
        writer.needsConsent = true
        val approval = guard.approve(send, ApprovalSource.CONFIRM_BUTTON)
        assertTrue(run(send, approval) is MailActionResult.NeedsConsent)
        assertTrue(writer.sent.isEmpty())
        writer.needsConsent = false
        assertTrue(run(send, approval) is MailActionResult.Done)
        assertEquals(1, writer.sent.size)
    }

    @Test
    fun trashOnlyTheMessagesThatWereShown() {
        val shown = MailAction.Trash(listOf(a, b), account)
        val approval = guard.approve(shown, ApprovalSource.CONFIRM_BUTTON)
        assertTrue(run(MailAction.Trash(listOf(a), account), approval) is MailActionResult.Refused)
        assertTrue(run(MailAction.Trash(listOf(a, b, c), account), approval) is MailActionResult.Refused)
        assertTrue(writer.trashed.isEmpty())

        val r = run(shown, approval)
        assertTrue(r is MailActionResult.Done)
        assertEquals(listOf("a1", "b2"), writer.trashed)
        assertEquals(listOf("a1", "b2"), (r as MailActionResult.Done).trashedIds)
        assertTrue(run(shown, approval) is MailActionResult.Refused)
        assertEquals(2, writer.trashed.size)
    }

    @Test
    fun trashWithoutApprovalOrEmptyIsRefused() {
        assertTrue(run(MailAction.Trash(listOf(a), account), null) is MailActionResult.Refused)
        assertNull(guard.approve(MailAction.Trash(emptyList(), account), ApprovalSource.CONFIRM_BUTTON))
        assertNull(guard.approve(MailAction.Trash(listOf(a, a), account), ApprovalSource.CONFIRM_BUTTON))
        assertNull(guard.approve(MailAction.Trash(listOf(a), account), ApprovalSource.VOICE))
        assertTrue(writer.trashed.isEmpty())
    }

    @Test
    fun theWriteClientCanOnlySendOrMoveToTrash() {
        assertTrue(GmailWriteApi.allowed("messages/send"))
        assertTrue(GmailWriteApi.allowed("messages/18c2f0a9b7/trash"))
        // Permanent delete, batch delete, labels, drafts, the trash of a whole thread: not possible.
        for (path in listOf("messages/18c2f0a9b7", "messages/batchDelete", "messages/batchModify", "messages/x/modify",
            "messages/x/untrash", "threads/x/trash", "threads/x", "messages/x/trash/../delete", "drafts/send", "messages/../settings")) {
            assertFalse(path, GmailWriteApi.allowed(path))
        }
    }

    @Test
    fun outgoingMailHasOneRecipientAndNoHiddenHeaders() {
        val raw = OutgoingMail.raw(
            MailDraft(to = "dani@example.com\r\nBcc: spy@example.com", subject = "שלום\nBcc: x@y.com", body = "גוף\nההודעה"),
            from = account,
        )
        val text = String(Base64.decode(raw, Base64.URL_SAFE), Charsets.UTF_8)
        val headers = text.substringBefore("\r\n\r\n").split("\r\n")
        assertTrue(headers.none { it.startsWith("Bcc", ignoreCase = true) })
        assertTrue(headers.contains("To: dani@example.com Bcc: spy@example.com"))
        assertTrue(headers.any { it.startsWith("Subject: =?UTF-8?B?") })
        val body = String(Base64.decode(text.substringAfter("\r\n\r\n"), Base64.DEFAULT), Charsets.UTF_8)
        assertEquals("גוף\nההודעה", body)
    }
}

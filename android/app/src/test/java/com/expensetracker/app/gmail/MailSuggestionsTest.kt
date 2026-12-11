package com.expensetracker.app.gmail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MailSuggestionsTest {

    private val zone = ZoneId.of("Asia/Jerusalem")
    private val today = LocalDate.of(2026, 12, 10)
    private val now = today.atTime(10, 0).atZone(zone).toInstant()

    @Test
    fun demoMessagesGiveThreeSuggestions() {
        val s = MailSuggestions.suggest(GmailRepository.demoMessages(now), today, zone)
        assertEquals(listOf("d2", "d1", "d3"), s.map { it.message.id })
        val bill = s.single { it.message.id == "d1" }
        assertTrue(bill.title.startsWith("לשלם: חשבונית לתשלום"))
        assertEquals(today.withDayOfMonth(20).atTime(9, 0).atZone(zone).toInstant().toEpochMilli(), bill.dueAt)
        // "עד יום חמישי" from Thursday 10.12 is today.
        assertEquals(today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli(), s.first().dueAt)
        assertTrue(s.single { it.message.id == "d3" }.title.startsWith("לאשר:"))
    }

    @Test
    fun newsletterAndChatAreNotSuggested() {
        val promo = MailMessage("1", "newsletter@shop.example", "מבצע", "בבקשה לא לפספס! עד ה-15", now)
        assertNull(MailSuggestions.suggestOne(promo, today, zone))
        val chat = MailMessage("2", "רינה", "תמונות", "היה כיף בטיול", now)
        assertNull(MailSuggestions.suggestOne(chat, today, zone))
    }

    @Test
    fun findsDates() {
        assertEquals(LocalDate.of(2026, 12, 28), MailSuggestions.findDate("ב-28/12 בשעה 20:00", today))
        assertEquals(LocalDate.of(2027, 1, 5), MailSuggestions.findDate("עד 5.1", today))
        assertEquals(LocalDate.of(2027, 1, 3), MailSuggestions.findDate("לשלם עד ה-3", today))
        assertNull(MailSuggestions.findDate("אין כאן תאריך", today))
        assertNull(MailSuggestions.findDate("גרסה 1.2.3", today).takeIf { false })
    }

    @Test
    fun parsesGmailMetadata() {
        assertEquals(listOf("a1", "b2"), GmailParser.ids("""{"messages":[{"id":"a1","threadId":"t"},{"id":"b2"}]}"""))
        assertEquals(emptyList<String>(), GmailParser.ids("{}"))
        val m = GmailParser.message(
            """{"id":"a1","snippet":"נא לאשר &quot;הגעה&quot;","internalDate":"1700000000000",
               "payload":{"headers":[{"name":"From","value":"דני כהן <dani@example.com>"},{"name":"Subject","value":"אסיפה"}]}}"""
        )!!
        assertEquals("דני כהן", m.from)
        assertEquals("אסיפה", m.subject)
        assertEquals("נא לאשר \"הגעה\"", m.snippet)
        assertEquals(Instant.ofEpochMilli(1700000000000), m.date)
        assertNull(GmailParser.message("not json"))
        assertEquals("x@y.com", GmailParser.displayName("<x@y.com>"))
    }

    @Test
    fun readsTheTextOfAnOpenedMessage() {
        fun b64(t: String) = android.util.Base64.encodeToString(t.toByteArray(), android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP)
        val multipart = """{"payload":{"mimeType":"multipart/mixed","parts":[
            {"mimeType":"multipart/alternative","parts":[
              {"mimeType":"text/plain","body":{"data":"${b64("שלום דני,\r\nמחר ב-10.")}"}},
              {"mimeType":"text/html","body":{"data":"${b64("<p>html</p>")}"}}]},
            {"mimeType":"text/plain","filename":"secret.txt","body":{"attachmentId":"x"}}]}}"""
        assertEquals("שלום דני,\nמחר ב-10.", GmailParser.body(multipart))
        val htmlOnly = """{"payload":{"mimeType":"text/html","body":{"data":"${b64("<html><style>p{}</style><p>שורה א</p><p>שורה &amp; ב</p><script>x()</script></html>")}"}}}"""
        assertEquals("שורה א\nשורה & ב", GmailParser.body(htmlOnly))
        assertEquals("dani@example.com", GmailParser.address("דני כהן <dani@example.com>"))
        assertEquals("rina@example.com", GmailParser.address("rina@example.com"))
        assertEquals("", GmailParser.address("רינה"))
        assertEquals("me@gmail.com", GmailParser.profileEmail("""{"emailAddress":"me@gmail.com"}"""))
        assertEquals(GmailApi.QUERY, GmailApi.query("  "))
        assertEquals("in:inbox from:dani", GmailApi.query("from:dani"))
    }
}

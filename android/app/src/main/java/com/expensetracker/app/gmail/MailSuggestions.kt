package com.expensetracker.app.gmail

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/**
 * Finds messages that may need action, on the phone, by simple rules (words and dates). No message is sent to
 * any AI service. The rules can miss things or suggest wrongly, so every suggestion waits for the user.
 */
object MailSuggestions {

    private val requestWords = listOf(
        "אפשר ל", "תוכל ל", "תוכלי ל", "תוכלו ל", "נא ל", "בבקשה", "אשמח אם", "אשמח ל", "נבקש", "מבקש", "מבקשת",
        "please", "can you", "could you", "would you", "action required", "let me know",
    )
    private val paymentWords = listOf(
        "חשבונית", "לתשלום", "יש לשלם", "תשלום", "חוב", "קבלה", "invoice", "payment due", "amount due", "bill",
    )
    private val deadlineWords = listOf("עד ה", "עד יום", "לא יאוחר", "דדליין", "deadline", "due date", "due by", "תאריך אחרון")
    private val confirmWords = listOf("לאשר", "אישור הגעה", "אשר/י", "rsvp", "please confirm", "נא לאשר", "לחתום", "חתימה")
    private val noReply = Regex("no-?reply|noreply|newsletter|ניוזלטר", RegexOption.IGNORE_CASE)

    private val numericDate = Regex("(?<!\\d)(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?(?!\\d)")
    private val untilDay = Regex("עד ה[-־]?(\\d{1,2})(?!\\d|[./])")
    private val weekdays = mapOf(
        "ראשון" to DayOfWeek.SUNDAY, "שני" to DayOfWeek.MONDAY, "שלישי" to DayOfWeek.TUESDAY, "רביעי" to DayOfWeek.WEDNESDAY,
        "חמישי" to DayOfWeek.THURSDAY, "שישי" to DayOfWeek.FRIDAY,
    )
    private val untilWeekday = Regex("עד יום (ראשון|שני|שלישי|רביעי|חמישי|שישי)")

    private fun has(text: String, words: List<String>) = words.any { text.contains(it, ignoreCase = true) }

    fun suggest(messages: List<MailMessage>, today: LocalDate, zone: ZoneId): List<MailSuggestion> =
        messages.mapNotNull { suggestOne(it, today, zone) }.sortedWith(compareBy({ it.dueAt ?: Long.MAX_VALUE }, { -it.message.date.toEpochMilli() }))

    fun suggestOne(m: MailMessage, today: LocalDate, zone: ZoneId): MailSuggestion? {
        val text = m.subject + " " + m.snippet
        val reasons = mutableListOf<String>()
        val payment = has(text, paymentWords)
        val request = has(text, requestWords)
        val confirm = has(text, confirmWords)
        if (payment) reasons += "נראה כמו חשבון או תשלום"
        if (request) reasons += "נראה כמו בקשה ממך"
        if (confirm) reasons += "מבקשים אישור או חתימה"
        val date = findDate(text, today)
        if (date != null) reasons += "מוזכר תאריך: ${date.dayOfMonth}.${date.monthValue}"
        else if (has(text, deadlineWords)) reasons += "מוזכר מועד אחרון"
        // A newsletter is only suggested when it is clearly a bill.
        if (reasons.isEmpty() || (noReply.containsMatchIn(m.from) && !payment)) return null
        if (!payment && !request && !confirm && date == null) return null
        val verb = when { payment -> "לשלם"; confirm -> "לאשר"; else -> "לטפל" }
        return MailSuggestion(
            message = m,
            reasons = reasons,
            title = "$verb: ${m.subject.take(60)}" + if (m.from.isNotBlank()) " (${m.from.take(30)})" else "",
            dueAt = date?.atTime(9, 0)?.atZone(zone)?.toInstant()?.toEpochMilli(),
        )
    }

    /** "15/12", "15.12.2026", "עד ה-15", "עד יום חמישי". Only today or later; past dates are ignored. */
    fun findDate(text: String, today: LocalDate): LocalDate? {
        numericDate.findAll(text).forEach { m ->
            val d = m.groupValues[1].toInt(); val mo = m.groupValues[2].toInt()
            val y = m.groupValues[3].takeIf { it.isNotEmpty() }?.toInt()?.let { if (it < 100) 2000 + it else it }
            val date = runCatching { LocalDate.of(y ?: today.year, mo, d) }.getOrNull()
                ?.let { if (y == null && it.isBefore(today)) it.plusYears(1) else it }
            if (date != null && !date.isBefore(today) && date.isBefore(today.plusYears(1))) return date
        }
        untilDay.find(text)?.let { m ->
            val d = m.groupValues[1].toInt()
            val thisMonth = runCatching { today.withDayOfMonth(d) }.getOrNull()
            val date = if (thisMonth != null && !thisMonth.isBefore(today)) thisMonth else runCatching { today.plusMonths(1).withDayOfMonth(d) }.getOrNull()
            if (date != null) return date
        }
        untilWeekday.find(text)?.let { m ->
            val target = weekdays.getValue(m.groupValues[1])
            var date = today
            while (date.dayOfWeek != target) date = date.plusDays(1)
            return date
        }
        return null
    }
}

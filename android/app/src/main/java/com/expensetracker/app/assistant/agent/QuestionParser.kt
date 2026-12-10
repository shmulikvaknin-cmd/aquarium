package com.expensetracker.app.assistant.agent

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** What the user asked about. Recognised locally with simple Hebrew keyword rules, no AI service. */
sealed interface Question {
    data object Today : Question
    data object Tomorrow : Question
    data class OnDay(val date: LocalDate) : Question
    data object ThisWeek : Question
    data object Now : Question
    data object Next : Question
    data class Search(val words: List<String>) : Question
    data object Help : Question
}

object QuestionParser {

    private val niqqud = Regex("[\\u0591-\\u05C7]")
    private val punctuation = Regex("[\\p{P}\\p{S}&&[^\\-]]")
    private val spaces = Regex("\\s+")

    private val weekdays = mapOf(
        "ראשון" to DayOfWeek.SUNDAY,
        "שני" to DayOfWeek.MONDAY,
        "שלישי" to DayOfWeek.TUESDAY,
        "רביעי" to DayOfWeek.WEDNESDAY,
        "חמישי" to DayOfWeek.THURSDAY,
        "שישי" to DayOfWeek.FRIDAY,
        "שבת" to DayOfWeek.SATURDAY,
    )

    /** Words that carry no search meaning ("מתי הפגישה עם דנה" searches for "דנה"). */
    private val stopWords = setOf(
        "מה", "מתי", "איפה", "האם", "יש", "לי", "לנו", "אני", "את", "של", "עם", "על", "אל", "אם",
        "פגישה", "הפגישה", "פגישות", "הפגישות", "אירוע", "האירוע", "אירועים", "האירועים",
        "ביומן", "יומן", "היומן", "תגיד", "תגידי", "תראה", "תראי", "בבקשה", "קבעתי", "קבוע", "מתוכנן",
        "מתוכננת", "כמה", "זה", "זו", "הוא", "היא", "שלי", "לו", "ה", "ב", "ל", "חפש", "חפשי", "מצא",
    )

    fun parse(text: String, today: LocalDate): Question {
        val words = normalize(text).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return Question.Help
        val set = words.toSet()

        fun has(vararg options: String) = options.any { it in set }

        if (has("עזרה", "help")) return Question.Help
        if (has("עכשיו", "כרגע", "בדיוק")) return Question.Now
        if (has("מחרתיים")) return Question.OnDay(today.plusDays(2))
        if (has("מחר", "ומחר", "למחר")) return Question.Tomorrow
        if (has("היום", "והיום", "להיום")) return Question.Today

        // "ביום שלישי", "יום חמישי", "בשבת"
        for ((index, word) in words.withIndex()) {
            val dayWord = when {
                word == "יום" || word == "ביום" -> words.getOrNull(index + 1)
                word == "בשבת" || word == "שבת" -> "שבת"
                else -> null
            } ?: continue
            weekdays[dayWord]?.let { return Question.OnDay(today.with(TemporalAdjusters.nextOrSame(it))) }
        }

        if (has("השבוע", "בשבוע", "שבוע")) return Question.ThisWeek
        if (has("הבאה", "הבא", "הקרובה", "הקרוב", "הבאות", "הקרובות")) return Question.Next

        val searchWords = words.filter { it !in stopWords && it.length > 1 }
        if (searchWords.isNotEmpty()) return Question.Search(searchWords)
        // "מתי?" or "מה יש לי?" with nothing else.
        if (has("מתי")) return Question.Next
        if (has("מה")) return Question.Today
        return Question.Help
    }

    /** Removes niqqud and punctuation (keeps hyphens), lowercases and collapses spaces. */
    fun normalize(text: String): String =
        text.replace(niqqud, "")
            .replace("״", "").replace("׳", "")
            .replace(punctuation, " ")
            .lowercase()
            .replace(spaces, " ")
            .trim()
}

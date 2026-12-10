package com.expensetracker.app.assistant.agent

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class QuestionParserTest {

    private val today = LocalDate.of(2026, 12, 10) // Thursday

    private fun parse(text: String) = QuestionParser.parse(text, today)

    @Test
    fun recognisesDays() {
        assertEquals(Question.Today, parse("מה יש לי היום?"))
        assertEquals(Question.Tomorrow, parse("ומה מחר"))
        assertEquals(Question.OnDay(today.plusDays(2)), parse("מה יש לי מחרתיים?"))
        assertEquals(Question.ThisWeek, parse("מה יש לי השבוע"))
    }

    @Test
    fun recognisesWeekdays() {
        assertEquals(Question.OnDay(LocalDate.of(2026, 12, 15)), parse("מה יש לי ביום שלישי?"))
        assertEquals(Question.OnDay(LocalDate.of(2026, 12, 12)), parse("מה יש בשבת"))
        // Today is Thursday, so "Thursday" means today.
        assertEquals(Question.OnDay(today), parse("יום חמישי"))
    }

    @Test
    fun recognisesNextAndNow() {
        assertEquals(Question.Next, parse("מתי הפגישה הבאה?"))
        assertEquals(Question.Next, parse("מה הפגישה הקרובה"))
        assertEquals(Question.Next, parse("מתי?"))
        assertEquals(Question.Now, parse("מה יש לי עכשיו?"))
    }

    @Test
    fun searchUsesMeaningfulWordsOnly() {
        assertEquals(Question.Search(listOf("דנה")), parse("מתי הפגישה עם דנה?"))
        assertEquals(Question.Search(listOf("רופא", "שיניים")), parse("מתי רופא שיניים"))
    }

    @Test
    fun ignoresNiqqudAndPunctuation() {
        assertEquals(Question.Today, parse("מַה יֵשׁ לִי הַיּוֹם?!"))
        assertEquals(Question.Help, parse("   ?? "))
        assertEquals(Question.Help, parse("עזרה"))
    }
}

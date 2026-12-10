package com.expensetracker.app.domain

import com.expensetracker.app.data.Expense
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseCsvTest {

    private fun expense(id: Long, agorot: Long, category: String, description: String, date: String) =
        Expense(id, agorot, category, description, date)

    private fun parsed(text: String) = ExpenseCsv.parse(text) as CsvParseResult.Parsed

    @Test
    fun exportWritesBomHeaderAndRowsOldestFirst() {
        val csv = ExpenseCsv.export(
            listOf(
                expense(2, 700, "אוכל", "מים", "2026-12-03"),
                expense(1, 2550, "אוכל", "קפה, ומאפה", "2026-12-01"),
            )
        )
        assertEquals(
            "\uFEFFמספר,תאריך,סכום,קטגוריה,תיאור\r\n" +
                "1,2026-12-01,25.50,אוכל,\"קפה, ומאפה\"\r\n" +
                "2,2026-12-03,7.00,אוכל,מים\r\n",
            csv,
        )
    }

    @Test
    fun exportThenParseGivesTheSameExpenses() {
        val original = listOf(
            expense(1, 12000, "תחבורה", "דלק \"95\"", "2026-11-15"),
            expense(2, 1, "שונות", "שורה\nשנייה; עם נקודה-פסיק", "2026-12-01"),
        )
        val rows = parsed(ExpenseCsv.export(original)).rows.map { it.expense }
        assertEquals(original.map { it.copy(id = 0) }, rows)
    }

    @Test
    fun readsAFileExportedByExpensesPy() {
        // Exactly what expenses.py option 8 writes (BOM, CRLF, quoting by Python's csv module).
        val fromPython = "\uFEFFמספר,תאריך,סכום,קטגוריה,תיאור\r\n" +
            "2,2026-11-15,120.00,תחבורה,\"דלק \"\"95\"\"\"\r\n" +
            "1,2026-12-01,25.50,אוכל,\"קפה, ומאפה\"\r\n" +
            "3,2026-12-03,7.00,אוכל,מים\r\n"
        val result = parsed(fromPython)
        assertEquals(emptyList<Int>(), result.badLines)
        assertEquals(
            listOf(
                expense(0, 12000, "תחבורה", "דלק \"95\"", "2026-11-15"),
                expense(0, 2550, "אוכל", "קפה, ומאפה", "2026-12-01"),
                expense(0, 700, "אוכל", "מים", "2026-12-03"),
            ),
            result.rows.map { it.expense },
        )
    }

    @Test
    fun acceptsEnglishHeadersAnyColumnOrderAndSemicolons() {
        val result = parsed("Description;AMOUNT;category;date\nלחם;12,5;אוכל;2026-12-05\n")
        assertEquals(listOf(expense(0, 1250, "אוכל", "לחם", "2026-12-05")), result.rows.map { it.expense })
    }

    @Test
    fun badRowsAreReportedByLineNumberAndBlankLinesIgnored() {
        val result = parsed(
            "תאריך,סכום,קטגוריה,תיאור\n" +
                "2026-12-01,10,אוכל,טוב\n" + // line 2: fine
                "2026-13-01,10,אוכל,תאריך שגוי\n" + // 3: bad date
                "2026-12-01,-5,אוכל,סכום שלילי\n" + // 4: negative
                "2026-12-01,abc,אוכל,לא מספר\n" + // 5: not a number
                "\n" + // 6: blank
                "2026-12-01,10,,בלי קטגוריה\n" // 7: empty category
        )
        assertEquals(listOf(2), result.rows.map { it.lineNumber })
        assertEquals(listOf(3, 4, 5, 7), result.badLines)
    }

    @Test
    fun rejectsMissingColumnsEmptyFilesAndNonUtf8() {
        assertEquals(CsvParseResult.MissingColumns, ExpenseCsv.parse("תאריך,סכום\n2026-12-01,5\n"))
        assertEquals(CsvParseResult.Empty, ExpenseCsv.parse(""))
        // Bytes that are not valid UTF-8 decode to U+FFFD.
        val windows1255 = byteArrayOf(0xFA.toByte(), 0xE0.toByte(), 0xF8.toByte()).toString(Charsets.UTF_8)
        assertEquals(CsvParseResult.NotUtf8, ExpenseCsv.parse("$windows1255,a\n"))
    }

    @Test
    fun planSeparatesDuplicatesOfExistingAndOfEarlierRows() {
        val existing = listOf(expense(5, 700, "אוכל", "מים", "2026-12-03"))
        val result = parsed(
            "תאריך,סכום,קטגוריה,תיאור\n" +
                "2026-12-03,7.00,אוכל,מים\n" + // 2: already in the app
                "2026-12-04,7,אוכל,מים\n" + // 3: new
                "2026-12-04,7.00,אוכל,מים\n" + // 4: same as line 3
                "bad,1,a,b\n" // 5: bad
        )
        val plan = ExpenseCsv.plan(result, existing)
        assertEquals(listOf(3), plan.newRows.map { it.lineNumber })
        assertEquals(listOf(2, 4), plan.duplicates.map { it.lineNumber })
        assertEquals(listOf(5), plan.badLines)
        assertTrue(plan.newRows.all { it.expense.id == 0L })
    }
}

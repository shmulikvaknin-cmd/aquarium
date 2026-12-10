package com.expensetracker.app.domain

import com.expensetracker.app.data.Expense
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Reading and writing expenses as CSV, in the same format as expenses.py and the web app:
 * a UTF-8 file with a BOM (so Excel shows Hebrew correctly) and the columns
 * מספר, תאריך, סכום, קטגוריה, תיאור. Import also accepts English headers
 * (date, amount, category, description); the id column is ignored.
 */
object ExpenseCsv {

    private val BOM = Char(0xFEFF) // byte-order mark, so Excel reads the file as UTF-8
    val HEADERS = listOf("מספר", "תאריך", "סכום", "קטגוריה", "תיאור")

    private val headerNames = mapOf(
        "תאריך" to Field.DATE, "date" to Field.DATE,
        "סכום" to Field.AMOUNT, "amount" to Field.AMOUNT,
        "קטגוריה" to Field.CATEGORY, "category" to Field.CATEGORY,
        "תיאור" to Field.DESCRIPTION, "description" to Field.DESCRIPTION,
    )

    private enum class Field { DATE, AMOUNT, CATEGORY, DESCRIPTION }

    /** All expenses as CSV text, oldest first (like expenses.py). */
    fun export(expenses: List<Expense>): String {
        val sb = StringBuilder().append(BOM)
        sb.append(HEADERS.joinToString(",") { quote(it) }).append("\r\n")
        expenses.sortedWith(compareBy<Expense> { it.date }.thenBy { it.id }).forEach { e ->
            val row = listOf(e.id.toString(), e.date, Money.toInputText(e.amountAgorot), e.category, e.description)
            sb.append(row.joinToString(",") { quote(it) }).append("\r\n")
        }
        return sb.toString()
    }

    /** Parses CSV text and checks every row. Never throws. */
    fun parse(text: String): CsvParseResult {
        if (text.contains('�')) return CsvParseResult.NotUtf8
        val content = text.removePrefix(BOM.toString())
        val firstLine = content.lineSequence().firstOrNull().orEmpty()
        // Some spreadsheet programs save with ";" instead of ",".
        val delimiter = if (!firstLine.contains(',') && firstLine.contains(';')) ';' else ','

        val rows = splitRows(content, delimiter)
        if (rows.isEmpty()) return CsvParseResult.Empty

        val columns = rows.first().mapIndexedNotNull { index, name ->
            headerNames[name.trim().lowercase()]?.let { it to index }
        }.toMap()
        if (columns.size < Field.entries.size) return CsvParseResult.MissingColumns

        val valid = mutableListOf<CsvRow>()
        val badLines = mutableListOf<Int>()
        rows.drop(1).forEachIndexed { index, cells ->
            val lineNumber = index + 2 // line 1 is the header
            if (cells.all { it.isBlank() }) return@forEachIndexed
            fun cell(field: Field) = cells.getOrNull(columns.getValue(field)).orEmpty().trim()

            val date = try {
                LocalDate.parse(cell(Field.DATE))
            } catch (e: DateTimeParseException) {
                null
            }
            val result = ExpenseValidator.validate(
                ExpenseInput(cell(Field.AMOUNT), cell(Field.CATEGORY), cell(Field.DESCRIPTION), date)
            )
            if (result is ValidationResult.Valid) valid += CsvRow(lineNumber, result.expense)
            else badLines += lineNumber
        }
        return CsvParseResult.Parsed(valid, badLines)
    }

    /**
     * Splits valid rows into new ones and duplicates: rows with the same date, amount,
     * category and description as an existing expense, or as an earlier row in the file.
     */
    fun plan(parsed: CsvParseResult.Parsed, existing: List<Expense>): ImportPlan {
        val seen = existing.map { key(it) }.toMutableSet()
        val newRows = mutableListOf<CsvRow>()
        val duplicates = mutableListOf<CsvRow>()
        parsed.rows.forEach { row ->
            if (seen.add(key(row.expense))) newRows += row else duplicates += row
        }
        return ImportPlan(newRows, duplicates, parsed.badLines)
    }

    private fun key(e: Expense) = listOf(e.date, e.amountAgorot.toString(), e.category, e.description)

    private fun quote(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' || it == ';' }) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else value

    /** RFC 4180: quoted fields may contain the delimiter, newlines and doubled quotes. */
    private fun splitRows(text: String, delimiter: Char): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var inQuotes = false
        var i = 0
        fun endCell() { row += cell.toString(); cell.clear() }
        fun endRow() { endCell(); rows += row; row = mutableListOf() }

        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == delimiter -> endCell()
                !inQuotes && c == '\r' -> { if (text.getOrNull(i + 1) == '\n') i++; endRow() }
                !inQuotes && c == '\n' -> endRow()
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }
}

/** A valid row from the file, with its line number for messages. */
data class CsvRow(val lineNumber: Int, val expense: Expense)

sealed interface CsvParseResult {
    data class Parsed(val rows: List<CsvRow>, val badLines: List<Int>) : CsvParseResult
    data object Empty : CsvParseResult
    data object MissingColumns : CsvParseResult
    data object NotUtf8 : CsvParseResult
}

data class ImportPlan(val newRows: List<CsvRow>, val duplicates: List<CsvRow>, val badLines: List<Int>)

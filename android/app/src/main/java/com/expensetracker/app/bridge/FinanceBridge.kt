package com.expensetracker.app.bridge

import java.time.YearMonth

/*
 * The only contract between the expense tracker and the personal assistant.
 *
 * The expense tracker (data, domain, finance and its screens) and the assistant (planner, assistant, gmail)
 * do not import each other's code. Whatever the assistant may read from the expenses passes through the
 * plain, read-only types in this file. The app shell (ExpenseApplication, ExpenseTrackerApp, DashboardScreen)
 * builds them. Nothing here can change, pay or send anything.
 *
 * This package depends on neither side. ArchitectureTest enforces all of this.
 */

/** One expense, as the assistant sees it. Same fields and order as the stored expense. */
data class SpendingRecord(
    val id: Long,
    val amountAgorot: Long,
    val category: String,
    val description: String,
    /** "YYYY-MM-DD" */
    val date: String,
)

/** What the assistant may read from the expense tracker, at one moment. */
data class FinanceSnapshot(
    val records: List<SpendingRecord> = emptyList(),
    /** The answer to "מה מצב התקציב?" for a month, written by the expense tracker. Null: not available. */
    val budgetAnswer: ((YearMonth) -> String)? = null,
) {
    companion object {
        val EMPTY = FinanceSnapshot()
        const val NO_BUDGET_DATA = "אין כרגע נתוני תקציב."
    }
}

/** Shekel amounts as text, the same way in every screen: 123450 -> "1,234.50 ש״ח". */
object Shekels {

    /** Largest amount accepted: 100 million shekels. Keeps sums far from overflow. */
    const val MAX_AGOROT: Long = 100_000_000L * 100

    private val amountPattern = Regex("""^\d+([.,]\d+)?$""")

    /**
     * Parses "25", "25.5", "25,50" into agorot. Null when the text is not a number,
     * has more than 2 decimals, is zero or negative, or is too large.
     */
    fun parseAgorot(text: String): Long? {
        val clean = text.trim().replace(" ", "")
        if (clean.isEmpty() || clean.startsWith("-") || !amountPattern.matches(clean)) return null
        val parts = clean.replace(',', '.').split('.')
        val whole = parts[0]
        val fraction = parts.getOrElse(1) { "" }
        if (fraction.length > 2 || whole.length > 12) return null
        val agorot = whole.toLong() * 100 + fraction.padEnd(2, '0').toLong()
        return if (agorot in 1..MAX_AGOROT) agorot else null
    }

    /** 123450 -> "1234.50", for putting back into an amount field when editing. */
    fun toInputText(agorot: Long): String = "${agorot / 100}.${(agorot % 100).toString().padStart(2, '0')}"

    fun format(agorot: Long): String = "${formatNumber(agorot)} ש״ח"

    /** 123450 -> "1,234.50" (no currency). */
    fun formatNumber(agorot: Long): String {
        val sign = if (agorot < 0) "-" else ""
        val abs = kotlin.math.abs(agorot)
        val whole = (abs / 100).toString().reversed().chunked(3).joinToString(",").reversed()
        val fraction = (abs % 100).toString().padStart(2, '0')
        return "$sign$whole.$fraction"
    }
}

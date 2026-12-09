package com.expensetracker.app.domain

/** Converting between text the user types and amounts in agorot. */
object Money {

    /** Largest amount accepted: 100 million shekels. Keeps sums far from overflow. */
    const val MAX_AGOROT: Long = 100_000_000L * 100

    private val amountPattern = Regex("""^\d+([.,]\d+)?$""")

    /**
     * Parses "25", "25.5", "25,50" into agorot.
     * Returns null if the text is not a number, has more than 2 decimals,
     * is zero or negative, or is too large.
     */
    fun parseAgorot(text: String): Long? = when (val result = parse(text)) {
        is AmountResult.Valid -> result.agorot
        else -> null
    }

    fun parse(text: String): AmountResult {
        val clean = text.trim().replace(" ", "")
        if (clean.isEmpty()) return AmountResult.Empty
        if (clean.startsWith("-")) return AmountResult.NotPositive
        if (!amountPattern.matches(clean)) return AmountResult.NotANumber

        val parts = clean.replace(',', '.').split('.')
        val whole = parts[0]
        val fraction = parts.getOrElse(1) { "" }
        if (fraction.length > 2) return AmountResult.TooManyDecimals
        if (whole.length > 12) return AmountResult.TooLarge

        val agorot = whole.toLong() * 100 + fraction.padEnd(2, '0').toLong()
        return when {
            agorot <= 0 -> AmountResult.NotPositive
            agorot > MAX_AGOROT -> AmountResult.TooLarge
            else -> AmountResult.Valid(agorot)
        }
    }

    /** 123450 -> "1,234.50 ש״ח" */
    fun format(agorot: Long): String = "${formatNumber(agorot)} ש״ח"

    /** 123450 -> "1,234.50" (no currency), also used to fill the edit field. */
    fun formatNumber(agorot: Long): String {
        val sign = if (agorot < 0) "-" else ""
        val abs = kotlin.math.abs(agorot)
        val whole = (abs / 100).toString().reversed().chunked(3).joinToString(",").reversed()
        val fraction = (abs % 100).toString().padStart(2, '0')
        return "$sign$whole.$fraction"
    }

    /** 123450 -> "1234.50", for putting back into the amount field when editing. */
    fun toInputText(agorot: Long): String = "${agorot / 100}.${(agorot % 100).toString().padStart(2, '0')}"
}

sealed interface AmountResult {
    data class Valid(val agorot: Long) : AmountResult
    data object Empty : AmountResult
    data object NotANumber : AmountResult
    data object NotPositive : AmountResult
    data object TooManyDecimals : AmountResult
    data object TooLarge : AmountResult
}

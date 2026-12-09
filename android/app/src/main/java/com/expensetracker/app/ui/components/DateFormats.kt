package com.expensetracker.app.ui.components

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateFormats {
    private val hebrew = Locale.forLanguageTag("he")
    private val dayFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    private val monthFormatter = DateTimeFormatter.ofPattern("LLLL yyyy", hebrew)

    /** "2026-12-01" -> "01/12/2026". Falls back to the stored text if it can't be read. */
    fun day(isoDate: String): String =
        runCatching { LocalDate.parse(isoDate).format(dayFormatter) }.getOrDefault(isoDate)

    fun day(date: LocalDate): String = date.format(dayFormatter)

    /** 2026-12 -> "דצמבר 2026" */
    fun month(month: YearMonth): String = month.format(monthFormatter)
}

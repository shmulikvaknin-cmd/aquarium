package com.expensetracker.app.planner.image

import com.expensetracker.app.bridge.Shekels
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Where an item read from an image will be saved. The user chooses before saving. */
enum class ImageSaveAs(val label: String) {
    EVENT("אירוע"), TASK("משימה"), REMINDER("תזכורת"), EXPENSE("הוצאה")
}

/**
 * Fields read from an image. A field that was not found with confidence stays empty and is shown
 * as "חסר מידע" in the confirmation screen. Nothing is invented.
 */
data class ImageDraft(
    val title: String = "",
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val place: String = "",
    val amountAgorot: Long? = null,
    val rawText: String = "",
) {
    fun dueAt(zone: ZoneId): Long? = date?.atTime(time ?: LocalTime.of(9, 0))?.atZone(zone)?.toInstant()?.toEpochMilli()
}

/**
 * Reads title, date, time, place and amount out of OCR text. Pure functions, so they can be tested
 * without a phone. Dates and amounts are read from digits, which OCR reads reliably even in a
 * Hebrew screenshot; a Hebrew title or place is only taken when a line clearly carries one.
 */
object ImageTextParser {

    private val DATE_DOTS = Regex("""\b(\d{1,2})[./](\d{1,2})[./](\d{2,4})\b""")
    private val DATE_ISO = Regex("""\b(\d{4})-(\d{1,2})-(\d{1,2})\b""")
    private val TIME = Regex("""\b([01]?\d|2[0-3]):([0-5]\d)\b""")
    private val AMOUNT = Regex("""(?:₪|ש"ח|שח|ILS)?\s*(\d{1,3}(?:,\d{3})*(?:\.\d{1,2})?|\d+(?:\.\d{1,2})?)\s*(?:₪|ש"ח|שח|ILS)""")
    private val PLACE_HINT = Regex("""(?:כתובת|מיקום|איפה|בית|רחוב|שדרות|מרפאה|סניף)\s*[:\-]?\s*(.+)""")

    fun parse(text: String, today: LocalDate): ImageDraft {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val date = findDate(text, today)
        val time = TIME.find(text)?.let { LocalTime.of(it.groupValues[1].toInt(), it.groupValues[2].toInt()) }
        val amount = findAmount(text)
        val place = lines.firstNotNullOfOrNull { line ->
            PLACE_HINT.find(line)?.groupValues?.get(1)?.trim()?.takeIf { it.length in 3..80 }
        } ?: ""
        return ImageDraft(
            title = findTitle(lines),
            date = date,
            time = time,
            place = place,
            amountAgorot = amount,
            rawText = text.trim(),
        )
    }

    private fun findDate(text: String, today: LocalDate): LocalDate? {
        DATE_ISO.find(text)?.let { m ->
            runCatching {
                return LocalDate.of(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            }
        }
        for (m in DATE_DOTS.findAll(text)) {
            val day = m.groupValues[1].toInt()
            val month = m.groupValues[2].toInt()
            var year = m.groupValues[3].toInt()
            if (year < 100) year += 2000
            val date = runCatching { LocalDate.of(year, month, day) }.getOrNull() ?: continue
            // A screenshot of an appointment is about the near future, not years away.
            if (date.year in today.year - 1..today.year + 2) return date
        }
        return null
    }

    private fun findAmount(text: String): Long? {
        val candidates = AMOUNT.findAll(text).mapNotNull { m ->
            Shekels.parseAgorot(m.groupValues[1].replace(",", ""))
        }.toList()
        return candidates.maxOrNull()
    }

    /**
     * The first line that looks like a title: letters, not mostly digits, not a date or a time.
     * When no line qualifies the title stays empty and is marked missing.
     */
    private fun findTitle(lines: List<String>): String {
        return lines.firstOrNull { line ->
            val letters = line.count { it.isLetter() }
            letters >= 3 && letters * 2 >= line.length &&
                !DATE_DOTS.containsMatchIn(line) && !TIME.containsMatchIn(line) &&
                line.length <= 80
        } ?: ""
    }
}

/** The confirmed fields from the image screen, after the user edited them. */
data class ImageSaveRequest(
    val title: String,
    val dueAt: Long?,
    val date: LocalDate?,
    val place: String,
    val amountAgorot: Long?,
    val saveAs: ImageSaveAs,
)

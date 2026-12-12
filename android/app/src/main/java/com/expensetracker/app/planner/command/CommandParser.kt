package com.expensetracker.app.planner.command

import com.expensetracker.app.planner.logic.ExpensePeriod
import com.expensetracker.app.planner.model.Priority
import com.expensetracker.app.planner.model.Repeat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/**
 * Turns a typed Hebrew command into a [ParsedCommand]. Simple word rules that run on the phone: it understands
 * common phrasings, not every sentence, and leaves anything unclear to [CommandAgent] to ask about.
 */
object CommandParser {

    private val niqqud = Regex("[\\u0591-\\u05C7]")
    private val spaces = Regex("\\s+")

    private const val B = "(?<=^|\\s)" // start of a word (\b does not work with Hebrew letters)
    private const val E = "(?=\\s|$)" // end of a word

    /** Hebrew number words that speech recognition writes instead of digits ("שתי דקות"). */
    private val numberWords: Map<String, Long> = mapOf(
        "אחת" to 1, "אחד" to 1, "שתי" to 2, "שתיים" to 2, "שני" to 2, "שניים" to 2, "שלוש" to 3, "שלושה" to 3,
        "ארבע" to 4, "ארבעה" to 4, "חמש" to 5, "חמישה" to 5, "שש" to 6, "שישה" to 6, "שבע" to 7, "שבעה" to 7,
        "שמונה" to 8, "תשע" to 9, "תשעה" to 9, "עשר" to 10, "עשרה" to 10, "חמש עשרה" to 15, "רבע" to 15,
        "עשרים" to 20, "עשרים וחמש" to 25, "שלושים" to 30, "ארבעים" to 40, "ארבעים וחמש" to 45, "חמישים" to 50,
        "שישים" to 60, "תשעים" to 90,
    ).mapValues { it.value.toLong() }

    /** The words above, longest first so "חמש עשרה" wins over "חמש". */
    private val NUMBER_WORDS = numberWords.keys.sortedByDescending { it.length }.joinToString("|")

    private val weekdays = linkedMapOf(
        "ראשון" to DayOfWeek.SUNDAY, "שני" to DayOfWeek.MONDAY, "שלישי" to DayOfWeek.TUESDAY,
        "רביעי" to DayOfWeek.WEDNESDAY, "חמישי" to DayOfWeek.THURSDAY, "שישי" to DayOfWeek.FRIDAY,
        "שבת" to DayOfWeek.SATURDAY,
    )
    private const val WEEKDAY = "(ראשון|שני|שלישי|רביעי|חמישי|שישי|שבת)"

    private val hourWords = linkedMapOf(
        "אחת עשרה" to 11, "שתים עשרה" to 12, "שתיים עשרה" to 12,
        "אחת" to 1, "שתיים" to 2, "שתים" to 2, "שלוש" to 3, "ארבע" to 4, "חמש" to 5, "שש" to 6,
        "שבע" to 7, "שמונה" to 8, "תשע" to 9, "עשר" to 10,
    )
    private val minuteWords = linkedMapOf(
        "וחצי" to 30, "ורבע" to 15, "ועשרים" to 20, "ועשרה" to 10, "ועשר" to 10, "וחמישה" to 5, "וחמש" to 5,
        "וארבעים" to 40,
    )

    private val reminderTrigger = Regex(
        "^(?:בבקשה |אפשר |תוכל |תוכלי )?(?:תזכיר לי|תזכירי לי|הזכר לי|הזכירי לי|תזכיר|תזכירי|" +
            "צור תזכורת|תיצור תזכורת|קבע תזכורת|תקבע תזכורת|הוסף תזכורת|תוסיף תזכורת|תזכורת)(?:\\s*:)?(?:\\s+|$)"
    )
    private val taskTrigger = Regex(
        "^(?:בבקשה |אפשר )?(?:הוסף משימה|תוסיף משימה|הוסיפי משימה|תוסיפי משימה|צור משימה|תיצור משימה|" +
            "משימה חדשה|משימה)(?:\\s*:)?(?:\\s+|$)"
    )

    private val meetingTrigger = Regex(
        "^(?:בבקשה |אפשר )?(?:(?:קבע|תקבע|קבעי|תקבעי|צור|תיצור|הוסף|תוסיף|תכניס|תכניסי|רשום|תרשום|תזמן|תתזמן)(?: לי)? )?" +
            "(?:פגישה|פגישת)(?:\\s*:)?(?:\\s+|$)"
    )

    private const val VERB = "(?:הוסף|תוסיף|תוסיפי|הוסיפי|להוסיף|שים|תשים|תשימי|רשום|תרשום|תרשמי|תכניס|תכניסי|הכנס)"
    private const val TO_LIST = "ל(?:רשימת|רשימה של|הרשימה של|רשימה)"
    private val listItemsThenName = Regex("^(?:$VERB\\s+)?(.+?)\\s+$TO_LIST\\s+(.+)$")
    private val listNameThenItems = Regex("^$VERB\\s+$TO_LIST\\s+(\\S+)\\s*[:\\-]?\\s+(.+)$")
    private val listItemsOnly = Regex("^$VERB\\s+(.+)$")
    private val shopping = Regex("^(?:צריך לקנות|צריכים לקנות|לקנות|תקנה|תקני|קנה|קני)\\s+(.+)$")

    fun parse(text: String, today: LocalDate, now: LocalDateTime = today.atStartOfDay()): ParsedCommand {
        val clean = normalize(text)
        if (clean.isEmpty()) return ParsedCommand.Unknown

        waitingTrigger.find(clean)?.let { return parseWaiting(clean.substring(it.range.last + 1)) }
        meetingTrigger.find(clean)?.let { m ->
            val t = parseTask(clean.substring(m.range.last + 1), reminder = true, today, now)
            val title = if (m.value.contains("פגישת") && t.title.isNotBlank()) "פגישת ${t.title}" else meetingTitle(t.title)
            return t.copy(meeting = true, title = title)
        }
        reminderTrigger.find(clean)?.let { return parseTask(clean.substring(it.range.last + 1), reminder = true, today, now) }
        taskTrigger.find(clean)?.let { return parseTask(clean.substring(it.range.last + 1), reminder = false, today, now) }
        parseList(clean)?.let { return it }
        if (budgetWord.containsMatchIn(clean)) return ParsedCommand.BudgetQuestion
        parseExpenseQuestion(clean)?.let { return it }
        parseTaskQuestion(clean)?.let { return it }
        return ParsedCommand.Unknown
    }

    private val waitingTrigger = Regex("^(?:אני\\s+)?(?:מחכה|ממתין|ממתינה|מחכים|ממתינים)(?:\\s+|$)")
    private val aboutWords = setOf("על", "לגבי", "בנוגע")

    /** "לתשובה מדני על ההצעה" → who "דני", what "תשובה על ההצעה". Nothing found → both empty (the agent asks). */
    fun parseWaiting(rest: String): ParsedCommand.Waiting {
        val words = rest.trim().split(' ').filter { it.isNotEmpty() }
        val aboutAt = words.indexOfFirst { it in aboutWords }.let { if (it < 0) words.size else it }
        val before = words.subList(0, aboutAt)
        val about = if (aboutAt < words.size) words.subList(aboutAt + 1, words.size).joinToString(" ") else ""
        val whoAt = before.indexOfFirst { it.length > 2 && it.startsWith("מ") }
        val who = if (whoAt < 0) "" else (listOf(before[whoAt].drop(1)) + before.drop(whoAt + 1)).joinToString(" ")
        val pre = (if (whoAt < 0) before else before.subList(0, whoAt))
            .mapIndexed { i, w -> if (i == 0 && w.length > 2 && w.startsWith("ל")) w.drop(1) else w }
            .joinToString(" ")
        val what = listOf(pre, about).filter { it.isNotBlank() }.joinToString(" על ")
        return ParsedCommand.Waiting(who.trim(), what.trim())
    }

    private val budgetWord = Regex("(^|\\s)(ה|ב|ל|מה)?תקציב")

    /** Removes niqqud and end punctuation, joins "ב-9" to "ב9", and collapses spaces. Commas are kept for lists. */
    fun normalize(text: String): String =
        text.replace(niqqud, "")
            .replace(Regex("אחה[\"״]צ"), "אחר הצהריים")
            .replace(Regex("לפנה[\"״]צ"), "בבוקר")
            .replace(Regex("[?!؟]"), " ")
            .replace(Regex("(?<=^|\\s)([בל])[\\-־–]\\s?"), "$1")
            .replace(spaces, " ")
            .trim()
            .trimEnd('.', ',', ';')
            .trim()

    // ---- Tasks and reminders ----

    private fun parseTask(body: String, reminder: Boolean, today: LocalDate, now: LocalDateTime): ParsedCommand.CreateTask {
        var rest = " $body "
        var w = WhenWords()
        var priority = Priority.NORMAL

        fun take(regex: Regex, onMatch: (MatchResult) -> Unit): Boolean {
            val m = regex.find(rest) ?: return false
            onMatch(m)
            rest = rest.removeRange(m.range).let { " $it " }
            return true
        }

        take(Regex("$B(?:בלי|ללא) (?:מועד|תאריך|שעה|תזכורת|התראה)$E")) { w = w.copy(noDate = true) }
        take(Regex("$B(?:חשוב|חשובה|דחוף|דחופה|בדחיפות)$E")) { priority = Priority.HIGH }

        // Repeats.
        take(Regex("$B(?:כל|בכל|מדי) (?:יום )?$WEEKDAY$E")) { m ->
            w = w.copy(repeat = Repeat.WEEKLY, date = today.with(TemporalAdjusters.nextOrSame(weekdays.getValue(m.groupValues[1]))))
        } || take(Regex("$B(?:כל|בכל|מדי) (\\d{1,2}) ?(?:ב|ל)חודש$E")) { m ->
            val day = m.groupValues[1].toInt()
            if (day in 1..31) w = w.copy(repeat = Repeat.MONTHLY, date = nextDayOfMonth(today, day))
        } || take(Regex("$B(?:כל|בכל|מדי) (יום|בוקר|ערב|לילה)$E")) { m ->
            val part = when (m.groupValues[1]) { "בוקר" -> DayPart.MORNING; "ערב" -> DayPart.EVENING; "לילה" -> DayPart.NIGHT; else -> null }
            w = w.copy(repeat = Repeat.DAILY, dayPart = part ?: w.dayPart)
        } || take(Regex("$B(?:(?:כל|בכל|מדי) שבוע|שבועי|שבועית)$E")) { w = w.copy(repeat = Repeat.WEEKLY) }
        || take(Regex("$B(?:(?:כל|בכל|מדי) חודש|חודשי|חודשית)$E")) { w = w.copy(repeat = Repeat.MONTHLY) }

        // "בעוד חצי שעה", "בעוד 10 דקות", "בעוד יומיים".
        // Spoken numbers come as words: "בעוד שתי דקות", "בעוד עשרים דקות", "בעוד שלוש שעות".
        take(Regex("${B}בעוד (?:(\\d{1,3}|$NUMBER_WORDS) )?(חצי שעה|רבע שעה|שעתיים|יומיים|שבועיים|דקה|דקות|שעה|שעות|יום|ימים|שבוע|שבועות)$E")) { m ->
            val n = m.groupValues[1].let { it.toLongOrNull() ?: numberWords[it] } ?: 1L
            when (m.groupValues[2]) {
                "חצי שעה" -> w = w.copy(exact = now.plusMinutes(30))
                "רבע שעה" -> w = w.copy(exact = now.plusMinutes(15))
                "שעתיים" -> w = w.copy(exact = now.plusHours(2))
                "דקה", "דקות" -> w = w.copy(exact = now.plusMinutes(n))
                "שעה", "שעות" -> w = w.copy(exact = now.plusHours(n))
                "יומיים" -> w = w.copy(date = today.plusDays(2))
                "יום", "ימים" -> w = w.copy(date = today.plusDays(n))
                "שבועיים" -> w = w.copy(date = today.plusWeeks(2))
                "שבוע", "שבועות" -> w = w.copy(date = today.plusWeeks(n))
            }
        }

        // "15/12", "ב-15.12.2026"
        take(Regex("$B(?:ב|ל|עד )?(\\d{1,2})[./](\\d{1,2})(?:[./](\\d{2,4}))?$E")) { m ->
            parseDate(m.groupValues[1], m.groupValues[2], m.groupValues[3], today)?.let { w = w.copy(date = it) }
        }

        // Day words.
        take(Regex("$B(?:ל)?מחרתיים$E")) { w = w.copy(date = today.plusDays(2)) }
            || take(Regex("$B(?:ל)?מחר$E")) { w = w.copy(date = today.plusDays(1)) }
            || take(Regex("${B}הערב$E")) { w = w.copy(date = today, dayPart = DayPart.EVENING, saidToday = true) }
            || take(Regex("${B}הלילה$E")) { w = w.copy(date = today, dayPart = DayPart.NIGHT, saidToday = true) }
            || take(Regex("$B(?:ל)?היום$E")) { w = w.copy(date = today, saidToday = true) }
            || take(Regex("$B(?:ב$WEEKDAY|(?:ביום|ליום|יום) $WEEKDAY)(?: (הבא|הקרוב|הזה))?$E")) { m ->
                val name = m.groupValues[1].ifEmpty { m.groupValues[2] }
                if (w.date == null) w = weekdayWords(w, weekdays.getValue(name), m.groupValues[3], today)
            }

        // Times: "21:30", "ב9", "בשעה 9", "בתשע וחצי".
        take(Regex("$B(?:בשעה |ב|ל|עד )?(\\d{1,2}):(\\d{2})$E")) { m ->
            // Written with a colon, it is read as a 24-hour clock ("10:00" is morning, "22:00" evening).
            setHour(m.groupValues[1], m.groupValues[2].toInt())?.let { w = w.copy(hour = it.first, minute = it.second, hourIsExact = true) }
        } || take(Regex("$B(?:בשעה |ב)(\\d{1,2})$E")) { m ->
            setHour(m.groupValues[1], 0)?.let { w = w.copy(hour = it.first, minute = 0, hourIsExact = it.third) }
        } || take(
            Regex(
                "$B(?:בשעה |ב)(${hourWords.keys.joinToString("|")})(?: (${minuteWords.keys.joinToString("|")}))?$E"
            )
        ) { m ->
            w = w.copy(hour = hourWords.getValue(m.groupValues[1]), minute = minuteWords[m.groupValues[2]] ?: 0, hourIsExact = false)
        }

        // Part of the day.
        take(Regex("$B(?:אחר הצהריים|אחרי הצהריים|אחה צ)$E")) { w = w.copy(dayPart = DayPart.AFTERNOON) }
            || take(Regex("$B(?:בבוקר|בבקר|לפני הצהריים)$E")) { w = w.copy(dayPart = DayPart.MORNING) }
            || take(Regex("$B(?:בצהריים|בצהרים|צהריים)$E")) { w = w.copy(dayPart = DayPart.NOON) }
            || take(Regex("$B(?:בערב|לערב)$E")) { w = w.copy(dayPart = DayPart.EVENING) }
            || take(Regex("${B}בלילה$E")) { w = w.copy(dayPart = DayPart.NIGHT) }

        return ParsedCommand.CreateTask(cleanTitle(rest), reminder, w, priority)
    }

    /**
     * A weekday is clear when it is not today and has no "הבא": it is the coming one. "חמישי הבא" means the coming
     * Thursday to some people and the one after to others, and "חמישי" said on a Thursday could be today or next
     * week, so those keep both dates and the agent asks.
     */
    internal fun weekdayWords(w: WhenWords, day: DayOfWeek, modifier: String, today: LocalDate): WhenWords {
        val coming = today.with(TemporalAdjusters.next(day)) // strictly after today
        val isToday = today.dayOfWeek == day
        return when {
            modifier == "הבא" -> {
                w.copy(dateOptions = listOf(coming, coming.plusWeeks(1)))
            }
            isToday -> w.copy(dateOptions = listOf(today, coming))
            else -> w.copy(date = coming)
        }
    }

    /** "עם יוסי" -> "פגישה עם יוסי"; a title that already says what it is stays. */
    private fun meetingTitle(title: String): String = when {
        title.isBlank() -> ""
        title.startsWith("פגישה") -> title
        else -> "פגישה $title"
    }

    /** Hour and minute from digits; the third value says whether the hour is unambiguous. */
    private fun setHour(hourText: String, minute: Int): Triple<Int, Int, Boolean>? {
        val hour = hourText.toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        val exact = hour == 0 || hour >= 13 || hourText.startsWith("0")
        return Triple(hour, minute, exact)
    }

    private fun parseDate(dayText: String, monthText: String, yearText: String, today: LocalDate): LocalDate? {
        val day = dayText.toIntOrNull() ?: return null
        val month = monthText.toIntOrNull() ?: return null
        val year = when {
            yearText.isEmpty() -> null
            yearText.length == 2 -> 2000 + yearText.toInt()
            else -> yearText.toInt()
        }
        return runCatching {
            val date = LocalDate.of(year ?: today.year, month, day)
            if (year == null && date.isBefore(today)) date.plusYears(1) else date
        }.getOrNull()
    }

    private fun nextDayOfMonth(today: LocalDate, day: Int): LocalDate {
        var month = today.withDayOfMonth(1)
        repeat(13) {
            if (day <= month.lengthOfMonth()) {
                val date = month.withDayOfMonth(day)
                if (!date.isBefore(today)) return date
            }
            month = month.plusMonths(1)
        }
        return today
    }

    private val politeWords = setOf("בבקשה", "תודה", "אפשר")

    private fun cleanTitle(rest: String): String {
        var words = rest.replace(spaces, " ").trim().split(' ').filter { it.isNotEmpty() && it !in politeWords }
        // Loose connectors left at the edges after removing the time words ("ב", "ל", "על", "ש-").
        while (words.isNotEmpty() && words.first() in setOf("ב", "ל", "על", "ש", "את", "-", ":", "כי")) words = words.drop(1)
        while (words.isNotEmpty() && words.last() in setOf("ב", "ל", "על", "ו", "-", "עד", "בשעה")) words = words.dropLast(1)
        var title = words.joinToString(" ")
        if (title.length > 2 && title.startsWith("ש") && (title.startsWith("שאני") || title.startsWith("שצריך") || title.startsWith("שיש") || title.startsWith("שאנחנו"))) {
            title = title.drop(1)
        }
        return title.trim().trimEnd(',', '.')
    }

    // ---- Lists ----

    private fun parseList(clean: String): ParsedCommand.AddToList? {
        listNameThenItems.find(clean)?.let { m ->
            return ParsedCommand.AddToList(splitItems(m.groupValues[2]), m.groupValues[1])
        }
        listItemsThenName.find(clean)?.let { m ->
            return ParsedCommand.AddToList(splitItems(m.groupValues[1]), m.groupValues[2])
        }
        shopping.find(clean)?.let { m -> return ParsedCommand.AddToList(splitItems(m.groupValues[1]), "קניות") }
        listItemsOnly.find(clean)?.let { m -> return ParsedCommand.AddToList(splitItems(m.groupValues[1]), null) }
        return null
    }

    /** "חלב, לחם וביצים" -> [חלב, לחם, ביצים]. Without commas, only "X וY" of two single words is split. */
    fun splitItems(text: String): List<String> {
        val parts = text.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toMutableList()
        if (parts.isEmpty()) return emptyList()
        val last = parts.last()
        val split = Regex("^(.+?) ו(\\S{2,})$").find(last)
        if (split != null && (parts.size > 1 || !split.groupValues[1].contains(' '))) {
            parts[parts.size - 1] = split.groupValues[1]
            parts += split.groupValues[2]
        }
        return parts.map { it.trim().trimEnd('.') }.filter { it.isNotEmpty() }
    }

    // ---- Questions ----

    private fun words(clean: String): List<String> =
        clean.replace(Regex("[\\p{P}&&[^\\-]]"), " ").replace(spaces, " ").trim().split(' ').filter { it.isNotEmpty() }

    private fun parseExpenseQuestion(clean: String): ParsedCommand.ExpenseQuestion? {
        val list = words(clean)
        val set = list.toSet()
        val aboutSpending = set.any { it in setOf("הוצאתי", "הוצאות", "ההוצאות", "שילמתי", "הוצאנו", "שילמנו", "הוצאה") }
        val asking = set.any { it in setOf("כמה", "סך", "סכום", "סיכום", "מה", "תראה", "הראה") }
        if (!aboutSpending || !asking) return null

        var rest = " " + list.joinToString(" ") + " "
        var period: ExpensePeriod? = null
        val periods = listOf(
            "(?:ב|ה)?שבוע (?:ה)?שעבר" to ExpensePeriod.LAST_WEEK,
            "(?:ב|ה)?חודש (?:ה)?שעבר" to ExpensePeriod.LAST_MONTH,
            "(?:השבוע|בשבוע הזה|שבוע הזה)" to ExpensePeriod.THIS_WEEK,
            "(?:החודש|בחודש הזה|חודש הזה)" to ExpensePeriod.THIS_MONTH,
            "(?:השנה|בשנה הזו|בשנה הזאת)" to ExpensePeriod.THIS_YEAR,
            "אתמול" to ExpensePeriod.YESTERDAY,
            "(?:היום|להיום)" to ExpensePeriod.TODAY,
        )
        for ((pattern, p) in periods) {
            val m = Regex("$B$pattern$E").find(rest) ?: continue
            period = p
            rest = rest.removeRange(m.range)
            break
        }
        val category = Regex("$B(?:על|בקטגוריה|בקטגוריית|לקטגוריה|קטגוריה)\\s+(.+)$").find(rest.replace(spaces, " ").trim())
            ?.groupValues?.get(1)?.trim()
            ?.takeIf { it.isNotEmpty() && it !in setOf("הכל", "הכול", "סך הכל", "סך הכול") }
        return ParsedCommand.ExpenseQuestion(period, category)
    }

    private fun parseTaskQuestion(clean: String): ParsedCommand.TaskQuestion? {
        val set = words(clean).toSet()
        val aboutTasks = set.any {
            it in setOf("משימות", "המשימות", "תזכורות", "התזכורות", "לעשות", "פתוח", "פתוחות", "פתוחים", "באיחור", "פספסתי")
        }
        val asking = set.any { it in setOf("מה", "אילו", "איזה", "אלו", "כמה", "הראה", "תראה", "תראי", "יש", "רשימת") }
        if (!aboutTasks || !asking) return null
        val scope = when {
            set.any { it in setOf("באיחור", "פספסתי", "שעברו", "שפספסתי") } -> TaskScope.OVERDUE
            set.any { it in setOf("מחר", "למחר") } -> TaskScope.TOMORROW
            set.any { it in setOf("היום", "להיום") } -> TaskScope.TODAY
            else -> TaskScope.OPEN
        }
        return ParsedCommand.TaskQuestion(scope)
    }
}

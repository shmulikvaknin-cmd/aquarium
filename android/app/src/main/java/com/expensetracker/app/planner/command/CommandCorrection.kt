package com.expensetracker.app.planner.command

/**
 * "לא בארבע, בחמש": replaces a part of the command waiting for approval and runs it again, so the user sees the
 * corrected summary before anything is saved. Only an exact part of the command is replaced; nothing is guessed.
 */
object CommandCorrection {

    private val pattern = Regex("^לא\\s+(.+?)(?:\\s*,\\s*|\\s+אלא\\s+|\\s+כי אם\\s+)(?:אלא\\s+)?(.+)$")

    /** True for "לא X, Y" and "לא X אלא Y". */
    fun looksLikeCorrection(text: String): Boolean = pattern.matches(CommandParser.normalize(text))

    /** The corrected command, or null when the wrong part is not in [original]. */
    fun apply(original: String, correction: String): String? {
        val m = pattern.find(CommandParser.normalize(correction)) ?: return null
        val wrong = m.groupValues[1].trim()
        val right = m.groupValues[2].trim()
        if (wrong.isEmpty() || right.isEmpty()) return null
        val base = CommandParser.normalize(original)
        val at = base.indexOf(wrong)
        if (at < 0) return null
        return base.replaceRange(at, at + wrong.length, right)
    }
}

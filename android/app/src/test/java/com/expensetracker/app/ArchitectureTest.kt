package com.expensetracker.app

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Keeps the expense tracker and the personal assistant apart in the code.
 *
 * - EXPENSES (data, domain, finance and the expense screens) never reference the assistant.
 * - ASSISTANT (planner, assistant, gmail) never references the expense code. It reads expenses only through
 *   the plain types in bridge/.
 * - BRIDGE references neither side. DESIGN (theme, icons, dates) is shared and references neither side.
 * - SHELL (app start, navigation, the one database file, the home dashboard) connects the two and may see both.
 *
 * A new source file must be put in one of these groups below, or this test fails.
 */
class ArchitectureTest {

    private enum class Side { EXPENSES, ASSISTANT, BRIDGE, DESIGN, SHELL }

    private val root = File("src/main/java/com/expensetracker/app")

    private val shellFiles = setOf(
        "ExpenseApplication.kt",
        "MainActivity.kt",
        "ui/ExpenseTrackerApp.kt",
        "ui/screens/DashboardScreen.kt",
        "ui/screens/SettingsScreen.kt",
        // One database file for the whole app (its schema history in app/schemas must keep this class name).
        "data/ExpenseDatabase.kt",
    )
    private val designFiles = setOf("ui/components/AppIcons.kt", "ui/components/DateFormats.kt", "ui/components/EmptyState.kt")

    private fun sideOf(path: String): Side? = when {
        path in shellFiles -> Side.SHELL
        path in designFiles || path.startsWith("ui/theme/") -> Side.DESIGN
        path.startsWith("bridge/") -> Side.BRIDGE
        listOf("planner/", "assistant/", "gmail/").any { path.startsWith(it) } -> Side.ASSISTANT
        listOf("data/", "domain/", "finance/", "ui/components/", "ui/screens/").any { path.startsWith(it) } -> Side.EXPENSES
        path == "ui/ExpenseViewModel.kt" -> Side.EXPENSES
        else -> null
    }

    private val assistantCode = Regex("""com\.expensetracker\.app\.(planner|assistant|gmail)\b""")
    private val expenseCode = Regex(
        """com\.expensetracker\.app\.(data|domain|finance|ui\.screens)\b""" +
            """|com\.expensetracker\.app\.ui\.[A-Z]""" +
            """|com\.expensetracker\.app\.ui\.components\.(CategoryStyle|CategoryStyles|ExpenseRow|ImportDialog|DeleteConfirmDialog)\b""",
    )
    private val anyAppCode = Regex("""com\.expensetracker\.app\.(?!bridge\b)""")

    private fun forbidden(side: Side): List<Regex> = when (side) {
        Side.EXPENSES -> listOf(assistantCode)
        Side.ASSISTANT -> listOf(expenseCode)
        Side.BRIDGE -> listOf(anyAppCode)
        Side.DESIGN -> listOf(assistantCode, Regex("""com\.expensetracker\.app\.(data|domain|finance)\b"""))
        Side.SHELL -> emptyList()
    }

    /** The code without comments, so a comment that names a package is not counted. */
    private fun code(file: File): String =
        file.readText()
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            .lineSequence().map { it.substringBefore("//") }.joinToString("\n")

    private val sources: List<Pair<String, File>> by lazy {
        assertTrue("Run from the app module: ${root.absolutePath} is missing", root.isDirectory)
        root.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .map { it.relativeTo(root).invariantSeparatorsPath to it }.toList()
    }

    @Test
    fun everySourceFileBelongsToOneSide() {
        val unknown = sources.map { it.first }.filter { sideOf(it) == null }
        assertTrue("Put these files in a side in ArchitectureTest: $unknown", unknown.isEmpty())
    }

    @Test
    fun expensesAndAssistantDoNotReferenceEachOther() {
        val problems = sources.flatMap { (path, file) ->
            val side = sideOf(path) ?: return@flatMap emptyList()
            val text = code(file)
            forbidden(side).flatMap { rule -> rule.findAll(text).map { "$path ($side) -> ${it.value}" }.toList() }
        }
        assertTrue("Crossings between the expense tracker and the assistant:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun bothSidesAreChecked() {
        // Guards against the rules silently checking nothing (for example after moving the sources).
        val sides = sources.mapNotNull { sideOf(it.first) }.toSet()
        assertTrue(sides.containsAll(listOf(Side.EXPENSES, Side.ASSISTANT, Side.BRIDGE, Side.SHELL)))
    }
}

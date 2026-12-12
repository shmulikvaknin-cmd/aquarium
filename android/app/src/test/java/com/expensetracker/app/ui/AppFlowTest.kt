package com.expensetracker.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import com.expensetracker.app.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Runs the real app (real Room database, real screens) on the JVM with Robolectric,
 * and goes through the main flows a user would. Screenshots are written to
 * app/build/screenshots/ when the system property "screenshots" is set.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class AppFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    /** The app loads expenses in the background; tabs and buttons work once the first screen is shown. */
    @Before
    fun waitUntilLoaded() {
        // The app opens on the home screen; these tests are about the expenses tab.
        rule.waitUntil(15_000) { rule.onAllNodesWithText("דבר עם העוזר").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("הוצאות").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("סך כל ההוצאות").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun field(label: String) = rule.onNode(hasSetTextAction() and hasText(label))

    private fun waitForText(text: String) {
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun screenshot(name: String) {
        val dir = System.getProperty("screenshots") ?: return
        rule.waitForIdle()
        // Draw the activity's view tree into a bitmap (dialogs are separate windows and not included).
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun addExpense(amount: String, category: String, description: String) {
        rule.onNodeWithText("הוצאה חדשה", useUnmergedTree = true).performClick()
        // The editor opens with a navigation transition: wait for its first field before typing.
        rule.waitUntil(15_000) {
            rule.onAllNodes(hasSetTextAction() and hasText("סכום בש״ח", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        field("סכום בש״ח").performTextInput(amount)
        field("קטגוריה").performTextInput(category)
        field("תיאור").performTextInput(description)
        rule.onNodeWithText("שמירה").performClick()
        waitForText("ההוצאה נשמרה.")
    }

    @Test
    fun emptyAppShowsHomeScreen() {
        // Expenses load in the background; wait for the first screen.
        waitForText("סך כל ההוצאות")
        rule.onNodeWithText("סך כל ההוצאות").assertIsDisplayed()
        // This month's total, the daily average and the overall total are all zero.
        rule.onAllNodesWithText("0.00 ש״ח").assertCountEquals(3)
        rule.onNodeWithText("עדיין אין הוצאות.", substring = true).assertIsDisplayed()
        screenshot("01-home-empty")
    }

    @Test
    fun invalidInputShowsErrorsAndSavesNothing() {
        rule.onNodeWithText("הוצאה חדשה", useUnmergedTree = true).performClick()
        rule.onNodeWithText("שמירה").performClick()
        rule.onNodeWithText("נא להזין סכום.").assertIsDisplayed()
        rule.onNodeWithText("נא להזין קטגוריה.").assertIsDisplayed()
        rule.onNodeWithText("נא להזין תיאור.").assertIsDisplayed()

        field("סכום בש״ח").performTextInput("0")
        rule.onNodeWithText("שמירה").performClick()
        rule.onNodeWithText("הסכום חייב להיות גדול מאפס.").assertIsDisplayed()
        screenshot("02-add-errors")

        rule.onNodeWithContentDescription("חזרה").performClick()
        rule.onAllNodesWithText("0.00 ש״ח").assertCountEquals(3)
    }

    @Test
    fun addEditSearchSummarizeAndDelete() {
        addExpense("12", "אוכל", "קפה")
        addExpense("150", "ביגוד", "מעיל")
        addExpense("30.5", "אוכל", "פיצה")
        // Dated today, so the overall total and this month's total match.
        rule.onAllNodesWithText("192.50 ש״ח").assertCountEquals(2)
        screenshot("03-home-with-expenses")

        // Edit: open the coffee, change the amount.
        rule.onNodeWithText("קפה").performClick()
        waitForText("עריכת הוצאה")
        field("סכום בש״ח").performTextReplacement("14")
        screenshot("04-edit")
        rule.onNodeWithText("שמירת שינויים").performClick()
        waitForText("ההוצאה עודכנה.")
        rule.onAllNodesWithText("194.50 ש״ח").assertCountEquals(2)

        // Search on the full list.
        rule.onNodeWithText("רשימה").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("אוכל")
        waitForText("נמצאו 2 הוצאות · 44.50 ש״ח")
        screenshot("05-search")
        rule.onNodeWithContentDescription("ניקוי החיפוש").performClick()

        // Summaries by category and by month.
        rule.onNodeWithText("סיכומים").performClick()
        rule.onNodeWithText("ביגוד").assertIsDisplayed()
        rule.onNodeWithText("44.50 ש״ח").assertIsDisplayed()
        screenshot("06-summary-category")
        rule.onNodeWithText("לפי חודש").performClick()
        rule.onNodeWithText("3 הוצאות").assertIsDisplayed()
        screenshot("07-summary-month")

        // Delete with confirmation, then undo.
        rule.onNodeWithText("רשימה").performClick()
        rule.onNodeWithContentDescription("מחיקת מעיל").performClick()
        screenshot("08-delete-confirm")
        rule.onNodeWithText("מחיקה").performClick()
        waitForText("ההוצאה נמחקה.")
        rule.onNodeWithText("2 הוצאות · 44.50 ש״ח").assertIsDisplayed()
        screenshot("09-deleted")
        rule.onNodeWithText("ביטול").performClick()
        waitForText("ההוצאה שוחזרה.")
        rule.waitUntil(5_000) {
            rule.onAllNodesWithText("3 הוצאות · 194.50 ש״ח").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun csvImportWithDuplicatesThenExport() {
        // The same ViewModel the screens use (scoped to the activity).
        val viewModel = ViewModelProvider(rule.activity, ExpenseViewModel.Factory)[ExpenseViewModel::class.java]

        // With no expenses, export only explains why.
        rule.onNodeWithContentDescription("אפשרויות נוספות").performClick()
        rule.onNodeWithText("ייבוא מקובץ CSV").assertIsDisplayed()
        rule.onNodeWithText("ייצוא לקובץ CSV").performClick()
        waitForText("אין הוצאות לייצוא.")

        addExpense("7", "אוכל", "מים")

        // The system file picker can't run in this test, so hand the file's text to the ViewModel directly.
        val csv = "\uFEFFמספר,תאריך,סכום,קטגוריה,תיאור\r\n" +
            "1,${java.time.LocalDate.now()},7.00,אוכל,מים\r\n" + // duplicate of the one just added
            "2,2026-11-15,120.00,תחבורה,\"דלק, 95\"\r\n" +
            "3,2026-11-16,abc,תחבורה,שגוי\r\n"
        rule.runOnUiThread { viewModel.startImport { csv } }
        waitForText("ייבוא מקובץ CSV")
        rule.onNodeWithText("הוצאות חדשות לייבוא: 1").assertIsDisplayed()
        rule.onNodeWithText("שורות לא תקינות שידולגו: 1 (שורות 4)").assertIsDisplayed()
        rule.onNodeWithText("ייבוא (1)").assertIsDisplayed()
        // Tick the duplicate to import it anyway.
        rule.onNodeWithText("הוצאות שכבר קיימות: 1", substring = true).assertIsDisplayed()
        rule.onNode(isToggleable() and hasText("מים")).performClick()
        rule.onNodeWithText("ייבוא (2)").performClick()
        waitForText("2 הוצאות יובאו בהצלחה.")
        rule.onAllNodesWithText("3 הוצאות").fetchSemanticsNodes().let { assertTrue(it.isNotEmpty()) }

        var exported = ""
        rule.runOnUiThread { viewModel.exportCsv { exported = it } }
        waitForText("3 הוצאות יוצאו לקובץ.")
        assertTrue(exported.startsWith("\uFEFFמספר,תאריך,סכום,קטגוריה,תיאור\r\n2,2026-11-15,120.00,תחבורה,\"דלק, 95\"\r\n"))
        assertTrue(exported.lines().filter { it.isNotEmpty() }.size == 4)
    }
}

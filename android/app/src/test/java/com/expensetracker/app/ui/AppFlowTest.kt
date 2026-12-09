package com.expensetracker.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.expensetracker.app.MainActivity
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
        field("סכום בש״ח").performTextInput(amount)
        field("קטגוריה").performTextInput(category)
        field("תיאור").performTextInput(description)
        rule.onNodeWithText("שמירה").performClick()
        waitForText("ההוצאה נשמרה.")
    }

    @Test
    fun emptyAppShowsHomeScreen() {
        rule.onNodeWithText("סך כל ההוצאות").assertIsDisplayed()
        // Overall total and this month's total are both zero.
        rule.onAllNodesWithText("0.00 ש״ח").assertCountEquals(2)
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
        rule.onAllNodesWithText("0.00 ש״ח").assertCountEquals(2)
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

        // Search on the expenses tab.
        rule.onNodeWithText("הוצאות").performClick()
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
        rule.onNodeWithText("הוצאות").performClick()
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
}

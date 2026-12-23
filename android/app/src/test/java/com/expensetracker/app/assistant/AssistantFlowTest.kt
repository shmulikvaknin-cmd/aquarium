package com.expensetracker.app.assistant

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import com.expensetracker.app.assistant.ui.TODAY_LIST_TAG
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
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
 * Goes through the assistant screens with demo data: no account and no network are used.
 * Screenshots are saved when the system property "screenshots" is set (see README).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@org.junit.Ignore("bisect")
class AssistantFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    /** The app loads expenses in the background; tabs and buttons work once the first screen is shown. */
    @Before
    fun waitUntilLoaded() {
        rule.waitUntil(15_000) { rule.onAllNodesWithText("דבר עם העוזר").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        rule.waitUntil(5_000) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun screenshot(name: String) {
        val dir = System.getProperty("screenshots") ?: return
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File(dir).mkdirs()
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun openAssistant() {
        rule.onNodeWithText("עוזר").performClick()
    }

    @Test
    fun notConnectedStateOffersSettingsAndDemo() {
        openAssistant()
        waitForText("עדיין לא חובר יומן")
        rule.onNodeWithText("להגדרות ולחיבור חשבון").assertIsDisplayed()
        rule.onNodeWithText("נסה עם נתוני הדגמה").assertIsDisplayed()
        screenshot("11-assistant-not-connected")
    }

    @Test
    fun demoModeShowsBriefAndAnswersLocally() {
        openAssistant()
        waitForText("נסה עם נתוני הדגמה")
        rule.onNodeWithText("נסה עם נתוני הדגמה").performClick()
        waitForText("מצב הדגמה", substring = true)
        rule.onNodeWithTag(TODAY_LIST_TAG).performScrollToNode(hasText("מקור: נתוני הדגמה"))
        rule.onNodeWithText("מקור: נתוני הדגמה").assertIsDisplayed()
        rule.onNodeWithTag(TODAY_LIST_TAG).performScrollToNode(hasText("יום הולדת לנועה"))
        rule.onNodeWithText("יום הולדת לנועה").assertExists()
        screenshot("12-assistant-demo-brief")

        rule.onNode(hasSetTextAction()).performTextInput("מה יש לי היום?")
        rule.onNodeWithContentDescription("שליחה").performClick()
        waitForText("היום יש לך 6 אירועים:", substring = true)
        screenshot("13-assistant-demo-answer")

        // The quick prompts come first; scroll the row of chips to this suggestion.
        rule.onNodeWithTag(com.expensetracker.app.planner.ui.PROMPTS_ROW_TAG).performScrollToNode(hasText("מתי הפגישה הבאה?"))
        rule.onNodeWithText("מתי הפגישה הבאה?").performClick()
        // The chip and the user's message bubble.
        rule.waitUntil(5_000) { rule.onAllNodesWithText("מתי הפגישה הבאה?").fetchSemanticsNodes().size >= 2 }
    }

    @Test
    fun settingsHaveSeparateAccountButtonsAndPrivacy() {
        openAssistant()
        waitForText("עדיין לא חובר יומן")
        rule.onNodeWithContentDescription("הגדרות העוזר").performClick()
        waitForText("חשבונות יומן")
        rule.onNodeWithText("חיבור Google").assertIsEnabled()
        // This test build has no Microsoft app registration, so the button explains that and stays off.
        rule.onNodeWithText("לא מוגדר בגרסה זו").assertIsDisplayed()
        rule.onNodeWithText("חיבור Microsoft").assertIsNotEnabled()
        rule.onNodeWithText("הרשאה: קריאת אירועים בלבד", substring = true).assertIsDisplayed()
        screenshot("14-assistant-settings")

        rule.onNodeWithText("מה האפליקציה קוראת ולאן זה נשלח (פרטיות)").performScrollTo().performClick()
        waitForText("לאן זה נשלח")
        assertTrue(rule.onAllNodesWithText("calendar.events.readonly", substring = true).fetchSemanticsNodes().isNotEmpty())
        screenshot("15-assistant-privacy")
    }

    @Test
    fun expenseTrackerStillWorksNextToTheAssistant() {
        rule.onNodeWithText("דבר עם העוזר").assertIsDisplayed()
        openAssistant()
        waitForText("עדיין לא חובר יומן")
        rule.onNodeWithText("הוצאות").performClick()
        waitForText("סך כל ההוצאות")
        rule.onNodeWithText("הוצאה חדשה", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun homeShowsTheDayAndSettingsSwitchTheme() {
        // Home with no data: next task, expenses summary and the quick actions.
        rule.onNodeWithText("הבא בתור").assertIsDisplayed()
        rule.onNodeWithText("אין משימות פתוחות עם מועד", substring = true).assertIsDisplayed()
        rule.onNodeWithText("ההוצאות שלך").assertExists()
        rule.onNodeWithText("הוסף משימה").assertIsDisplayed()
        rule.onNodeWithText("הוסף תזכורת").assertIsDisplayed()
        rule.onNodeWithText("הוסף הוצאה").assertIsDisplayed()
        screenshot("40-home-empty")

        // With demo data the home screen shows the next task and upcoming reminders.
        openAssistant()
        waitForText("נסה עם נתוני הדגמה")
        rule.onNodeWithText("נסה עם נתוני הדגמה").performClick()
        waitForText("מצב הדגמה", substring = true)
        rule.onNodeWithText("בית").performClick()
        waitForText("מצב הדגמה פעיל")
        screenshot("41-home-demo")

        // A quick action opens the task editor.
        rule.onNodeWithText("הוסף משימה").performClick()
        waitForText("שמירה")
        rule.onNodeWithContentDescription("חזרה").performClick()

        // Settings: one place for accounts, privacy, budget, CSV and the theme.
        rule.onNodeWithText("הגדרות").performClick()
        waitForText("ערכת נושא")
        rule.onNodeWithText("פרטיות").assertIsDisplayed()
        rule.onNodeWithText("ייבוא מקובץ CSV").assertIsDisplayed()
        rule.onNodeWithText("כהה").performClick()
        val theme = com.expensetracker.app.ui.theme.ThemeSettings.get(rule.activity)
        rule.waitUntil(5_000) { theme.mode.value == com.expensetracker.app.ui.theme.ThemeMode.DARK }
        screenshot("42-settings-dark")
        rule.onNodeWithText("בית").performClick()
        waitForText("מצב הדגמה פעיל")
        screenshot("43-home-dark")
        rule.onNodeWithText("עוזר").performClick()
        rule.onNodeWithText("משימות").performClick()
        waitForText("חדשה")
        screenshot("44-tasks-dark")
        rule.onNodeWithText("הוצאות").performClick()
        waitForText("סקירה")
        screenshot("45-expenses-dark")
        rule.onNodeWithText("הגדרות").performClick()
        waitForText("ערכת נושא")
        rule.onNodeWithText("לפי הטלפון").performClick()
        rule.waitUntil(5_000) { theme.mode.value == com.expensetracker.app.ui.theme.ThemeMode.SYSTEM }
    }
}

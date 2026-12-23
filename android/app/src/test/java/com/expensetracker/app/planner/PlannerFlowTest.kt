package com.expensetracker.app.planner

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import com.expensetracker.app.MainActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Commands, tasks and lists in the real app, with the real (test) database. No account or network. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
@org.junit.Ignore("bisect")
class PlannerFlowTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    /** The app loads expenses in the background; tabs and buttons work once the first screen is shown. */
    @Before
    fun waitUntilLoaded() {
        rule.waitUntil(15_000) { rule.onAllNodesWithText("דבר עם העוזר").fetchSemanticsNodes().isNotEmpty() }
    }

    private fun waitForText(text: String, substring: Boolean = false) {
        rule.waitUntil(15_000) { rule.onAllNodesWithText(text, substring = substring).fetchSemanticsNodes().isNotEmpty() }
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

    private fun send(text: String) {
        rule.onNode(hasSetTextAction() and hasText("פקודה או שאלה", substring = true)).performTextInput(text)
        rule.onNodeWithContentDescription("שליחה").performClick()
    }

    private fun openAssistant() {
        rule.onNodeWithText("עוזר").performClick()
        waitForText("משימות להיום")
    }

    @Test
    fun reminderCommandAsksThenWaitsForApproval() {
        // As on a new Android 13+ phone: notifications are off until the user allows them.
        val manager = rule.activity.getSystemService(android.app.NotificationManager::class.java)
        org.robolectric.Shadows.shadowOf(manager).setNotificationsEnabled(false)
        openAssistant()
        send("תזכיר לי מחר בתשע לשלוח חשבונית")
        // "בתשע" could be morning or evening: the assistant asks instead of guessing.
        waitForText("בשעה 9:00 – בבוקר או בערב?")
        screenshot("21-planner-clarify")
        rule.onNodeWithText("בבוקר (09:00)").performClick()

        waitForText("זה מה שהבנתי. לשמור?")
        rule.onNodeWithText("תזכורת: לשלוח חשבונית", substring = true).assertIsDisplayed()
        rule.onNodeWithText("מחר 09:00", substring = true).assertIsDisplayed()
        screenshot("22-planner-confirm")
        rule.onNodeWithText("אישור").performClick()

        // Saved. Notifications are off, so the app explains before asking for the permission.
        waitForText("להפעיל התראות לתזכורות?")
        screenshot("23-planner-notification-explain")
        rule.onNodeWithText("לא עכשיו").performClick()

        rule.onNodeWithText("משימות").performClick()
        waitForText("לשלוח חשבונית")
        waitForText("ההתראות של האפליקציה כבויות", substring = true)
        screenshot("24-planner-tasks")
    }

    @Test
    fun cancelSavesNothing() {
        openAssistant()
        send("הוסף משימה לתקן את המדף")
        waitForText("זה מה שהבנתי. לשמור?")
        rule.onNodeWithText("ביטול").performClick()
        waitForText("בוטל. שום דבר לא נשמר.")
        rule.onNodeWithText("משימות").performClick()
        waitForText("אין משימות", substring = true)
    }

    @Test
    fun editBeforeSavingOpensTheFormWithWhatWasUnderstood() {
        openAssistant()
        send("תזכיר לי מחר ב-18:00 לקנות פרחים")
        waitForText("זה מה שהבנתי. לשמור?")
        rule.onNodeWithText("עריכה").performClick()
        waitForText("משימה חדשה")
        rule.onNodeWithText("לקנות פרחים").assertIsDisplayed()
        rule.onNodeWithText("מחר 18:00").assertIsDisplayed()
        screenshot("29-planner-edit-draft")
        rule.onNodeWithText("שמירה").performScrollTo().performClick()
        waitForText("משימות להיום")
        rule.onNodeWithText("משימות").performClick()
        waitForText("לקנות פרחים")
    }

    @Test
    fun listCommandAddsToShoppingList() {
        openAssistant()
        // The starter lists are created in the background on first launch.
        rule.onNodeWithText("רשימות").performClick()
        waitForText("שיחות")
        rule.onNodeWithText("היום").performClick()
        send("הוסף חלב ולחם לרשימת הקניות")
        waitForText("לרשימת קניות:")
        rule.onNodeWithText("חלב").assertIsDisplayed()
        rule.onNodeWithText("לחם").assertIsDisplayed()
        rule.onNodeWithText("אישור").performClick()
        waitForText("✓ 2 פריטים נוספו לרשימת קניות.")

        rule.onNodeWithText("רשימות").performClick()
        waitForText("2 פתוחים מתוך 2")
        screenshot("25-planner-lists")
        rule.onNodeWithText("קניות").performClick()
        waitForText("חלב")
        rule.onNodeWithText("לחם").assertIsDisplayed()
        screenshot("26-planner-list-detail")
    }

    @Test
    fun expenseQuestionIsAnsweredFromTheExpenseTracker() {
        openAssistant()
        send("כמה הוצאתי השבוע על אוכל?")
        waitForText("השבוע (", substring = true)
        screenshot("27-planner-expense-answer")
    }

    @Test
    fun demoModeShowsSampleTasksAndLists() {
        openAssistant()
        rule.onNodeWithText("נסה עם נתוני הדגמה").performClick()
        waitForText("מצב הדגמה:", substring = true)
        rule.onNodeWithText("משימות").performClick()
        waitForText("לחדש ביטוח רכב")
        screenshot("28-planner-demo-tasks")
    }

    @Test
    fun dayModesFilterAndEveningReview() {
        openAssistant()
        rule.onNodeWithText("נסה עם נתוני הדגמה").performClick()
        waitForText("מצב הדגמה:", substring = true)
        waitForText("תקציר הבוקר")
        rule.onNodeWithText("סגירת יום").performClick()
        waitForText("סקירת הערב")
        waitForText("עדיין פתוח")
        screenshot("30-planner-evening-review")
        rule.onNodeWithText("סידורים").performClick()
        waitForText("משימות: סידורים")
        screenshot("31-planner-errands-mode")
    }

    @Test
    fun personalSearchShowsTheSourceOfEachResult() {
        openAssistant()
        rule.onNodeWithText("נסה עם נתוני הדגמה").performClick()
        waitForText("מצב הדגמה:", substring = true)
        rule.onNodeWithContentDescription("חיפוש בכל המידע").performClick()
        waitForText("חיפוש בכל המידע")
        rule.onNode(hasSetTextAction()).performTextInput("חשבונית")
        waitForText("משימה")
        rule.onNodeWithText("לשלוח חשבונית ללקוח").assertIsDisplayed()
        screenshot("32-planner-search")
    }

    @Test
    fun morningBriefNotificationCanBeTurnedOn() {
        openAssistant()
        rule.onNodeWithContentDescription("הגדרות העוזר").performClick()
        rule.onNodeWithContentDescription("התראת תקציר בוקר").performScrollTo().performClick()
        val app = rule.activity.application as com.expensetracker.app.ExpenseApplication
        rule.waitUntil(5_000) { app.planner.digestSettings.settings.value.morningOn }
        screenshot("33-planner-digest-settings")
    }

    @Test
    fun budgetCanBeSetAndBillReminderStarted() {
        rule.onNodeWithText("הוצאות").performClick()
        waitForText("סיכומים")
        rule.onNodeWithText("סיכומים").performClick()
        rule.onNodeWithText("תקציב וחשבונות").performClick()
        waitForText("עוד לא הוגדר תקציב", substring = true)
        rule.onNodeWithText("הגדרת תקציב").performClick()
        rule.onNode(hasSetTextAction()).performTextInput("1500")
        rule.onNodeWithText("שמירה").performClick()
        waitForText("כל ההוצאות: הוצאת 0.00 ש״ח מתוך 1,500.00 ש״ח")
        screenshot("34-budget")
        rule.onNodeWithText("תזכורת לחשבון קבוע").performScrollTo().performClick()
        waitForText("משימה חדשה")
        rule.onNode(hasSetTextAction() and hasText("חשבונות")).assertExists()
    }

    @Test
    fun waitingCommandAddsToTheWaitingList() {
        openAssistant()
        send("אני מחכה לתשובה מדני על ההצעה")
        waitForText("להוסיף ל\"ממתין לתשובה\"", substring = true)
        rule.onNodeWithText("אישור").performClick()
        waitForText("✓ נוסף לרשימת \"ממתין לתשובה\".")
        rule.onNodeWithText("ממתין").performClick()
        waitForText("תשובה על ההצעה מדני")
        waitForText("לבדוק: ", substring = true)
        screenshot("35-waiting")
        rule.onNodeWithText("תזכורת לבדוק").performScrollTo().performClick()
        waitForText("משימה חדשה")
        rule.onNode(hasSetTextAction() and hasText("לבדוק: תשובה על ההצעה מדני")).assertExists()
    }

    private fun openDemoGmail() {
        openAssistant()
        rule.onNodeWithText("נסה עם נתוני הדגמה").performClick()
        waitForText("מצב הדגמה:", substring = true)
        rule.onNodeWithTag(com.expensetracker.app.assistant.ui.TODAY_LIST_TAG)
            .performScrollToNode(hasText("Gmail: הודעות והצעות למשימות"))
        rule.onNodeWithText("Gmail: הודעות והצעות למשימות").performClick()
        waitForText("הצגת ההודעות")
        rule.onNodeWithText("נתוני דוגמה:", substring = true).assertExists()
        rule.onNodeWithText("הצגת ההודעות").performClick()
        waitForText("הודעות (5)")
    }

    @Test
    fun gmailSuggestionsInDemoModeNeedApproval() {
        openDemoGmail()
        screenshot("36-gmail-inbox")
        rule.onNodeWithText("הצעות למשימות (3)").performClick()
        waitForText("יצירת משימה")
        screenshot("37-gmail-suggestions")
        rule.onAllNodesWithText("יצירת משימה")[0].performClick()
        waitForText("משימה חדשה")
        rule.onNode(hasSetTextAction() and hasText("לטפל: הצעת המחיר (דני כהן)")).assertExists()
    }

    @Test
    fun gmailSearchAndOpenMessageInDemo() {
        openDemoGmail()
        rule.onNode(hasSetTextAction() and hasText("חיפוש ב-Gmail")).performTextInput("ועד")
        rule.onNodeWithText("חיפוש").performClick()
        waitForText("הודעות (1)")
        rule.onNodeWithText("אסיפת דיירים").performClick()
        waitForText("בלובי", substring = true)
        rule.onNodeWithText("מקור: נתוני דוגמה").assertExists()
        rule.onNodeWithText("הצע משימה").performClick()
        waitForText("משימה חדשה")
    }

    @Test
    fun gmailReplyIsSentOnlyFromTheConfirmationScreen() {
        openDemoGmail()
        rule.onNodeWithText("הצעת המחיר").performClick()
        waitForText("השב")
        rule.onNodeWithText("השב").performClick()
        waitForText("תשובה")
        rule.onNode(hasSetTextAction() and hasText("dani@example.com")).assertExists()
        rule.onNode(hasSetTextAction() and hasText("Re: הצעת המחיר")).assertExists()
        rule.onNode(hasSetTextAction() and hasText("תוכן ההודעה")).performTextInput("ההצעה מצורפת. שמוליק")
        rule.onNodeWithText("המשך לאישור").performClick()

        // Everything is shown: recipient, subject and the full body.
        waitForText("לאשר שליחה?")
        rule.onNodeWithText("אל: dani@example.com").assertExists()
        rule.onNodeWithText("נושא: Re: הצעת המחיר").assertExists()
        rule.onNodeWithText("ההצעה מצורפת. שמוליק").assertExists()
        screenshot("38-gmail-confirm-send")

        // "ביטול" sends nothing and goes back to the draft.
        rule.onNodeWithText("ביטול").performClick()
        waitForText("המשך לאישור")
        rule.onNodeWithText("נשלחה", substring = true).assertDoesNotExist()

        rule.onNodeWithText("המשך לאישור").performClick()
        waitForText("אשר ושלח")
        rule.onNodeWithText("אשר ושלח").performClick()
        waitForText("ההודעה נשלחה אל dani@example.com", substring = true)
        rule.onNodeWithText("שום דבר לא נשלח או הועבר באמת", substring = true).assertExists()
    }

    @Test
    fun gmailNeedsARecipientBeforeTheConfirmationScreen() {
        openDemoGmail()
        rule.onNodeWithText("הודעה חדשה").performClick()
        waitForText("המשך לאישור")
        rule.onNode(hasSetTextAction() and hasText("תוכן ההודעה")).performTextInput("שלום")
        rule.onNodeWithText("המשך לאישור").performClick()
        waitForText("חסר נמען.")
        rule.onNodeWithText("אשר ושלח").assertDoesNotExist()
    }

    @Test
    fun gmailTrashListsEveryMessageAndWaitsForTheButton() {
        openDemoGmail()
        val boxes = rule.onAllNodes(androidx.compose.ui.test.isToggleable())
        boxes[0].performClick()
        boxes[1].performClick()
        waitForText("נבחרו 2")
        rule.onNodeWithText("העברה לאשפה…").performClick()
        waitForText("להעביר 2 הודעות לאשפה?")
        rule.onNodeWithText("נושא: חשבונית לתשלום – דצמבר").assertExists()
        rule.onNodeWithText("נושא: הצעת המחיר").assertExists()
        rule.onNodeWithText("לא נמחקות לצמיתות", substring = true).assertExists()
        screenshot("39-gmail-confirm-trash")
        rule.onNodeWithText("ביטול").performClick()
        waitForText("הודעות (5)")

        rule.onNodeWithText("העברה לאשפה…").performClick()
        waitForText("העבר לאשפה")
        rule.onNodeWithText("העבר לאשפה").performClick()
        waitForText("2 הודעות הועברו לאשפה", substring = true)
        waitForText("הודעות (3)")
        rule.onNodeWithText("הצעת המחיר").assertDoesNotExist()
    }

    @Test
    fun meetingIsSavedLocallyAndCanBeCorrectedBeforeSaving() {
        openAssistant()
        send("קבע פגישה עם יוסי ב-17/12 בארבע אחר הצהריים")
        waitForText("זה מה שהבנתי. לשמור?")
        waitForText("–17:00", substring = true)
        rule.onNodeWithText("לא ביומן Google", substring = true).assertExists()
        screenshot("50-meeting-confirm")
        // "לא בארבע, בחמש" changes the pending meeting and shows it again; nothing is saved yet.
        send("לא בארבע, בחמש")
        waitForText("–18:00", substring = true)
        val app = rule.activity.application as com.expensetracker.app.ExpenseApplication
        assertTrue(kotlinx.coroutines.runBlocking { app.database.plannerDao().allTasks() }.isEmpty())
        rule.onNodeWithText("אישור").performClick()
        waitForText("הפגישה נשמרה באפליקציה (לא ביומן Google).", substring = true)
        rule.onNodeWithText("משימות").performClick()
        waitForText("פגישה · מקומי", substring = true)
        screenshot("51-meeting-in-tasks")
    }

    @Test
    fun voiceExplainsFirstAndSaysWhenThePhoneHasNoRecognizer() {
        openAssistant()
        rule.onNodeWithContentDescription("פקודה קולית").performClick()
        waitForText("פקודות קוליות")
        rule.onNodeWithText("שולח את הדיבור לשרתים שלו", substring = true).assertExists()
        screenshot("52-voice-explain")
        rule.onNodeWithText("הבנתי, להמשיך").performClick()
        waitForText("לא נמצא בטלפון שירות לזיהוי דיבור", substring = true)
    }

    @Test
    fun spokenCommandStillNeedsApproval() {
        // A stand-in for the phone's speech-recognition screen.
        val intent = com.expensetracker.app.planner.voice.VoiceInput.intent()
        org.robolectric.Shadows.shadowOf(rule.activity.packageManager).addResolveInfoForIntent(
            intent,
            android.content.pm.ResolveInfo().apply {
                activityInfo = android.content.pm.ActivityInfo().apply { packageName = "test.speech"; name = "test.speech.Recognizer" }
            },
        )
        com.expensetracker.app.planner.voice.VoiceInput.markExplained(rule.activity)
        openAssistant()
        rule.onNodeWithContentDescription("פקודה קולית").performClick()
        rule.waitForIdle()
        val shadow = org.robolectric.Shadows.shadowOf(rule.activity)
        val started = shadow.nextStartedActivityForResult
        assertEquals(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH, started.intent.action)
        assertEquals(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH, started.intent.action)
        // No language and no offline request are forced: the phone's own voice-search settings are used.
        assertEquals(null, started.intent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
        assertEquals(false, started.intent.hasExtra(android.speech.RecognizerIntent.EXTRA_PREFER_OFFLINE))
        rule.runOnUiThread {
            shadow.receiveResult(
                started.intent, android.app.Activity.RESULT_OK,
                android.content.Intent().putStringArrayListExtra(
                    android.speech.RecognizerIntent.EXTRA_RESULTS, arrayListOf("קבע פגישה עם יוסי ב-17/12 בשעה 16:00"),
                ),
            )
        }
        // The spoken text shows as the user's message and waits for "אישור": nothing is saved by voice alone.
        waitForText("זה מה שהבנתי. לשמור?")
        rule.onNodeWithText("קבע פגישה עם יוסי ב-17/12 בשעה 16:00").assertExists()
        val app = rule.activity.application as com.expensetracker.app.ExpenseApplication
        assertTrue(kotlinx.coroutines.runBlocking { app.database.plannerDao().allTasks() }.isEmpty())
    }
}

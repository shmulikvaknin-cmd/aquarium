package com.expensetracker.app.planner

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.expensetracker.app.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The command field must stay above the on-screen keyboard (edge-to-edge ignores adjustResize). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class KeyboardInsetsTest {
    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    @Test
    fun commandFieldStaysAboveKeyboard() {
        rule.waitUntil(15_000) { rule.onAllNodes(hasText("סך כל ההוצאות")).fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("עוזר").performClick()
        rule.waitUntil(15_000) { rule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }

        val keyboardPx = 900 // about 300dp at xxhdpi
        rule.runOnUiThread {
            val root = rule.activity.window.decorView
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, keyboardPx))
                .setVisible(WindowInsetsCompat.Type.ime(), true)
                .build()
            ViewCompat.dispatchApplyWindowInsets(root, insets)
        }
        rule.waitForIdle()

        val rootHeight = rule.activity.window.decorView.height.toFloat()
        val fieldBottom = rule.onNode(hasSetTextAction()).fetchSemanticsNode().boundsInRoot.bottom
        assertTrue(
            "field bottom $fieldBottom should be above keyboard top ${(rootHeight - keyboardPx)}",
            fieldBottom <= (rootHeight - keyboardPx),
        )
    }
}

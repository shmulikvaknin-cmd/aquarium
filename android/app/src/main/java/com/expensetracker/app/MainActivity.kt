package com.expensetracker.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.expensetracker.app.ui.ExpenseTrackerApp
import com.expensetracker.app.ui.theme.ExpenseTrackerTheme

class MainActivity : ComponentActivity() {

    /** Set when the app is opened from a reminder notification. */
    private val openTasks = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openTasks.value = intent.getBooleanExtra(EXTRA_OPEN_TASKS, false)
        enableEdgeToEdge()
        setContent {
            ExpenseTrackerTheme {
                // All text is Hebrew, so lay out right-to-left even when the phone's language is not Hebrew.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ExpenseTrackerApp(
                        openTasksRequest = openTasks.value,
                        onOpenTasksHandled = { openTasks.value = false },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_TASKS, false)) openTasks.value = true
    }

    companion object {
        const val EXTRA_OPEN_TASKS = "open_tasks"
    }
}

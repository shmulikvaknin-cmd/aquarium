package com.expensetracker.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.expensetracker.app.ui.ExpenseTrackerApp
import com.expensetracker.app.ui.theme.ExpenseTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExpenseTrackerTheme {
                // All text is Hebrew, so lay out right-to-left even when the phone's language is not Hebrew.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    ExpenseTrackerApp()
                }
            }
        }
    }
}

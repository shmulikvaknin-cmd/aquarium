package com.expensetracker.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = Color(0xFF15803D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBBF7D0),
    onPrimaryContainer = Color(0xFF052E16),
    secondary = Color(0xFF4B635A),
    secondaryContainer = Color(0xFFCDE8DC),
    onSecondaryContainer = Color(0xFF082018),
    background = Color(0xFFF6FBF7),
    surface = Color(0xFFF6FBF7),
    surfaceVariant = Color(0xFFDCE5DE),
    // Cards, bars and menus use these; without them Material 3 falls back to a purple tint.
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F6F1),
    surfaceContainer = Color(0xFFEAF1EC),
    surfaceContainerHigh = Color(0xFFE4ECE6),
    surfaceContainerHighest = Color(0xFFDEE7E0),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4ADE80),
    onPrimary = Color(0xFF003919),
    primaryContainer = Color(0xFF14532D),
    onPrimaryContainer = Color(0xFFBBF7D0),
    secondary = Color(0xFFB2CCC0),
    secondaryContainer = Color(0xFF344B42),
    onSecondaryContainer = Color(0xFFCDE8DC),
    background = Color(0xFF0B1A14),
    surface = Color(0xFF0B1A14),
    surfaceVariant = Color(0xFF2A3A33),
    surfaceContainerLowest = Color(0xFF06110D),
    surfaceContainerLow = Color(0xFF12221B),
    surfaceContainer = Color(0xFF16271F),
    surfaceContainerHigh = Color(0xFF1B2E25),
    surfaceContainerHighest = Color(0xFF22362C),
    error = Color(0xFFF2B8B5),
)

// Slightly larger body text than the default, for easier reading on a phone.
private val AppTypography = Typography().run {
    copy(
        bodyLarge = bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp),
        bodyMedium = bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

val AmountTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp)

@Composable
fun ExpenseTrackerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}

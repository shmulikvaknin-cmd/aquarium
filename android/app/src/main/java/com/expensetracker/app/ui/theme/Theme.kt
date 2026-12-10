package com.expensetracker.app.ui.theme

import android.app.Activity
import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// Night blue as the base, mint for calm accents, coral only for what needs attention.
private val LightColors = lightColorScheme(
    primary = Color(0xFF1F3A68),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6F8),
    onPrimaryContainer = Color(0xFF0B1B36),
    secondary = Color(0xFF0E7C70),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD2F1EB),
    onSecondaryContainer = Color(0xFF00302A),
    tertiary = Color(0xFFB8442D),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE3DB),
    onTertiaryContainer = Color(0xFF4A1206),
    background = Color(0xFFF3F6FA),
    onBackground = Color(0xFF16202E),
    surface = Color(0xFFF3F6FA),
    onSurface = Color(0xFF16202E),
    surfaceVariant = Color(0xFFE1E6EE),
    onSurfaceVariant = Color(0xFF4A5566),
    outline = Color(0xFF7A8597),
    outlineVariant = Color(0xFFD7DDE6),
    // Filled cards use the highest container: white cards on a soft blue-grey background.
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FC),
    surfaceContainer = Color(0xFFEDF1F7),
    surfaceContainerHigh = Color(0xFFF7F9FC),
    surfaceContainerHighest = Color(0xFFFFFFFF),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFAAC7FF),
    onPrimary = Color(0xFF0B2A55),
    primaryContainer = Color(0xFF233F6E),
    onPrimaryContainer = Color(0xFFDCE6F8),
    secondary = Color(0xFF6FD9C8),
    onSecondary = Color(0xFF00382F),
    secondaryContainer = Color(0xFF0F4F47),
    onSecondaryContainer = Color(0xFFD2F1EB),
    tertiary = Color(0xFFFFB4A2),
    onTertiary = Color(0xFF5E1606),
    tertiaryContainer = Color(0xFF7A2C1B),
    onTertiaryContainer = Color(0xFFFFDAD1),
    background = Color(0xFF0D1522),
    onBackground = Color(0xFFE3E8F0),
    surface = Color(0xFF0D1522),
    onSurface = Color(0xFFE3E8F0),
    surfaceVariant = Color(0xFF2A3445),
    onSurfaceVariant = Color(0xFFB4BFCE),
    outline = Color(0xFF8A95A6),
    outlineVariant = Color(0xFF2F3A4B),
    surfaceContainerLowest = Color(0xFF080F19),
    surfaceContainerLow = Color(0xFF131C2A),
    surfaceContainer = Color(0xFF141E2D),
    surfaceContainerHigh = Color(0xFF1D2838),
    surfaceContainerHighest = Color(0xFF1A2434),
    error = Color(0xFFF2B8B5),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

// Slightly larger body text than the default, for easier reading on a phone, and clear headings.
private val AppTypography = Typography().run {
    copy(
        headlineMedium = headlineMedium.copy(fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.copy(fontSize = 17.sp, lineHeight = 24.sp),
        bodyMedium = bodyMedium.copy(fontSize = 15.sp, lineHeight = 21.sp),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

val AmountTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp)

/** Light, dark or as the phone is set. A display preference only; kept in the app's own settings. */
enum class ThemeMode(val label: String) { SYSTEM("לפי הטלפון"), LIGHT("בהיר"), DARK("כהה") }

class ThemeSettings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("ui_settings", Context.MODE_PRIVATE)
    private val _mode = MutableStateFlow(
        prefs.getString(KEY, null)?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM
    )
    val mode: StateFlow<ThemeMode> = _mode.asStateFlow()

    fun set(mode: ThemeMode) {
        prefs.edit().putString(KEY, mode.name).apply()
        _mode.value = mode
    }

    companion object {
        private const val KEY = "theme_mode"
        @Volatile private var instance: ThemeSettings? = null
        fun get(context: Context): ThemeSettings =
            instance ?: synchronized(this) { instance ?: ThemeSettings(context.applicationContext).also { instance = it } }
    }
}

@Composable
fun ExpenseTrackerTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val settings = remember { ThemeSettings.get(context) }
    val mode by settings.mode.collectAsState()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}

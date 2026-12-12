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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.expensetracker.app.R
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

// Deep indigo as the base, teal and magenta as accents, coral only for what needs attention.
// Cards are translucent ("glass") over a softly lit background, so the colourful cards stand out.
private val LightColors = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = Color(0xFFE11D48),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE4E6),
    onTertiaryContainer = Color(0xFF4C0519),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0xFFE2E8F0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    // Filled cards: frosted white over the lit background.
    surfaceContainerHighest = Color(0xC7FFFFFF),
    error = Color(0xFFDC2626),
)

// The main look: a deep night background, dark cards with a fine light edge, bright text and vivid accents.
private val DarkColors = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF3730A3),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF134E4A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFB7185),
    onTertiary = Color(0xFF4C0519),
    tertiaryContainer = Color(0xFF881337),
    onTertiaryContainer = Color(0xFFFFE4E6),
    background = Color(0xFF0B0F19),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0B0F19),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E2638),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF64748B),
    outlineVariant = Color(0x1AFFFFFF),
    surfaceContainerLowest = Color(0xFF070A12),
    surfaceContainerLow = Color(0xFF111827),
    surfaceContainer = Color(0xFF131A29),
    surfaceContainerHigh = Color(0xFF1A2236),
    // Cards: deep slate.
    surfaceContainerHighest = Color(0xFF151C2C),
    inverseSurface = Color(0xFFE2E8F0),
    inverseOnSurface = Color(0xFF0B0F19),
    error = Color(0xFFF87171),
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Heebo, bundled with the app (SIL Open Font License, see assets/licenses). Hebrew and Latin. */
val Heebo = FontFamily(
    Font(R.font.heebo_regular, FontWeight.Normal),
    Font(R.font.heebo_medium, FontWeight.Medium),
    Font(R.font.heebo_semibold, FontWeight.SemiBold),
    Font(R.font.heebo_bold, FontWeight.Bold),
    Font(R.font.heebo_extrabold, FontWeight.ExtraBold),
)

// Heebo everywhere; a large bold headline, bold section titles and slightly larger body text.
private val AppTypography = Typography().run {
    fun TextStyle.h() = copy(fontFamily = Heebo)
    copy(
        displayLarge = displayLarge.h(), displayMedium = displayMedium.h(),
        displaySmall = displaySmall.h().copy(fontWeight = FontWeight.ExtraBold),
        headlineLarge = headlineLarge.h().copy(fontWeight = FontWeight.ExtraBold),
        headlineMedium = headlineMedium.h().copy(fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 38.sp),
        headlineSmall = headlineSmall.h().copy(fontWeight = FontWeight.Bold),
        titleLarge = titleLarge.h().copy(fontWeight = FontWeight.Bold),
        titleMedium = titleMedium.h().copy(fontWeight = FontWeight.Bold),
        titleSmall = titleSmall.h().copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = bodyLarge.h().copy(fontSize = 17.sp, lineHeight = 25.sp),
        bodyMedium = bodyMedium.h().copy(fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = bodySmall.h(),
        labelLarge = labelLarge.h().copy(fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.h().copy(fontWeight = FontWeight.SemiBold),
        labelSmall = labelSmall.h().copy(fontWeight = FontWeight.SemiBold),
    )
}

/** Amounts: bold, with digits of equal width so columns of numbers line up. */
val AmountTextStyle = TextStyle(fontFamily = Heebo, fontWeight = FontWeight.Bold, fontSize = 17.sp, fontFeatureSettings = "tnum")

/** Whether the dark theme is showing, for the few places that draw their own colours (glass, glow). */
val LocalDarkTheme = staticCompositionLocalOf { false }

/** Light, dark or as the phone is set. A display preference only; kept in the app's own settings. */
enum class ThemeMode(val label: String) { SYSTEM("לפי הטלפון"), LIGHT("בהיר"), DARK("כהה") }

class ThemeSettings private constructor(context: Context) {
    private val prefs = context.getSharedPreferences("ui_settings", Context.MODE_PRIVATE)
    private val _mode = MutableStateFlow(
        prefs.getString(KEY, null)?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.DARK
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
    CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

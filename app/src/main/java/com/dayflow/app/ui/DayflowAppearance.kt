package com.dayflow.app.ui

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class AppearanceMode { SYSTEM, DAYLIGHT, DARK }
typealias DayflowThemeMode = AppearanceMode

@Immutable
data class DayflowExtendedColors(
    val bgObsidian: Color, val cardSurface: Color, val cardSurfaceElevated: Color,
    val cardBorder: Color, val mintPrimary: Color, val mintMuted: Color,
    val amberStreak: Color, val streakCardTint: Color, val streakCardBorder: Color,
    val coralAlert: Color, val coralBg: Color, val textPrimary: Color, val textSecondary: Color
)

val DarkDayflowColors = DayflowExtendedColors(
    Color(0xFF090D0B), Color(0xFF131916), Color(0xFF1A221E), Color(0xFF232E28),
    Color(0xFF7CE3A1), Color(0xFF233D2E), Color(0xFFFF9F43), Color(0xFF241A12),
    Color(0xFF4A311D), Color(0xFFFF6B6B), Color(0xFF2D1919), Color(0xFFF2F6F4),
    Color(0xFF8E9B93)
)

val DaylightDayflowColors = DayflowExtendedColors(
    Color(0xFFF5F8F6), Color(0xFFFFFFFF), Color(0xFFEBF2EE), Color(0xFFDCE6E0),
    Color(0xFF1E9E5A), Color(0xFFDDF4E7), Color(0xFFE67E22), Color(0xFFFFF6EC),
    Color(0xFFF5D8B8), Color(0xFFD93838), Color(0xFFFDECEC), Color(0xFF101914),
    Color(0xFF5A6B61)
)

private val DarkMaterialScheme = darkColorScheme(
    primary = DarkDayflowColors.mintPrimary,
    onPrimary = DarkDayflowColors.bgObsidian,
    secondary = DarkDayflowColors.amberStreak,
    background = DarkDayflowColors.bgObsidian,
    onBackground = DarkDayflowColors.textPrimary,
    surface = DarkDayflowColors.cardSurface,
    onSurface = DarkDayflowColors.textPrimary,
    surfaceVariant = DarkDayflowColors.cardSurfaceElevated,
    onSurfaceVariant = DarkDayflowColors.textSecondary,
    outline = DarkDayflowColors.cardBorder,
    error = DarkDayflowColors.coralAlert
)

private val DaylightMaterialScheme = lightColorScheme(
    primary = DaylightDayflowColors.mintPrimary,
    onPrimary = Color.White,
    secondary = DaylightDayflowColors.amberStreak,
    background = DaylightDayflowColors.bgObsidian,
    onBackground = DaylightDayflowColors.textPrimary,
    surface = DaylightDayflowColors.cardSurface,
    onSurface = DaylightDayflowColors.textPrimary,
    surfaceVariant = DaylightDayflowColors.cardSurfaceElevated,
    onSurfaceVariant = DaylightDayflowColors.textSecondary,
    outline = DaylightDayflowColors.cardBorder,
    error = DaylightDayflowColors.coralAlert
)

val DayflowTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Bold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.6.sp)
)

val LocalDayflowColors = staticCompositionLocalOf { DarkDayflowColors }

object DayflowAppearance {
    val colors: DayflowExtendedColors
        @Composable get() = LocalDayflowColors.current
}

// Adapter keeps all existing DAYFLOW screens source-compatible.
data class DayflowPalette(
    val background: Color, val surface: Color, val ink: Color, val muted: Color,
    val accent: Color, val accentSoft: Color, val outline: Color
)

val LocalDayflowPalette = staticCompositionLocalOf {
    DayflowPalette(
        DarkDayflowColors.bgObsidian, DarkDayflowColors.cardSurface,
        DarkDayflowColors.textPrimary, DarkDayflowColors.textSecondary,
        DarkDayflowColors.mintPrimary, DarkDayflowColors.mintMuted,
        DarkDayflowColors.cardBorder
    )
}

private fun DayflowExtendedColors.toDayflowPalette() = DayflowPalette(
    background = bgObsidian, surface = cardSurface, ink = textPrimary,
    muted = textSecondary, accent = mintPrimary, accentSoft = mintMuted,
    outline = cardBorder
)

@Composable
fun DayflowTheme(
    appearanceMode: AppearanceMode = AppearanceMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (appearanceMode) {
        AppearanceMode.SYSTEM -> isSystemInDarkTheme()
        AppearanceMode.DAYLIGHT -> false
        AppearanceMode.DARK -> true
    }
    val extendedColors = if (isDark) DarkDayflowColors else DaylightDayflowColors
    val materialScheme = if (isDark) DarkMaterialScheme else DaylightMaterialScheme
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = Color.Transparent.toArgb()
                window.navigationBarColor = Color.Transparent.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !isDark
                controller.isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalDayflowColors provides extendedColors,
        LocalDayflowPalette provides extendedColors.toDayflowPalette()
    ) {
        MaterialTheme(colorScheme = materialScheme, typography = DayflowTypography) {
            Box(Modifier.fillMaxSize().background(extendedColors.bgObsidian)) {
                content()
            }
        }
    }
}

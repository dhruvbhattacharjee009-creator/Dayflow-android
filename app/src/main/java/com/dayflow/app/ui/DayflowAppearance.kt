package com.dayflow.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke

enum class DayflowThemeMode { DYNAMIC_LIGHT, DYNAMIC_DARK, PASTEL_LIGHT, PASTEL_DARK, DOODLE_LIGHT, DOODLE_DARK, SYSTEM }

data class DayflowPalette(
    val background: Color, val surface: Color, val ink: Color, val muted: Color,
    val accent: Color, val accentSoft: Color, val outline: Color
)

private val DynamicLight = DayflowPalette(Color(0xFFF6F5F2),Color(0xFFFFFFFF),Color(0xFF20211F),Color(0xFF77756F),Color(0xFFE58B4A),Color(0xFFFCEBDD),Color(0xFFE9E4DC))
private val DynamicDark = DayflowPalette(Color(0xFF141413),Color(0xFF222220),Color(0xFFF5F2ED),Color(0xFFAAA49A),Color(0xFFF2A365),Color(0xFF3B2D23),Color(0xFF393631))
private val PastelLight = DayflowPalette(Color(0xFFF8F6F2), Color(0xFFFFFFFF), Color(0xFF292824), Color(0xFF77736C), Color(0xFFE58B4A), Color(0xFFFCEBDD), Color(0xFFECE5DC))
private val PastelDark = DayflowPalette(Color(0xFF171715), Color(0xFF252420), Color(0xFFF5F1E9), Color(0xFFB9B1A5), Color(0xFFF0A36B), Color(0xFF443124), Color(0xFF403B33))
private val DoodleLight = DayflowPalette(Color(0xFFFFFDF6), Color(0xFFFFFFFF), Color(0xFF292A27), Color(0xFF77776E), Color(0xFF6D9C91), Color(0xFFE4F0E9), Color(0xFFE9E6D9))
private val DoodleDark = DayflowPalette(Color(0xFF171C1A), Color(0xFF222A27), Color(0xFFF0F3EC), Color(0xFFB2BEB7), Color(0xFF8FC3B2), Color(0xFF2F4940), Color(0xFF3C4943))

val LocalDayflowPalette = staticCompositionLocalOf { DynamicLight }

@Composable
fun DayflowAppearance(mode: DayflowThemeMode, content: @Composable () -> Unit) {
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val dark = when (mode) {
        DayflowThemeMode.DYNAMIC_DARK, DayflowThemeMode.PASTEL_DARK, DayflowThemeMode.DOODLE_DARK -> true
        DayflowThemeMode.SYSTEM -> systemDark
        else -> false
    }
    val doodle = mode == DayflowThemeMode.DOODLE_LIGHT || mode == DayflowThemeMode.DOODLE_DARK
    val dynamic = mode == DayflowThemeMode.DYNAMIC_LIGHT || mode == DayflowThemeMode.DYNAMIC_DARK || mode == DayflowThemeMode.SYSTEM
    val palette = when {
        dynamic && dark -> DynamicDark
        dynamic -> DynamicLight
        doodle && dark -> DoodleDark
        doodle -> DoodleLight
        dark -> PastelDark
        else -> PastelLight
    }
    val scheme = if (dark) darkColorScheme(
        primary = palette.accent, onPrimary = Color(0xFF171717), background = palette.background,
        surface = palette.surface, onSurface = palette.ink, secondary = palette.muted
    ) else lightColorScheme(
        primary = palette.accent, onPrimary = Color.White, background = palette.background,
        surface = palette.surface, onSurface = palette.ink, secondary = palette.muted
    )
    CompositionLocalProvider(\n        LocalDayflowPalette provides palette,\n        LocalThemeMotionProfile provides motionProfileFor(mode)\n    ) {
        MaterialTheme(colorScheme = scheme) {
            Box(Modifier.fillMaxSize().background(palette.background)) {
                content()
                if (doodle) DoodleAccents(palette)
            }
        }
    }
}

@Composable
private fun DoodleAccents(palette: DayflowPalette) {
    Canvas(Modifier.fillMaxSize()) {
        val stroke = Stroke(width = 2f)
        val points = listOf(
            Offset(size.width * .91f, size.height * .12f),
            Offset(size.width * .08f, size.height * .76f),
            Offset(size.width * .88f, size.height * .88f)
        )
        points.forEachIndexed { index, point ->
            drawCircle(palette.accent.copy(alpha = .13f), radius = 15f + index * 3f, center = point, style = stroke)
            drawLine(palette.accent.copy(alpha = .12f), point + Offset(-8f, 0f), point + Offset(8f, 0f), 2f)
            drawLine(palette.accent.copy(alpha = .12f), point + Offset(0f, -8f), point + Offset(0f, 8f), 2f)
        }
    }
}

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

private val DynamicLight = DayflowPalette(Color(0xFFF5F6FF),Color(0xFFFFFFFF),Color(0xFF17192A),Color(0xFF74778E),Color(0xFF6558E8),Color(0xFFEAE8FF),Color(0xFFE4E5F2))
private val DynamicDark = DayflowPalette(Color(0xFF10111C),Color(0xFF1B1D2D),Color(0xFFF4F2FF),Color(0xFFB6B4CC),Color(0xFFB1A5FF),Color(0xFF302C55),Color(0xFF38394F))
private val PastelLight = DayflowPalette(Color(0xFFFFF9F5), Color(0xFFFFFFFF), Color(0xFF292B35), Color(0xFF777985), Color(0xFFB982A7), Color(0xFFF5E5F0), Color(0xFFECE4E8))
private val PastelDark = DayflowPalette(Color(0xFF191820), Color(0xFF24212D), Color(0xFFF5EFF5), Color(0xFFB8AFBC), Color(0xFFD6A4C5), Color(0xFF493449), Color(0xFF403847))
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
    CompositionLocalProvider(LocalDayflowPalette provides palette) {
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

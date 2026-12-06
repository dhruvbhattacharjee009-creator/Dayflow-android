package com.dayflow.app.ui

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * Shared motion language for DAYFLOW. Keep animation specs here so screens
 * use the same tactile response and can adapt to accessibility preferences.
 */
object DayflowMotion {
    const val MICRO_MS = 180
    const val COMPONENT_MS = 420
    const val SCREEN_MS = 480
    const val STAGGER_MS = 35

    val TactilePress = spring<Float>(dampingRatio = 0.75f, stiffness = 900f)
    val SpatialStandard = spring<Float>(dampingRatio = 0.82f, stiffness = 420f)
    val ExpressiveBounce = spring<Float>(dampingRatio = 0.62f, stiffness = 360f)
    val HeavyMorph = spring<Float>(dampingRatio = 0.88f, stiffness = 260f)

    val EmphasizedDecel = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccel = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardLinear = LinearEasing

    @Composable
    fun isReducedMotion(): Boolean {
        val context = LocalContext.current
        return remember(context) {
            !runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
        }
    }
}

/** Theme-specific rendering adjustments; choreography remains shared. */
data class ThemeMotionProfile(
    val dampingRatio: Float,
    val fadeTailMultiplier: Float,
    val restingShadowDp: Float,
    val liftedShadowDp: Float,
    val interactiveStrokeAlpha: Float,
    val activeStrokeAlpha: Float,
    val microRotationDegrees: Float,
    val particleLimit: Int
)

val LocalThemeMotionProfile = staticCompositionLocalOf {
    ThemeMotionProfile(
        dampingRatio = 0.82f,
        fadeTailMultiplier = 1f,
        restingShadowDp = 2f,
        liftedShadowDp = 6f,
        interactiveStrokeAlpha = 0.12f,
        activeStrokeAlpha = 0.35f,
        microRotationDegrees = 0f,
        particleLimit = 16
    )
}

internal fun motionProfileFor(mode: DayflowThemeMode): ThemeMotionProfile = when (mode) {
    DayflowThemeMode.PASTEL_LIGHT -> ThemeMotionProfile(0.82f, 1.15f, 2f, 8f, 0.12f, 0.35f, 0f, 12)
    DayflowThemeMode.PASTEL_DARK -> ThemeMotionProfile(0.85f, 0.9f, 2f, 6f, 0.12f, 0.35f, 0f, 12)
    DayflowThemeMode.DOODLE_LIGHT -> ThemeMotionProfile(0.60f, 1f, 1f, 5f, 0.16f, 0.42f, 1.5f, 24)
    DayflowThemeMode.DOODLE_DARK -> ThemeMotionProfile(0.88f, 0.9f, 1f, 5f, 0.18f, 0.42f, 0.5f, 24)
    else -> ThemeMotionProfile(0.82f, 1f, 2f, 6f, 0.12f, 0.35f, 0f, 16)
}

@Composable
fun MotionVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    delayMillis: Int = 0,
    content: @Composable () -> Unit
) {
    val reducedMotion = DayflowMotion.isReducedMotion()
    if (reducedMotion) {
        if (visible) Box(modifier) { content() }
        return
    }
    val profile = LocalThemeMotionProfile.current
    val enterDuration = (DayflowMotion.COMPONENT_MS * profile.fadeTailMultiplier).toInt()
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(
            animationSpec = tween(
                durationMillis = enterDuration,
                delayMillis = delayMillis,
                easing = DayflowMotion.EmphasizedDecel
            )
        ) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f),
            initialOffsetY = { (it * 0.10f).toInt() }
        ) + scaleIn(
            initialScale = 0.965f,
            animationSpec = DayflowMotion.SpatialStandard
        ),
        exit = fadeOut(animationSpec = tween(DayflowMotion.MICRO_MS)) +
            slideOutVertically(
                targetOffsetY = { (it * 0.05f).toInt() },
                animationSpec = tween(DayflowMotion.MICRO_MS, easing = DayflowMotion.EmphasizedAccel)
            ) +
            scaleOut(targetScale = 0.985f, animationSpec = tween(DayflowMotion.MICRO_MS))
    ) {
        content()
    }
}

@Composable
fun AnimatedNumber(value: Int, modifier: Modifier = Modifier, suffix: String = "") {
    val reducedMotion = DayflowMotion.isReducedMotion()
    AnimatedContent(
        targetState = value,
        modifier = modifier,
        transitionSpec = {
            if (reducedMotion) {
                fadeIn(tween(100)) togetherWith fadeOut(tween(100))
            } else {
                (fadeIn(tween(220, easing = DayflowMotion.EmphasizedDecel)) +
                    slideInVertically(spring(dampingRatio = 0.82f, stiffness = 420f)) { it / 2 }) togetherWith
                    (fadeOut(tween(140)) + slideOutVertically(tween(160)) { -it / 3 })
            }
        },
        label = "dayflow-number"
    ) { target ->
        Text("$target$suffix", fontWeight = FontWeight.Bold)
    }
}

/**
 * Progress is animated as a draw-phase value. Reading the animation state from
 * Canvas avoids a composition/layout pass for each animation frame.
 */
@Composable
fun DayflowProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    strokeWidth: Float = 10f,
    content: @Composable BoxScope.() -> Unit
) {
    val reducedMotion = DayflowMotion.isReducedMotion()
    val animated = animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) tween(0) else DayflowMotion.SpatialStandard,
        label = "dayflow-progress"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f)
    val progressColor = MaterialTheme.colorScheme.primary

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
            val value = animated.value
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension - strokeWidth * 2.4f) / 2f
            drawArc(
                trackColor,
                -90f,
                360f,
                false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                progressColor,
                -90f,
                360f * value,
                false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (value > 0.005f) {
                val angle = Math.toRadians(-90.0 + 360.0 * value)
                val point = Offset(
                    center.x + kotlin.math.cos(angle).toFloat() * radius,
                    center.y + kotlin.math.sin(angle).toFloat() * radius
                )
                drawCircle(progressColor.copy(alpha = 0.16f), strokeWidth * 1.35f, point)
                drawCircle(progressColor, strokeWidth * 0.48f, point)
            }
        }
        content()
    }
}

/** GPU-friendly press feedback: animated values are applied in graphicsLayer. */
@Composable
fun Modifier.dayflowPressScale(): Modifier {
    val reducedMotion = DayflowMotion.isReducedMotion()
    val pressedState = remember { mutableStateOf(false) }
    val pressed = pressedState.value
    val scale by animateFloatAsState(
        targetValue = if (!reducedMotion && pressed) 0.96f else 1f,
        animationSpec = if (reducedMotion) tween(0) else DayflowMotion.TactilePress,
        label = "dayflow-press-scale"
    )
    val lift by animateFloatAsState(
        targetValue = if (!reducedMotion && pressed) 1.5f else 0f,
        animationSpec = if (reducedMotion) tween(0) else DayflowMotion.TactilePress,
        label = "dayflow-press-lift"
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = lift
        }
        .pointerInput(reducedMotion) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressedState.value = true
                try {
                    waitForUpOrCancellation()
                } finally {
                    pressedState.value = false
                }
            }
        }
}

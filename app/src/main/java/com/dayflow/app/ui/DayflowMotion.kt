package com.dayflow.app.ui

import android.animation.ValueAnimator
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

object DayflowMotion {
    const val MICRO_MS = 180
    const val COMPONENT_MS = 420
    const val SCREEN_MS = 480
    const val STAGGER_MS = 56
}

@Composable
private fun systemMotionEnabled(): Boolean = remember {
    runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
}

@Composable
fun MotionVisibility(visible: Boolean, modifier: Modifier = Modifier, delayMillis: Int = 0, content: @Composable () -> Unit) {
    if (!systemMotionEnabled()) {
        if (visible) Box(modifier) { content() }
        return
    }
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = fadeIn(animationSpec = tween(durationMillis = DayflowMotion.COMPONENT_MS, delayMillis = delayMillis, easing = FastOutSlowInEasing)) +
            slideInVertically(animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f), initialOffsetY = { (it * 0.10f).toInt() }) +
            scaleIn(initialScale = 0.965f, animationSpec = spring(dampingRatio = 0.82f, stiffness = 360f)),
        exit = fadeOut(animationSpec = tween(DayflowMotion.MICRO_MS)) +
            slideOutVertically(targetOffsetY = { (it * 0.05f).toInt() }, animationSpec = tween(DayflowMotion.MICRO_MS, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.985f, animationSpec = tween(DayflowMotion.MICRO_MS))
    ) { content() }
}

@Composable
fun AnimatedNumber(value: Int, modifier: Modifier = Modifier, suffix: String = "") {
    AnimatedContent(targetState = value, modifier = modifier, transitionSpec = {
        (fadeIn(tween(240)) + slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it / 2 }) togetherWith
            (fadeOut(tween(160)) + slideOutVertically(tween(200)) { -it / 3 })
    }, label = "dayflow-number") { target ->
        Text("$target$suffix", modifier = modifier, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DayflowProgressRing(
    progress: Float, modifier: Modifier = Modifier, strokeWidth: Float = 10f,
    content: @Composable BoxScope.() -> Unit
) {
    val motionEnabled = systemMotionEnabled()
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 220f),
        label = "dayflow-progress"
    )
    val pulse = rememberInfiniteTransition(label = "focus-ring-breath")
    val glowState = if (motionEnabled) {
        pulse.animateFloat(initialValue = 0.08f, targetValue = 0.22f,
            animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "focus-ring-glow")
    } else remember { mutableFloatStateOf(0.08f) }
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.62f)
    val progressColor = MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension / 2f
            drawArc(progressColor.copy(alpha = glowState.floatValue), -90f, 360f * animated, false,
                style = Stroke(width = strokeWidth * 2.4f, cap = StrokeCap.Round))
            drawArc(trackColor, -90f, 360f, false, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
            drawArc(progressColor, -90f, 360f * animated, false, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
            if (animated > 0.005f) {
                val angle = Math.toRadians(-90.0 + 360.0 * animated)
                val point = Offset(center.x + kotlin.math.cos(angle).toFloat() * radius,
                    center.y + kotlin.math.sin(angle).toFloat() * radius)
                drawCircle(progressColor.copy(alpha = glowState.floatValue), strokeWidth * 1.8f, point)
                drawCircle(progressColor, strokeWidth * 0.52f, point)
            }
        }
        content()
    }
}

/** Subtle tactile response for interactive surfaces and controls. */
@Composable
fun Modifier.dayflowPressScale(): Modifier {
    val motionEnabled = systemMotionEnabled()
    val pressedState = remember { mutableStateOf(false) }
    val pressed = pressedState.value
    val scale by animateFloatAsState(
        targetValue = if (motionEnabled && pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 680f),
        label = "dayflow-press-scale"
    )
    val lift by animateFloatAsState(targetValue = if (motionEnabled && pressed) 1.5f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 580f), label = "dayflow-press-lift")
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale; translationY = lift }
        .pointerInput(motionEnabled) {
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

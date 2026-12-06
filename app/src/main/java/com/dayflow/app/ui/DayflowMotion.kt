package com.dayflow.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
    const val MICRO_MS = 160
    const val COMPONENT_MS = 260
    const val SCREEN_MS = 360
}

@Composable
fun MotionVisibility(visible: Boolean, modifier: Modifier = Modifier, delayMillis: Int = 0, content: @Composable () -> Unit) {
    AnimatedVisibility(
        visible = visible, modifier = modifier,
        enter = fadeIn(animationSpec = tween(durationMillis = DayflowMotion.COMPONENT_MS, delayMillis = delayMillis)) +
            scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.82f)),
        exit = fadeOut(animationSpec = tween(DayflowMotion.MICRO_MS)) + scaleOut(targetScale = 0.98f, animationSpec = tween(DayflowMotion.MICRO_MS))
    ) { content() }
}

@Composable
fun AnimatedNumber(value: Int, modifier: Modifier = Modifier, suffix: String = "") {
    AnimatedContent(targetState = value, label = "dayflow-number") { target ->
        Text("$target$suffix", modifier = modifier, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DayflowProgressRing(
    progress: Float, modifier: Modifier = Modifier, strokeWidth: Float = 10f,
    content: @Composable BoxScope.() -> Unit
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 240f),
        label = "dayflow-progress"
    )
    val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    val progressColor = MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize().padding(3.dp)) {
            val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            drawArc(trackColor, -90f, 360f, false, style = stroke)
            drawArc(progressColor, -90f, 360f * animated, false, style = stroke)
            if (animated > 0.005f) {
                val angle = Math.toRadians(-90.0 + 360.0 * animated)
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val point = Offset(center.x + kotlin.math.cos(angle).toFloat() * radius,
                    center.y + kotlin.math.sin(angle).toFloat() * radius)
                drawCircle(progressColor.copy(alpha = 0.16f), strokeWidth * 1.2f, point)
            }
        }
        content()
    }
}

/** Subtle tactile response for interactive surfaces and controls. */
@Composable
fun Modifier.dayflowPressScale(): Modifier {
    val pressedState = remember { mutableStateOf(false) }
    val pressed = pressedState.value
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "dayflow-press-scale"
    )
    return this
        .graphicsLayer { scaleX = scale; scaleY = scale }
        .pointerInput(Unit) {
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

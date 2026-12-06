package com.dayflow.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayflow.app.data.DayflowDao
import kotlinx.coroutines.delay

/** A lightweight cinematic reveal; the actual app is already ready beneath the overlay. */
@Composable
fun DayflowLaunch(dao: DayflowDao) {
    var showingIntro by remember { mutableStateOf(true) }
    Box(Modifier.fillMaxSize()) {
        DayflowApp(dao)
        AnimatedVisibility(
            visible = showingIntro,
            exit = fadeOut(tween(480, easing = FastOutSlowInEasing))
        ) {
            DayflowIntroScreen(onSkip = { showingIntro = false })
        }
    }
    LaunchedEffect(Unit) {
        delay(2050)
        showingIntro = false
    }
}

@Composable
private fun DayflowIntroScreen(onSkip: () -> Unit) {
    val motion = rememberInfiniteTransition(label = "dayflow-cinematic-intro")
    val breathe by motion.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb-breathe"
    )
    val orbit by motion.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing)),
        label = "orb-orbit"
    )
    var reveal by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(260)
        reveal = true
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF080D13))
            .clickable(onClick = onSkip),
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.405f)
            val radius = size.minDimension * 0.205f * breathe
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x553D9DAB), Color(0x183D9DAB), Color.Transparent),
                    center = center,
                    radius = radius * 2.2f
                ),
                radius = radius * 2.2f,
                center = center
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFB9F3E8), Color(0xFF55B6B4), Color(0xFF183A4A)),
                    center = center - Offset(radius * 0.24f, radius * 0.3f),
                    radius = radius
                ),
                radius = radius * 0.68f,
                center = center
            )
            drawCircle(
                color = Color(0x6678D8D0),
                radius = radius * 1.03f,
                center = center,
                style = Stroke(width = 1.5f)
            )
            drawArc(
                color = Color(0xFFB6EDE2).copy(alpha = 0.78f),
                startAngle = orbit,
                sweepAngle = 112f,
                useCenter = false,
                topLeft = Offset(center.x - radius * 1.12f, center.y - radius * 1.12f),
                size = androidx.compose.ui.geometry.Size(radius * 2.24f, radius * 2.24f),
                style = Stroke(width = 2.4f, cap = StrokeCap.Round)
            )
            for (i in 0..3) {
                val angle = Math.toRadians((orbit + i * 90.0))
                val point = Offset(
                    center.x + kotlin.math.cos(angle).toFloat() * radius * 1.12f,
                    center.y + kotlin.math.sin(angle).toFloat() * radius * 1.12f
                )
                drawCircle(Color(0xFFD3FFF4).copy(alpha = 0.72f), radius = 2.5f, center = point)
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(Modifier.size(178.dp))
            androidx.compose.animation.AnimatedVisibility(
                visible = reveal,
                enter = androidx.compose.animation.fadeIn(tween(650)) +
                    androidx.compose.animation.slideInVertically(tween(650)) { it / 3 }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "DAYFLOW",
                        color = Color(0xFFF1F7F6),
                        fontSize = 27.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 7.sp
                    )
                    Spacer(Modifier.height(13.dp))
                    Text(
                        "Own your time. Shape your day.",
                        color = Color(0xFFA5B8BE),
                        fontSize = 12.sp,
                        letterSpacing = 1.1.sp
                    )
                }
            }
            Spacer(Modifier.height(42.dp))
            Text(
                "TAP TO CONTINUE",
                color = Color(0x668FA9B0),
                fontSize = 9.sp,
                letterSpacing = 2.sp
            )
        }
    }
}

package com.dayflow.app.progress

import com.dayflow.app.ui.*

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Dayflow Color Tokens
val BgObsidian = Color(0xFF090D0B)
val CardSurface = Color(0xFF131916)
val CardSurfaceElevated = Color(0xFF1A221E)
val CardBorder = Color(0xFF232E28)
val MintPrimary = Color(0xFF7CE3A1)
val MintMuted = Color(0xFF233D2E)
val AmberStreak = Color(0xFFFF9F43)
val StreakCardTint = Color(0xFF241A12)
val StreakCardBorder = Color(0xFF4A311D)
val CoralAlert = Color(0xFFFF6B6B)
val CoralBg = Color(0xFF2D1919)
val TextPrimary = Color(0xFFF2F6F4)
val TextSecondary = Color(0xFF8E9B93)

@Composable
fun ProgressScreen(
    focusedMinutes: Int = 145,
    goalMinutes: Int = 90,
    sessionsCount: Int = 4,
    avgMinutes: Int = 36,
    longestMinutes: Int = 50,
    streakDays: Int = 13,
    focusScore: Int = 83,
    completedTasks: Int = 2,
    totalTasks: Int = 6,
    thisWeekMinutes: Int = 415,
    lastWeekMinutes: Int = 665,
    onSetGoalClick: () -> Unit = {},
    onShareClick: () -> Unit = {}
) {
    val scrollState = rememberScrollState()

    Scaffold(
        containerColor = BgObsidian,
        topBar = {
            ProgressTopBar(
                monthYear = "July 2026",
                onShareClick = onShareClick
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Date Selector Bar
            DateSelectorPill(dateText = "Wed, Jul 15", isToday = true)

            // 2. Hero Focus Goal Card
            HeroFocusCard(
                focusedMinutes = focusedMinutes,
                goalMinutes = goalMinutes,
                sessionsCount = sessionsCount,
                avgMinutes = avgMinutes,
                longestMinutes = longestMinutes,
                onSetGoalClick = onSetGoalClick
            )

            // 3. Streak & Focus Score Bento Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StreakBentoCard(
                    days = streakDays,
                    modifier = Modifier.weight(1f)
                )
                FocusScoreBentoCard(
                    score = focusScore,
                    grade = "A",
                    modifier = Modifier.weight(1f)
                )
            }

            // 4. Tasks & Goal Surplus Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CompactStatCard(
                    icon = Icons.Rounded.Checklist,
                    iconTint = MintPrimary,
                    iconBg = MintMuted,
                    label = "Tasks",
                    value = "$completedTasks/$totalTasks",
                    modifier = Modifier.weight(1f)
                )
                val extraMinutes = (focusedMinutes - goalMinutes).coerceAtLeast(0)
                CompactStatCard(
                    icon = Icons.Rounded.HourglassBottom,
                    iconTint = MintPrimary,
                    iconBg = MintMuted,
                    label = if (extraMinutes > 0) "Goal Surplus" else "Remaining",
                    value = if (extraMinutes > 0) "+${extraMinutes}m" else "${goalMinutes - focusedMinutes}m",
                    modifier = Modifier.weight(1f)
                )
            }

            // 5. Weekly Comparison Card
            WeeklyComparisonCard(
                thisWeekMinutes = thisWeekMinutes,
                lastWeekMinutes = lastWeekMinutes
            )

            Spacer(modifier = Modifier.height(88.dp)) // Clearance for floating bottom nav
        }
    }
}

@Composable
private fun ProgressTopBar(
    monthYear: String,
    onShareClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Eco,
                    contentDescription = null,
                    tint = MintPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Progress",
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = monthYear,
                color = TextSecondary,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 30.dp, top = 2.dp)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { /* Reset to today */ },
                modifier = Modifier
                    .size(38.dp)
                    .background(CardSurface, CircleShape)
                    .border(1.dp, CardBorder, CircleShape)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Today",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Button(
                onClick = onShareClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = TextPrimary,
                    contentColor = BgObsidian
                ),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                shape = CircleShape,
                modifier = Modifier.height(38.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.IosShare,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun DateSelectorPill(dateText: String, isToday: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { },
            modifier = Modifier
                .size(42.dp)
                .background(CardSurface, CircleShape)
                .border(1.dp, CardBorder, CircleShape)
        ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Previous Day", tint = TextPrimary)
        }

        Surface(
            modifier = Modifier
                .weight(1f)
                .height(42.dp),
            shape = CircleShape,
            color = CardSurface,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dateText,
                    color = TextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                if (isToday) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .background(MintMuted, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "TODAY",
                            color = MintPrimary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    }
                }
            }
        }

        IconButton(
            onClick = { },
            modifier = Modifier
                .size(42.dp)
                .background(CardSurface, CircleShape)
                .border(1.dp, CardBorder, CircleShape)
        ) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Next Day", tint = TextPrimary)
        }
    }
}

@Composable
private fun HeroFocusCard(
    focusedMinutes: Int,
    goalMinutes: Int,
    sessionsCount: Int,
    avgMinutes: Int,
    longestMinutes: Int,
    onSetGoalClick: () -> Unit
) {
    val rawProgress = if (goalMinutes > 0) focusedMinutes.toFloat() / goalMinutes else 0f
    val animatedSweep by animateFloatAsState(
        targetValue = (rawProgress.coerceIn(0f, 1f)) * 360f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "ringSweep"
    )
    val percentage = (rawProgress * 100).toInt()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                // Animated Progress Ring
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(116.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 11.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)

                        drawArc(
                            color = MintMuted,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = MintPrimary,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = Size(diameter, diameter),
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$percentage%",
                            color = TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "of goal",
                            color = TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.width(20.dp))

                // Right Column Metrics
                Column {
                    Text(
                        text = "Today",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = formatMinutes(focusedMinutes),
                            color = TextPrimary,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = " / ${goalMinutes}m",
                            color = TextSecondary,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(bottom = 5.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = CircleShape,
                        color = MintMuted,
                        modifier = Modifier.clickable { onSetGoalClick() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.TrackChanges,
                                contentDescription = null,
                                tint = MintPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Set Goal",
                                color = MintPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            HorizontalDivider(
                color = CardBorder,
                modifier = Modifier.padding(vertical = 16.dp)
            )

            // Bottom 3 Sub-Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SubMetricItem(Icons.Rounded.Bolt, MintPrimary, "$sessionsCount", "Sessions")
                VerticalDivider(modifier = Modifier.height(34.dp), color = CardBorder)
                SubMetricItem(Icons.Rounded.Schedule, Color(0xFF4DA6FF), "${avgMinutes}m", "Average")
                VerticalDivider(modifier = Modifier.height(34.dp), color = CardBorder)
                SubMetricItem(Icons.Rounded.LocalFireDepartment, AmberStreak, "${longestMinutes}m", "Longest")
            }
        }
    }
}

@Composable
private fun SubMetricItem(
    icon: ImageVector,
    tint: Color,
    value: String,
    label: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(label, color = TextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun StreakBentoCard(days: Int, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = StreakCardTint,
        border = BorderStroke(1.dp, StreakCardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = AmberStreak,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Streak", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text("$days", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(4.dp))
                Text("days", color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(bottom = 4.dp))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (days >= 14) "2 weeks strong!" else "Nearly 2 weeks!",
                color = AmberStreak,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun FocusScoreBentoCard(score: Int, grade: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Star,
                    contentDescription = null,
                    tint = Color(0xFFFFD166),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Focus Score", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("$score", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(24.dp)
                        .background(MintMuted, CircleShape)
                ) {
                    Text(grade, color = MintPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text("Based on last 7 days", color = TextSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
private fun CompactStatCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg)
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(label, color = TextSecondary, fontSize = 12.sp)
                Text(value, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun WeeklyComparisonCard(thisWeekMinutes: Int, lastWeekMinutes: Int) {
    val diffPercent = if (lastWeekMinutes > 0) {
        (((thisWeekMinutes - lastWeekMinutes).toFloat() / lastWeekMinutes) * 100).toInt()
    } else 0
    val isPositive = diffPercent >= 0
    val maxMinutes = maxOf(thisWeekMinutes, lastWeekMinutes, 1)

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = CardSurface,
        border = BorderStroke(1.dp, CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VS LAST WEEK",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.8.sp
                )
                Box(
                    modifier = Modifier
                        .background(if (isPositive) MintMuted else CoralBg, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${if (isPositive) "↗" else "↘"} ${kotlin.math.abs(diffPercent)}%",
                        color = if (isPositive) MintPrimary else CoralAlert,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("This Week", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(formatMinutes(thisWeekMinutes), color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { thisWeekMinutes.toFloat() / maxMinutes },
                        color = MintPrimary,
                        trackColor = CardSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text("Last Week", color = TextSecondary, fontSize = 12.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(formatMinutes(lastWeekMinutes), color = TextSecondary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { lastWeekMinutes.toFloat() / maxMinutes },
                        color = TextSecondary.copy(alpha = 0.5f),
                        trackColor = CardSurfaceElevated,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

private fun formatMinutes(totalMinutes: Int): String {
    val h = totalMinutes / 60
    val m = totalMinutes % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

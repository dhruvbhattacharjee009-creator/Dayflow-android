package com.dayflow.app

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayflow.app.data.HabitEntity
import com.dayflow.app.data.TaskEntity
import com.dayflow.app.ui.DayflowPalette
import com.dayflow.app.ui.LocalDayflowPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class ProgressLog(val minutes: Int, val study: Boolean, val timestamp: Long)
private data class ProgressDay(val start: Long, val label: String, val minutes: Int)
private const val PROGRESS_DAY_MS = 86_400_000L

@Composable
fun ProgressScreen(
    tasks: List<TaskEntity>,
    habits: List<HabitEntity>,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = LocalDayflowPalette.current
    val prefs = remember { context.getSharedPreferences("dayflow_study_intelligence", 0) }
    val settings = remember { context.getSharedPreferences("dayflow_progress", 0) }
    var goal by remember { mutableIntStateOf(settings.getInt("daily_goal_minutes", 90).coerceIn(15, 480)) }
    var showGoalSheet by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    var selectedDay by remember { mutableLongStateOf(progressDayStart(System.currentTimeMillis())) }

    DisposableEffect(context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                refresh++
                selectedDay = progressDayStart(System.currentTimeMillis()).takeIf { selectedDay > it } ?: selectedDay
            }
        }
        val owner = androidx.lifecycle.ProcessLifecycleOwner.get()
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val logs = remember(refresh) {
        prefs.getStringSet("sessions", emptySet()).orEmpty().mapNotNull(::decodeProgressLog)
    }
    val todayStart = remember(refresh) { progressDayStart(System.currentTimeMillis()) }
    val selectedLogs = logs.filter {
        it.study && progressDayStart(it.timestamp) == selectedDay
    }
    val focusedMinutes = selectedLogs.sumOf { it.minutes }
    val sessionCount = selectedLogs.size
    val average = if (sessionCount == 0) 0 else focusedMinutes / sessionCount
    val longest = selectedLogs.maxOfOrNull { it.minutes } ?: 0
    val goalProgress = focusedMinutes.toFloat() / goal.coerceAtLeast(1)
    val percentage = (goalProgress * 100).toInt()
    val isToday = selectedDay == todayStart
    val selectedCalendar = Calendar.getInstance().apply { timeInMillis = selectedDay }
    val dateText = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(selectedDay))
    val monthText = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(selectedDay))

    val weekStart = progressWeekStart(selectedDay)
    val weekDays = (0..6).map { offset ->
        val start = weekStart + offset * PROGRESS_DAY_MS
        val dayLogs = logs.filter { it.study && it.timestamp >= start && it.timestamp < start + PROGRESS_DAY_MS }
        ProgressDay(
            start = start,
            label = SimpleDateFormat("EE", Locale.getDefault()).format(Date(start)),
            minutes = dayLogs.sumOf { it.minutes }
        )
    }
    val thisWeek = weekDays.sumOf { it.minutes }
    val lastWeekStart = weekStart - 7 * PROGRESS_DAY_MS
    val lastWeek = logs.filter {
        it.study && it.timestamp >= lastWeekStart && it.timestamp < weekStart
    }.sumOf { it.minutes }
    val streak = progressStreak(logs, todayStart)
    val doneTasks = tasks.count { it.isDone }
    val doneHabits = habits.count { it.completedToday }

    Column(
        modifier = modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        ProgressHeader(
            month = monthText,
            palette = palette,
            onShare = {
                val shareText = "DAYFLOW Progress · " + dateText +
                    "\nStudy logged: " + focusedMinutes + " min of " + goal + " min" +
                    "\nSessions: " + sessionCount +
                    "\nStudy streak: " + streak + " days" +
                    "\nTasks currently completed: " + doneTasks + "/" + tasks.size +
                    "\nHabits currently completed: " + doneHabits + "/" + habits.size
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                context.startActivity(Intent.createChooser(send, "Share DAYFLOW progress"))
            }
        )

        ProgressDateSelector(
            dateText = dateText,
            isToday = isToday,
            palette = palette,
            onPrevious = { selectedDay -= PROGRESS_DAY_MS },
            onNext = { if (selectedDay < todayStart) selectedDay += PROGRESS_DAY_MS },
            onToday = { selectedDay = todayStart }
        )

        ProgressHeroCard(
            minutes = focusedMinutes,
            goal = goal,
            percentage = percentage,
            sessions = sessionCount,
            average = average,
            longest = longest,
            palette = palette,
            onSetGoal = { showGoalSheet = true }
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProgressBentoCard(
                icon = Icons.Rounded.LocalFireDepartment,
                title = "Study streak",
                value = streak.toString() + " days",
                subtitle = if (streak == 1) "A fresh start" else "Keep the rhythm",
                tint = Color(0xFFE89A55),
                palette = palette,
                modifier = Modifier.weight(1f)
            )
            ProgressBentoCard(
                icon = Icons.Rounded.CheckCircle,
                title = "Tasks done",
                value = doneTasks.toString() + "/" + tasks.size,
                subtitle = "Current task list",
                tint = palette.accent,
                palette = palette,
                modifier = Modifier.weight(1f)
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProgressBentoCard(
                icon = Icons.Rounded.SelfImprovement,
                title = "Habits",
                value = doneHabits.toString() + "/" + habits.size,
                subtitle = "Completed today",
                tint = Color(0xFF72AFA0),
                palette = palette,
                modifier = Modifier.weight(1f)
            )
            ProgressBentoCard(
                icon = Icons.Rounded.Schedule,
                title = "Goal status",
                value = if (focusedMinutes >= goal) "+" + (focusedMinutes - goal) + "m" else (goal - focusedMinutes).toString() + "m",
                subtitle = if (focusedMinutes >= goal) "Goal reached" else "Remaining today",
                tint = Color(0xFF789DCE),
                palette = palette,
                modifier = Modifier.weight(1f)
            )
        }

        WeeklyComparisonCard(thisWeek, lastWeek, palette)
        WeeklyActivityCard(
            days = weekDays,
            selectedDay = selectedDay,
            goal = goal,
            palette = palette,
            onSelectDay = { selectedDay = it }
        )

        Surface(
            color = palette.accentSoft,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(Modifier.padding(15.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Lightbulb, null, tint = palette.accent, modifier = Modifier.size(19.dp))
                Spacer(Modifier.width(9.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("A note on your numbers", color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Study time, session averages, streaks and weekly totals come only from sessions you manually log in Study Intelligence. Tasks and habits reflect their current lists; DAYFLOW does not invent historical activity.",
                        color = palette.muted, fontSize = 11.sp, lineHeight = 16.sp
                    )
                }
            }
        }
        Spacer(Modifier.height(92.dp))
    }

    if (showGoalSheet) {
        ProgressGoalSheet(
            currentGoal = goal,
            palette = palette,
            onDismiss = { showGoalSheet = false },
            onSave = { value ->
                goal = value
                settings.edit().putInt("daily_goal_minutes", value).apply()
                showGoalSheet = false
            }
        )
    }
}

@Composable
private fun ProgressHeader(month: String, palette: DayflowPalette, onShare: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text("YOUR MOMENTUM", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            Text("Progress", color = palette.ink, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
            Text(month, color = palette.muted, fontSize = 13.sp)
        }
        FilledTonalButton(
            onClick = onShare,
            shape = CircleShape,
            colors = ButtonDefaults.filledTonalButtonColors(containerColor = palette.accentSoft, contentColor = palette.accent),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Icon(Icons.Rounded.IosShare, null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Share", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ProgressDateSelector(
    dateText: String,
    isToday: Boolean,
    palette: DayflowPalette,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToday: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onPrevious,
            modifier = Modifier.size(42.dp).background(palette.surface, CircleShape)
        ) { Icon(Icons.Rounded.ChevronLeft, "Previous day", tint = palette.ink) }

        Surface(
            modifier = Modifier.weight(1f).height(42.dp),
            color = palette.surface,
            shape = CircleShape,
            border = BorderStroke(1.dp, palette.outline)
        ) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(dateText, color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                if (isToday) {
                    Spacer(Modifier.width(8.dp))
                    Surface(color = palette.accentSoft, shape = RoundedCornerShape(6.dp)) {
                        Text("TODAY", Modifier.padding(horizontal = 7.dp, vertical = 3.dp), color = palette.accent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        IconButton(
            onClick = onNext,
            enabled = !isToday,
            modifier = Modifier.size(42.dp).background(palette.surface, CircleShape)
        ) {
            Icon(Icons.Rounded.ChevronRight, "Next day", tint = if (isToday) palette.muted.copy(alpha = .35f) else palette.ink)
        }
        if (!isToday) {
            IconButton(onClick = onToday, modifier = Modifier.size(38.dp)) {
                Icon(Icons.Rounded.Today, "Jump to today", tint = palette.accent)
            }
        }
    }
}

@Composable
private fun ProgressHeroCard(
    minutes: Int,
    goal: Int,
    percentage: Int,
    sessions: Int,
    average: Int,
    longest: Int,
    palette: DayflowPalette,
    onSetGoal: () -> Unit
) {
    val sweep by animateFloatAsState(
        targetValue = (minutes.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f,
        animationSpec = tween(850, easing = FastOutSlowInEasing),
        label = "progress-ring"
    )
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(25.dp),
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 10.dp.toPx()
                        val diameter = size.minDimension - stroke
                        val topLeft = Offset(stroke / 2f, stroke / 2f)
                        drawArc(palette.accentSoft, -90f, 360f, false, topLeft, Size(diameter, diameter), style = Stroke(stroke, cap = StrokeCap.Round))
                        drawArc(palette.accent, -90f, sweep, false, topLeft, Size(diameter, diameter), style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(percentage.toString() + "%", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text("of goal", color = palette.muted, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.width(17.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("STUDY LOGGED", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                    Text(progressFormat(minutes), color = palette.ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text("Daily goal · " + goal + " min", color = palette.muted, fontSize = 12.sp)
                    TextButton(onClick = onSetGoal, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                        Icon(Icons.Rounded.TrackChanges, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Edit goal", fontSize = 12.sp)
                    }
                }
            }
            HorizontalDivider(color = palette.outline.copy(alpha = .65f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                ProgressMetric("Sessions", sessions.toString(), palette)
                ProgressMetric("Average", average.toString() + "m", palette)
                ProgressMetric("Longest", longest.toString() + "m", palette)
            }
        }
    }
}

@Composable
private fun ProgressMetric(label: String, value: String, palette: DayflowPalette) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(value, color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(label, color = palette.muted, fontSize = 10.sp)
    }
}

@Composable
private fun ProgressBentoCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    value: String,
    subtitle: String,
    tint: Color,
    palette: DayflowPalette,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = palette.surface,
        shape = RoundedCornerShape(19.dp),
        border = BorderStroke(1.dp, palette.outline)
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, color = palette.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            Text(value, color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, color = palette.muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun WeeklyComparisonCard(thisWeek: Int, lastWeek: Int, palette: DayflowPalette) {
    val maxValue = maxOf(thisWeek, lastWeek, 1)
    val delta = if (lastWeek > 0) ((thisWeek - lastWeek) * 100f / lastWeek).toInt() else 0
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(21.dp),
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("WEEKLY COMPARISON", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                    Text("Your study rhythm", color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
                if (lastWeek > 0) {
                    Surface(color = palette.accentSoft, shape = RoundedCornerShape(8.dp)) {
                        Text(
                            (if (delta >= 0) "↑ " else "↓ ") + abs(delta) + "%",
                            Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            ProgressWeekBar("This week", thisWeek, maxValue, palette.accent, palette)
            ProgressWeekBar("Last week", lastWeek, maxValue, palette.muted.copy(alpha = .6f), palette)
            if (lastWeek == 0) {
                Text("Previous-week comparison will appear after you log sessions in that week.", color = palette.muted, fontSize = 10.sp)
            } else {
                Text((if (delta >= 0) "↑ " else "↓ ") + abs(delta) + "% compared with last week", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ProgressWeekBar(label: String, minutes: Int, maxValue: Int, tint: Color, palette: DayflowPalette) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = palette.muted, fontSize = 11.sp)
            Text(progressFormat(minutes), color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator(
            progress = { minutes.toFloat() / maxValue },
            modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape),
            color = tint,
            trackColor = palette.outline.copy(alpha = .45f)
        )
    }
}

@Composable
private fun WeeklyActivityCard(
    days: List<ProgressDay>,
    selectedDay: Long,
    goal: Int,
    palette: DayflowPalette,
    onSelectDay: (Long) -> Unit
) {
    val selected = days.firstOrNull { it.start == selectedDay }
    val peak = maxOf(days.maxOfOrNull { it.minutes } ?: 0, goal, 1)
    Surface(
        color = palette.surface,
        shape = RoundedCornerShape(21.dp),
        border = BorderStroke(1.dp, palette.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("WEEKLY ACTIVITY", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                Text(
                    if (selected == null) "Select a day" else selected.label + " · " + progressFormat(selected.minutes),
                    color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
            }
            Row(
                Modifier.fillMaxWidth().height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEach { day ->
                    val active = day.start == selectedDay
                    val fraction = (day.minutes.toFloat() / peak).coerceIn(.04f, 1f)
                    Column(
                        Modifier.weight(1f).fillMaxHeight().clickable { onSelectDay(day.start) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(if (day.minutes == 0) "–" else day.minutes.toString(), color = palette.muted, fontSize = 9.sp)
                        Spacer(Modifier.height(5.dp))
                        Box(
                            Modifier.fillMaxWidth().height(83.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                Modifier.fillMaxWidth(.78f).height((75f * fraction).dp)
                                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                                    .background(
                                        when {
                                            active -> palette.accent
                                            day.minutes >= goal -> palette.accent.copy(alpha = .62f)
                                            day.minutes > 0 -> palette.accentSoft
                                            else -> palette.outline.copy(alpha = .35f)
                                        }
                                    )
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(day.label, color = if (active) palette.ink else palette.muted, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Text("Tap a day to view its recorded study sessions above.", color = palette.muted, fontSize = 10.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProgressGoalSheet(
    currentGoal: Int,
    palette: DayflowPalette,
    onDismiss: () -> Unit,
    onSave: (Int) -> Unit
) {
    var value by remember(currentGoal) { mutableIntStateOf(currentGoal) }
    val presets = listOf(45, 60, 90, 120, 180)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = palette.ink
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Daily study goal", color = palette.ink, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Choose a realistic focus target for each day.", color = palette.muted, fontSize = 12.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                FilledIconButton(
                    onClick = { value = (value - 15).coerceAtLeast(15) },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = palette.accentSoft)
                ) { Icon(Icons.Rounded.Remove, "Decrease goal", tint = palette.accent) }
                Text(progressFormat(value), color = palette.accent, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
                FilledIconButton(
                    onClick = { value = (value + 15).coerceAtMost(480) },
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = palette.accentSoft)
                ) { Icon(Icons.Rounded.Add, "Increase goal", tint = palette.accent) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = value == preset,
                        onClick = { value = preset },
                        label = { Text(preset.toString() + "m", fontWeight = FontWeight.SemiBold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accentSoft,
                            selectedLabelColor = palette.accent
                        )
                    )
                }
            }
            Button(
                onClick = { onSave(value) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White)
            ) { Text("Save goal", fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(18.dp))
        }
    }
}

private fun decodeProgressLog(raw: String): ProgressLog? = runCatching {
    val p = raw.split("~")
    ProgressLog(p[3].toInt(), p[4].toBoolean(), p[5].toLong())
}.getOrNull()

private fun progressDayStart(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun progressWeekStart(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
}.timeInMillis

private fun progressStreak(logs: List<ProgressLog>, todayStart: Long): Int {
    val days = logs.filter { it.study }.map { progressDayStart(it.timestamp) }.toSet()
    var cursor = todayStart
    if (cursor !in days) cursor -= PROGRESS_DAY_MS
    var streak = 0
    while (cursor in days && streak < 365) {
        streak++
        cursor -= PROGRESS_DAY_MS
    }
    return streak
}

private fun progressFormat(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours > 0) hours.toString() + "h " + rest + "m" else rest.toString() + "m"
}

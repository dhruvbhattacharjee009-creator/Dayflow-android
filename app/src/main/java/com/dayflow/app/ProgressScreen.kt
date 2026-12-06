package com.dayflow.app

import android.content.Intent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
private const val PROGRESS_DAY_MS = 86_400_000L

@Composable
fun ProgressScreen(tasks: List<TaskEntity>, habits: List<HabitEntity>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val palette = LocalDayflowPalette.current
    val prefs = remember { context.getSharedPreferences("dayflow_study_intelligence", 0) }
    val settings = remember { context.getSharedPreferences("dayflow_progress", 0) }
    var goal by remember { mutableIntStateOf(settings.getInt("daily_goal_minutes", 90)) }
    var goalDialog by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }

    DisposableEffect(context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) refresh++
        }
        val owner = androidx.lifecycle.ProcessLifecycleOwner.get()
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    val logs = remember(refresh) { prefs.getStringSet("sessions", emptySet()).orEmpty().mapNotNull(::decodeProgressLog) }
    val now = remember(refresh) { System.currentTimeMillis() }
    val startToday = progressDayStart(now)
    val today = logs.filter { it.study && it.timestamp >= startToday && it.timestamp < startToday + PROGRESS_DAY_MS }
    val minutes = today.sumOf { it.minutes }
    val count = today.size
    val average = if (count == 0) 0 else minutes / count
    val longest = today.maxOfOrNull { it.minutes } ?: 0
    val doneTasks = tasks.count { it.isDone }
    val doneHabits = habits.count { it.completedToday }
    val startWeek = progressWeekStart(now)
    val thisWeek = logs.filter { it.study && it.timestamp >= startWeek && it.timestamp < startWeek + 7 * PROGRESS_DAY_MS }.sumOf { it.minutes }
    val lastWeek = logs.filter { it.study && it.timestamp >= startWeek - 7 * PROGRESS_DAY_MS && it.timestamp < startWeek }.sumOf { it.minutes }
    val streak = progressStreak(logs, now)
    val percent = (minutes * 100f / goal.coerceAtLeast(1)).toInt()
    val date = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date(now))
    val month = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(now))

    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("YOUR MOMENTUM", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Progress", color = palette.ink, fontSize = 29.sp, fontWeight = FontWeight.ExtraBold)
                Text(month, color = palette.muted, fontSize = 13.sp)
            }
            IconButton(onClick = {
                val summary = "DAYFLOW progress · " + date + "\nStudy logged: " + minutes + " min of " + goal +
                    " min\nStudy sessions: " + count + "\nTasks: " + doneTasks + "/" + tasks.size +
                    "\nHabits: " + doneHabits + "/" + habits.size + "\nStudy streak: " + streak + " days"
                val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, summary) }
                context.startActivity(Intent.createChooser(send, "Share DAYFLOW progress"))
            }) { Icon(Icons.Rounded.IosShare, "Share progress", tint = palette.ink) }
        }

        Surface(color = palette.surface, shape = RoundedCornerShape(17.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Today, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(9.dp))
                Text(date, color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                Text("TODAY", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .7.sp)
            }
        }

        ProgressHero(minutes, goal, percent, count, average, longest, palette) { goalDialog = true }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProgressMini(Icons.Rounded.LocalFireDepartment, "Study streak", "$streak days", if (streak == 1) "A fresh start" else "Keep the rhythm", Color(0xFFE89A55), palette, Modifier.weight(1f))
            ProgressMini(Icons.Rounded.CheckCircle, "Tasks done", doneTasks.toString() + "/" + tasks.size, if (tasks.isEmpty()) "No tasks added" else "Today's checklist", palette.accent, palette, Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ProgressMini(Icons.Rounded.SelfImprovement, "Habits", doneHabits.toString() + "/" + habits.size, "Checked off today", Color(0xFF72AFA0), palette, Modifier.weight(1f))
            ProgressMini(Icons.Rounded.MenuBook, "Study sessions", count.toString(), if (count == 0) "Log a study block" else "Recorded today", Color(0xFF789DCE), palette, Modifier.weight(1f))
        }

        WeeklyProgress(thisWeek, lastWeek, palette)

        Surface(color = palette.accentSoft, shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.Top) {
                Icon(Icons.Rounded.Lightbulb, null, tint = palette.accent, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("A note on your numbers", color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("Study time comes from sessions you manually log in Study Intelligence. Tasks and habits come from your DAYFLOW lists. The dashboard does not invent background activity.", color = palette.muted, fontSize = 11.sp, lineHeight = 16.sp)
                }
            }
        }
        Spacer(Modifier.height(88.dp))
    }

    if (goalDialog) {
        var value by remember(goal) { mutableStateOf(goal.toString()) }
        AlertDialog(
            onDismissRequest = { goalDialog = false },
            title = { Text("Daily study goal", color = palette.ink) },
            text = { OutlinedTextField(value, { value = it.filter(Char::isDigit).take(4) }, label = { Text("Minutes per day") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val parsed = value.toIntOrNull()?.coerceIn(1, 1440)
                    if (parsed != null) { goal = parsed; settings.edit().putInt("daily_goal_minutes", parsed).apply(); goalDialog = false }
                }, enabled = value.toIntOrNull()?.let { it in 1..1440 } == true) { Text("Save goal") }
            },
            dismissButton = { TextButton(onClick = { goalDialog = false }) { Text("Cancel") } },
            containerColor = palette.surface
        )
    }
}

@Composable
private fun ProgressHero(minutes: Int, goal: Int, percent: Int, count: Int, average: Int, longest: Int, palette: DayflowPalette, onGoal: () -> Unit) {
    val sweep by animateFloatAsState((minutes.toFloat() / goal.coerceAtLeast(1)).coerceIn(0f, 1f) * 360f, tween(850, easing = FastOutSlowInEasing), label = "progress-ring")
    Surface(color = palette.surface, shape = RoundedCornerShape(26.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        val stroke = 10.dp.toPx()
                        val diameter = size.minDimension - stroke
                        val topLeft = Offset(stroke / 2f, stroke / 2f)
                        drawArc(palette.outline.copy(alpha = .55f), -90f, 360f, false, topLeft, Size(diameter, diameter), style = Stroke(stroke, cap = StrokeCap.Round))
                        drawArc(palette.accent, -90f, sweep, false, topLeft, Size(diameter, diameter), style = Stroke(stroke, cap = StrokeCap.Round))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$percent%", color = palette.ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text("of goal", color = palette.muted, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.width(17.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("STUDY LOGGED TODAY", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                    Text(progressFormat(minutes), color = palette.ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                    Text("Daily goal · " + goal + " min", color = palette.muted, fontSize = 12.sp)
                    TextButton(onClick = onGoal, contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp)) {
                        Icon(Icons.Rounded.TrackChanges, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Edit goal", fontSize = 12.sp)
                    }
                }
            }
            HorizontalDivider(color = palette.outline.copy(alpha = .65f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                ProgressMetric("Sessions", count.toString(), palette)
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
private fun ProgressMini(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, value: String, detail: String, tint: Color, palette: DayflowPalette, modifier: Modifier) {
    Surface(modifier, color = palette.surface, shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text(title, color = palette.muted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            Text(value, color = palette.ink, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = palette.muted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun WeeklyProgress(thisWeek: Int, lastWeek: Int, palette: DayflowPalette) {
    val maxValue = maxOf(thisWeek, lastWeek, 1)
    Surface(color = palette.surface, shape = RoundedCornerShape(22.dp), border = androidx.compose.foundation.BorderStroke(1.dp, palette.outline), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("WEEKLY STUDY RHYTHM", color = palette.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                Text("This week vs last week", color = palette.ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            ProgressBar("This week", thisWeek, maxValue, palette.accent, palette)
            ProgressBar("Last week", lastWeek, maxValue, palette.muted.copy(alpha = .55f), palette)
            if (lastWeek == 0) Text("Your previous week's study log will appear here once sessions are recorded.", color = palette.muted, fontSize = 10.sp)
            else {
                val delta = ((thisWeek - lastWeek) * 100f / lastWeek).toInt()
                Text((if (delta >= 0) "↑ " else "↓ ") + abs(delta) + "% compared with last week", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ProgressBar(label: String, minutes: Int, maxValue: Int, tint: Color, palette: DayflowPalette) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = palette.muted, fontSize = 11.sp)
            Text(progressFormat(minutes), color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        LinearProgressIndicator({ minutes.toFloat() / maxValue }, Modifier.fillMaxWidth().height(7.dp), color = tint, trackColor = palette.outline.copy(alpha = .45f))
    }
}

private fun decodeProgressLog(raw: String): ProgressLog? = runCatching {
    val p = raw.split("~")
    ProgressLog(p[3].toInt(), p[4].toBoolean(), p[5].toLong())
}.getOrNull()

private fun progressDayStart(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

private fun progressWeekStart(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    add(Calendar.DAY_OF_YEAR, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
}.timeInMillis

private fun progressStreak(logs: List<ProgressLog>, now: Long): Int {
    val days = logs.filter { it.study }.map { progressDayStart(it.timestamp) }.toSet()
    var cursor = progressDayStart(now)
    if (cursor !in days) cursor -= PROGRESS_DAY_MS
    var streak = 0
    while (cursor in days && streak < 365) { streak++; cursor -= PROGRESS_DAY_MS }
    return streak
}

private fun progressFormat(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return if (hours > 0) hours.toString() + "h " + rest + "m" else rest.toString() + "m"
}

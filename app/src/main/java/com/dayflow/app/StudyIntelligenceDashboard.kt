package com.dayflow.app

import android.util.Base64
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayflow.app.ui.LocalDayflowPalette

private enum class LoggedPlatform { YOUTUBE, PW }
private data class LoggedSession(
    val platform: LoggedPlatform,
    val channel: String,
    val topic: String,
    val minutes: Int,
    val study: Boolean,
    val time: Long
)

private fun encodeLoggedSession(s: LoggedSession): String {
    fun e(v: String) = Base64.encodeToString(v.toByteArray(), Base64.NO_WRAP)
    return listOf(s.platform.name, e(s.channel), e(s.topic), s.minutes.toString(), s.study.toString(), s.time.toString()).joinToString("~")
}
private fun decodeLoggedSession(raw: String): LoggedSession? = runCatching {
    val p = raw.split("~")
    fun d(v: String) = String(Base64.decode(v, Base64.NO_WRAP))
    LoggedSession(LoggedPlatform.valueOf(p[0]), d(p[1]), d(p[2]), p[3].toInt(), p[4].toBoolean(), p[5].toLong())
}.getOrNull()

@Composable
fun StudyIntelligenceDashboard() {
    val context = LocalContext.current
    val palette = LocalDayflowPalette.current
    val prefs = remember { context.getSharedPreferences("dayflow_study_intelligence", 0) }
    var sessions by remember { mutableStateOf(prefs.getStringSet("sessions", emptySet()).orEmpty().mapNotNull(::decodeLoggedSession).sortedByDescending { it.time }) }
    var channels by remember { mutableStateOf(prefs.getStringSet("trusted_channels", emptySet()).orEmpty().toSet()) }
    var dialog by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("30") }
    var platform by remember { mutableStateOf(LoggedPlatform.PW) }
    var study by remember { mutableStateOf(true) }

    fun saveSessions(next: List<LoggedSession>) {
        sessions = next.sortedByDescending { it.time }
        prefs.edit().putStringSet("sessions", sessions.map(::encodeLoggedSession).toSet()).apply()
    }
    fun saveChannels(next: Set<String>) {
        channels = next
        prefs.edit().putStringSet("trusted_channels", next).apply()
    }

    val todayStart = remember {
        java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val today = sessions.filter { it.time >= todayStart }
    val studyMinutes = today.filter { it.study }.sumOf { it.minutes }
    val otherMinutes = today.filterNot { it.study }.sumOf { it.minutes }
    val week = (6 downTo 0).map { offset ->
        val day = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -offset) }
        val start = (day.clone() as java.util.Calendar).apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
        }.timeInMillis
        val total = sessions.filter { it.time >= start && it.time < start + 86_400_000L && it.study }.sumOf { it.minutes }
        day.get(java.util.Calendar.DAY_OF_WEEK) to total
    }
    val maxWeek = (week.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    val coach = when {
        studyMinutes == 0 && otherMinutes == 0 -> "Log your first lecture or study block. A small record is enough to begin."
        studyMinutes >= otherMinutes -> "Your logged study time is leading today. Keep your next session focused on one clear topic."
        else -> "Your logged non-study time is higher today. Try one manageable study block, then check in again."
    }

    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("PHASE 3 · STUDY INTELLIGENCE", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Text("Learn with more clarity.", color = palette.ink, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Your learning rhythm across apps and study sessions.", color = palette.muted, fontSize = 13.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudySummary("Study logged", studyMinutes, Modifier.weight(1f))
            StudySummary("Other logged", otherMinutes, Modifier.weight(1f))
        }
        Surface(color = Color(0xFF242522), shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("DAYFLOW COACH", color = Color(0xFFF0A36B), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Your next small step", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(coach, color = Color(0xFFE2DED6), fontSize = 13.sp, lineHeight = 19.sp)
                Text("On-device guidance based only on sessions you log. No remote AI service.", color = Color(0xFFBDB8AE), fontSize = 10.sp)
            }
        }
        StudyCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("LECTURE & STUDY LOG", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("Record a learning session", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Button(onClick = { dialog = "session" }) { Text("＋ Log") }
            }
            Text("Record YouTube or PW sessions with a channel, topic and duration. This gives you per-channel records without pretending Android can read video playback details.", color = palette.muted, fontSize = 11.sp)
        }
        StudyCard {
            Text("LAST 7 DAYS", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("Your study rhythm", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().height(116.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                week.forEach { (day, value) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(if (value == 0) "–" else "${value}m", color = palette.muted, fontSize = 9.sp)
                        Box(Modifier.width(22.dp).height(76.dp).background(palette.outline.copy(alpha = .35f), RoundedCornerShape(10.dp))) {
                            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(value.toFloat() / maxWeek).background(palette.accent, RoundedCornerShape(10.dp)))
                        }
                        Text(listOf("S", "M", "T", "W", "T", "F", "S")[day - 1], color = palette.muted, fontSize = 10.sp)
                    }
                }
            }
            Text("Based on sessions you record in DAYFLOW.", color = palette.muted, fontSize = 10.sp)
        }
        StudyCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("TRUSTED CHANNELS", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("Your educational list", color = palette.ink, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = { dialog = "channel" }) { Text("Add") }
            }
            if (channels.isEmpty()) Text("Add channels you use for learning. Sessions you log from these channels will be marked as study.", color = palette.muted, fontSize = 11.sp)
            channels.sorted().forEach { name ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, Modifier.weight(1f), color = palette.ink, fontSize = 13.sp)
                    TextButton(onClick = { saveChannels(channels - name) }) { Text("Remove") }
                }
            }
            Text("This list is user-managed. Android's Usage Access API reports total YouTube app time, not the current video or channel.", color = palette.muted, fontSize = 10.sp)
        }
        StudyCard {
            Text("RECENT SESSIONS", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            if (sessions.isEmpty()) Text("Your logged sessions will appear here.", color = palette.muted, fontSize = 12.sp)
            sessions.take(8).forEach { item ->
                Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.topic.ifBlank { item.channel.ifBlank { "Study session" } }, color = palette.ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("${item.platform.name} · ${item.channel.ifBlank { "Channel not set" }}", color = palette.muted, fontSize = 10.sp)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("${item.minutes} min", color = palette.ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(if (item.study) "Study" else "Other", color = palette.muted, fontSize = 10.sp)
                    }
                }
                Divider(color = palette.outline.copy(alpha = .5f))
            }
        }
        StudyCard { StudyIntelligencePanel() }
        Text("Privacy: usage totals, trusted channels and manual session logs stay on this device.", color = palette.muted, fontSize = 10.sp)
    }

    if (dialog == "session") {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("Log a study session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = platform == LoggedPlatform.PW, onClick = { platform = LoggedPlatform.PW }, label = { Text("PW") })
                        FilterChip(selected = platform == LoggedPlatform.YOUTUBE, onClick = { platform = LoggedPlatform.YOUTUBE }, label = { Text("YouTube") })
                    }
                    OutlinedTextField(channel, { channel = it }, label = { Text("Channel / teacher") }, singleLine = true)
                    OutlinedTextField(topic, { topic = it }, label = { Text("Topic / lecture") }, singleLine = true)
                    OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(4) }, label = { Text("Minutes") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = study, onClick = { study = true }, label = { Text("Study") })
                        FilterChip(selected = !study, onClick = { study = false }, label = { Text("Other") })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val duration = minutes.toIntOrNull()?.coerceIn(1, 1440)
                    if (duration != null) {
                        val trusted = channels.any { it.equals(channel.trim(), true) }
                        saveSessions(sessions + LoggedSession(platform, channel.trim(), topic.trim(), duration, study || trusted, System.currentTimeMillis()))
                        channel = ""; topic = ""; minutes = "30"; study = true; dialog = ""
                    }
                }, enabled = minutes.toIntOrNull()?.let { it in 1..1440 } == true) { Text("Save session") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } }
        )
    }
    if (dialog == "channel") {
        AlertDialog(
            onDismissRequest = { dialog = "" },
            title = { Text("Add trusted channel") },
            text = { OutlinedTextField(channel, { channel = it }, label = { Text("Channel name") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (channel.isNotBlank()) saveChannels(channels + channel.trim())
                    channel = ""; dialog = ""
                }, enabled = channel.isNotBlank()) { Text("Add channel") }
            },
            dismissButton = { TextButton(onClick = { dialog = "" }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun StudyCard(content: @Composable ColumnScope.() -> Unit) {
    val palette = LocalDayflowPalette.current
    Surface(color = palette.surface, shape = RoundedCornerShape(23.dp), tonalElevation = 1.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun StudySummary(label: String, minutes: Int, modifier: Modifier) {
    val palette = LocalDayflowPalette.current
    Surface(modifier, color = palette.accentSoft, shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = palette.muted, fontSize = 10.sp)
            Text("${minutes / 60}h ${minutes % 60}m", color = palette.ink, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }
    }
}

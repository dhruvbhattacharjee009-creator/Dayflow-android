package com.dayflow.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayflow.app.ui.LocalDayflowPalette
import java.util.concurrent.TimeUnit

/** Transparent, local-only focus commitment. It does not monitor or control other apps. */
@Composable
fun FocusGuardPanel() {
    val context = LocalContext.current
    val palette = LocalDayflowPalette.current
    val prefs = remember { context.getSharedPreferences("dayflow_focus_guard", Context.MODE_PRIVATE) }
    var goal by remember { mutableStateOf(prefs.getString("goal", "") ?: "") }
    var active by remember { mutableStateOf(prefs.getBoolean("active", false)) }
    var startedAt by remember { mutableLongStateOf(prefs.getLong("started_at", 0L)) }
    var distractions by remember { mutableIntStateOf(prefs.getInt("distractions", 0)) }
    var completedSessions by remember { mutableIntStateOf(prefs.getInt("completed_sessions", 0)) }
    var focusedMinutes by remember { mutableLongStateOf(prefs.getLong("focused_minutes", 0L)) }
    var showSummary by remember { mutableStateOf(false) }
    var lastMinutes by remember { mutableLongStateOf(0L) }

    fun persistSession(isActive: Boolean, start: Long, count: Int) {
        prefs.edit().putBoolean("active", isActive).putLong("started_at", start)
            .putInt("distractions", count).putString("goal", goal).apply()
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Rounded.Flag, null, tint = palette.accent)
            Text("FOCUS GUARD", color = palette.accent, fontSize = 10.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        }
        Text("Make a focus commitment", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Choose what matters now. If you drift, log it and return without judgement.",
            color = palette.muted, fontSize = 12.sp)
        OutlinedTextField(
            value = goal, onValueChange = { goal = it; prefs.edit().putString("goal", it).apply() },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
            enabled = !active, label = { Text("What are you working on?") },
            placeholder = { Text("e.g. Physics · Laws of Motion") }
        )
        if (active) {
            Surface(color = palette.accentSoft, shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("COMMITMENT ACTIVE", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(goal.ifBlank { "Your study session" }, color = palette.ink, fontWeight = FontWeight.SemiBold)
                    Text("Distraction check-ins: $distractions", color = palette.muted, fontSize = 12.sp)
                }
            }
            OutlinedButton(
                onClick = { distractions++; persistSession(true, startedAt, distractions) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Visibility, null)
                Spacer(Modifier.width(8.dp))
                Text("I got distracted — log and return")
            }
            Button(onClick = {
                lastMinutes = TimeUnit.MILLISECONDS.toMinutes((System.currentTimeMillis() - startedAt).coerceAtLeast(0L))
                focusedMinutes += lastMinutes
                completedSessions++
                prefs.edit().putLong("focused_minutes", focusedMinutes)
                    .putInt("completed_sessions", completedSessions).apply()
                active = false
                persistSession(false, 0L, distractions)
                showSummary = true
            }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.CheckCircle, null)
                Spacer(Modifier.width(8.dp))
                Text("Complete commitment")
            }
        } else {
            Button(
                onClick = {
                    startedAt = System.currentTimeMillis()
                    distractions = 0
                    active = true
                    persistSession(true, startedAt, distractions)
                },
                enabled = goal.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Start focus commitment") }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$completedSessions sessions completed", color = palette.muted, fontSize = 11.sp)
            Text("${focusedMinutes / 60}h ${focusedMinutes % 60}m logged", color = palette.muted, fontSize = 11.sp)
        }
        if (completedSessions > 0) {
            Text("Every return to your task is progress.", color = palette.muted, fontSize = 11.sp)
        }
    }

    if (showSummary) {
        AlertDialog(
            onDismissRequest = { showSummary = false },
            title = { Text("Commitment complete") },
            text = {
                Text("You focused for ${lastMinutes} min and logged ${distractions} distraction check-ins. Nice work returning to your goal.")
            },
            confirmButton = { TextButton(onClick = { showSummary = false }) { Text("Done") } }
        )
    }
}

package com.dayflow.app

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Process
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayflow.app.ui.LocalDayflowPalette\nimport com.dayflow.app.ui.dayflowPressScale
import java.util.Calendar

private enum class UsageKind { STUDY, DISTRACTION, UNCLASSIFIED }
private data class AppUsageRow(val packageName: String, val label: String, val minutes: Long)

private fun hasUsageAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    return appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName) == AppOpsManager.MODE_ALLOWED
}

private fun todayUsage(context: Context): List<AppUsageRow> {
    val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val start = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val raw = manager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, System.currentTimeMillis())
    return raw.orEmpty().filter { it.totalTimeInForeground > 0L }
        .mapNotNull { stat ->
            runCatching {
                val app = context.packageManager.getApplicationInfo(stat.packageName, 0)
                if (context.packageManager.getLaunchIntentForPackage(stat.packageName) == null) null
                else AppUsageRow(stat.packageName, context.packageManager.getApplicationLabel(app).toString(),
                    stat.totalTimeInForeground / 60_000L)
            }.getOrNull()
        }.distinctBy { it.packageName }.sortedByDescending { it.minutes }
}

@Composable
fun StudyIntelligencePanel() {
    val context = LocalContext.current
    val palette = LocalDayflowPalette.current
    var permitted by remember { mutableStateOf(hasUsageAccess(context)) }
    var rows by remember { mutableStateOf(emptyList<AppUsageRow>()) }
    val prefs = remember { context.getSharedPreferences("dayflow_usage_categories", Context.MODE_PRIVATE) }
    var categories by remember {
        mutableStateOf(prefs.all.mapNotNull { (key, value) ->
            if (value is String) key to runCatching { UsageKind.valueOf(value) }.getOrDefault(UsageKind.UNCLASSIFIED) else null
        }.toMap())
    }

    DisposableEffect(context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) permitted = hasUsageAccess(context)
        }
        val owner = androidx.lifecycle.ProcessLifecycleOwner.get()
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(permitted) { if (permitted) rows = runCatching { todayUsage(context) }.getOrDefault(emptyList()) }

    val study = rows.filter { (categories[it.packageName] ?: defaultUsageKind(it)) == UsageKind.STUDY }.sumOf { it.minutes }
    val distraction = rows.filter { (categories[it.packageName] ?: defaultUsageKind(it)) == UsageKind.DISTRACTION }.sumOf { it.minutes }
    val youtube = rows.filter { it.label.contains("youtube", true) }.sumOf { it.minutes }
    val pw = rows.filter { it.label.contains("physics wallah", true) || it.label.equals("pw", true) }.sumOf { it.minutes }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("STUDY INTELLIGENCE", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("Where your screen time goes", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Today's device usage, processed on this phone.", color = palette.muted, fontSize = 12.sp)
        if (!permitted) {
            Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                modifier = Modifier.dayflowPressScale().fillMaxWidth()) { Text("Grant usage access") }
            Text("Android requires Usage Access permission to measure time spent in apps. DAYFLOW does not upload this data.", color = palette.muted, fontSize = 11.sp)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UsageTotal("Study", study, Modifier.weight(1f))
                UsageTotal("Distraction", distraction, Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                UsageTotal("YouTube", youtube, Modifier.weight(1f))
                UsageTotal("PW", pw, Modifier.weight(1f))
            }
            Text("Classify each app to make the comparison meaningful:", color = palette.muted, fontSize = 11.sp)
            LazyColumn(Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                items(rows.take(25), key = { it.packageName }) { row ->
                    val kind = categories[row.packageName] ?: defaultUsageKind(row)
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(row.label, color = palette.ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            Text("${row.minutes} min", color = palette.muted, fontSize = 12.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(selected = kind == UsageKind.STUDY, onClick = { setKind(row.packageName, UsageKind.STUDY, categories, prefs) { categories = it } }, label = { Text("Study") })
                            FilterChip(selected = kind == UsageKind.DISTRACTION, onClick = { setKind(row.packageName, UsageKind.DISTRACTION, categories, prefs) { categories = it } }, label = { Text("Other") })
                            FilterChip(selected = kind == UsageKind.UNCLASSIFIED, onClick = { setKind(row.packageName, UsageKind.UNCLASSIFIED, categories, prefs) { categories = it } }, label = { Text("Ignore") })
                        }
                    }
                }
            }
            Text("Note: Android reports total YouTube app time, not individual videos or channels. Channel-level lecture detection is not claimed by this tracker.", color = palette.muted, fontSize = 11.sp)
        }
    }
}

private fun defaultUsageKind(row: AppUsageRow): UsageKind = when {
    row.label.contains("physics wallah", true) || row.label.equals("pw", true) -> UsageKind.STUDY
    row.label.contains("youtube", true) -> UsageKind.UNCLASSIFIED
    else -> UsageKind.DISTRACTION
}

private fun setKind(packageName: String, kind: UsageKind, old: Map<String, UsageKind>,
    prefs: android.content.SharedPreferences, update: (Map<String, UsageKind>) -> Unit) {
    val next = old + (packageName to kind)
    prefs.edit().putString(packageName, kind.name).apply()
    update(next)
}

@Composable
private fun UsageTotal(label: String, minutes: Long, modifier: Modifier = Modifier) {
    val palette = LocalDayflowPalette.current
    Surface(modifier, color = palette.accentSoft, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(12.dp)) {
            Text(label, color = palette.muted, fontSize = 11.sp)
            Text("${minutes / 60}h ${minutes % 60}m", color = palette.ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
    }
}

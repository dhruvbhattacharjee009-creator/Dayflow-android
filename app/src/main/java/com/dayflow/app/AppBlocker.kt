package com.dayflow.app

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dayflow.app.ui.LocalDayflowPalette\nimport com.dayflow.app.ui.dayflowPressScale

private const val BLOCK_PREFS = "dayflow_blocking"
private const val KEY_SELECTED = "blocked_packages"
private const val KEY_ACTIVE = "blocking_active"

object DayflowBlockState {
    fun selected(context: Context): Set<String> =
        context.getSharedPreferences(BLOCK_PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_SELECTED, emptySet())?.toSet() ?: emptySet()
    fun saveSelected(context: Context, packages: Set<String>) {
        context.getSharedPreferences(BLOCK_PREFS, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_SELECTED, packages.toSet()).apply()
    }
    fun isActive(context: Context): Boolean =
        context.getSharedPreferences(BLOCK_PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ACTIVE, false)
    fun setActive(context: Context, active: Boolean) {
        context.getSharedPreferences(BLOCK_PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ACTIVE, active).apply()
    }
}

data class BlockableApp(val packageName: String, val label: String)

class DayflowAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (!DayflowBlockState.isActive(this)) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName || packageName !in DayflowBlockState.selected(this)) return
        performGlobalAction(GLOBAL_ACTION_HOME)
        startActivity(Intent(this, BlockedActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra("blocked_package", packageName))
    }
    override fun onInterrupt() = Unit
}

class BlockedActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val packageName = intent.getStringExtra("blocked_package").orEmpty()
        val appLabel = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
        }.getOrDefault("This app")
        setContent {
            MaterialTheme {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Rounded.Lock, null, Modifier.size(42.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(18.dp))
                        Text("Your focus is protected", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("$appLabel is paused for this focus session.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(24.dp))
                        Button(onClick = { finish() }) { Text("Return to DAYFLOW") }
                        TextButton(onClick = {
                            DayflowBlockState.setActive(this@BlockedActivity, false)
                            finish()
                        }) { Text("End blocking session") }
                    }
                }
            }
        }
    }
}

private fun isDayflowAccessibilityEnabled(context: Context): Boolean =
    Settings.Secure.getInt(context.contentResolver, Settings.Secure.ACCESSIBILITY_ENABLED, 0) == 1 &&
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            ?.contains(context.packageName) == true

@Composable
fun AppBlockerPanel() {
    val context = LocalContext.current
    val palette = LocalDayflowPalette.current
    var selected by remember { mutableStateOf(DayflowBlockState.selected(context)) }
    var active by remember { mutableStateOf(DayflowBlockState.isActive(context)) }
    val apps = remember {
        runCatching {
            context.packageManager.getInstalledApplications(0)
                .filter { it.packageName != context.packageName }
                .filter { context.packageManager.getLaunchIntentForPackage(it.packageName) != null }
                .map { BlockableApp(it.packageName, context.packageManager.getApplicationLabel(it).toString()) }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }
    var accessibilityEnabled by remember { mutableStateOf(isDayflowAccessibilityEnabled(context)) }
    DisposableEffect(context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                accessibilityEnabled = isDayflowAccessibilityEnabled(context)
            }
        }
        val lifecycle = androidx.lifecycle.ProcessLifecycleOwner.get().lifecycle
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("APP BLOCKING", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
        Text("Protect your focus", color = palette.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Choose distracting apps. DAYFLOW only blocks them during a session you start.", color = palette.muted, fontSize = 12.sp)
        if (!accessibilityEnabled) {
            Button(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                modifier = Modifier.dayflowPressScale().fillMaxWidth()) { Text("Enable DAYFLOW blocking") }
            Text("Android requires you to enable the DAYFLOW accessibility service manually. It detects selected app launches; it does not read screen content.", color = palette.muted, fontSize = 11.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (active) "Blocking session active" else "Blocking ready", Modifier.weight(1f), color = palette.ink, fontWeight = FontWeight.SemiBold)
                Switch(checked = active, onCheckedChange = {
                    DayflowBlockState.setActive(context, it && selected.isNotEmpty())
                    active = DayflowBlockState.isActive(context)
                })
            }
        }
        Text("${selected.size} apps selected", color = palette.muted, fontSize = 12.sp)
        if (apps.isEmpty()) Text("No launchable apps were found on this device.", color = palette.muted, fontSize = 12.sp)
        else LazyColumn(Modifier.heightIn(max = 240.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items(apps, key = { it.packageName }) { app ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(app.label, Modifier.weight(1f), color = palette.ink, fontSize = 13.sp)
                    Checkbox(checked = app.packageName in selected, onCheckedChange = { checked ->
                        selected = if (checked) selected + app.packageName else selected - app.packageName
                        DayflowBlockState.saveSelected(context, selected)
                        if (selected.isEmpty()) {
                            active = false
                            DayflowBlockState.setActive(context, false)
                        }
                    })
                }
            }
        }
        if (active && selected.isNotEmpty()) Text("Selected apps are blocked until you switch this session off.", color = palette.accent, fontSize = 11.sp)
    }
}

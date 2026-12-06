package com.dayflow.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dayflow.app.data.*
import com.dayflow.app.ui.DayflowAppearance
import com.dayflow.app.ui.DayflowThemeMode
import com.dayflow.app.ui.LocalDayflowPalette
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Ink: Color @Composable get() = LocalDayflowPalette.current.ink
private val Muted: Color @Composable get() = LocalDayflowPalette.current.muted
private val Paper: Color @Composable get() = LocalDayflowPalette.current.background
private val Orange: Color @Composable get() = LocalDayflowPalette.current.accent
private val SoftOrange: Color @Composable get() = LocalDayflowPalette.current.accentSoft
private val Line: Color @Composable get() = LocalDayflowPalette.current.outline
private val SurfaceColor: Color @Composable get() = LocalDayflowPalette.current.surface

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = DayflowDatabase.get(applicationContext).dayflowDao()
        setContent { DayflowApp(dao) }
    }
}

private enum class Tab(val label: String) {
    TODAY("Today"), HABITS("Habits"), FOCUS("Focus"), PROGRESS("Progress"), SETTINGS("Settings")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayflowApp(dao: DayflowDao) {
    var selected by remember { mutableStateOf(Tab.TODAY) }
    val context = LocalContext.current
    val preferences = remember { context.getSharedPreferences("dayflow_preferences", 0) }
    var themeMode by remember {
        mutableStateOf(runCatching {
            DayflowThemeMode.valueOf(preferences.getString("theme_mode", "PASTEL_LIGHT") ?: "PASTEL_LIGHT")
        }.getOrDefault(DayflowThemeMode.PASTEL_LIGHT))
    }
    val tasks by dao.observeTasks().collectAsStateWithLifecycle(initialValue = emptyList())
    val habits by dao.observeHabits().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    DayflowAppearance(themeMode) {
        Scaffold(
            containerColor = Paper,
            bottomBar = {
                NavigationBar(containerColor = SurfaceColor) {
                    Tab.entries.forEach { tab ->
                        val icon = when (tab) {
                            Tab.TODAY -> Icons.Rounded.Home
                            Tab.HABITS -> Icons.Rounded.SelfImprovement
                            Tab.FOCUS -> Icons.Rounded.Timer
                            Tab.PROGRESS -> Icons.Rounded.Insights
                            Tab.SETTINGS -> Icons.Rounded.Settings
                        }
                        NavigationBarItem(
                            selected = selected == tab,
                            onClick = { selected = tab },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Orange, indicatorColor = SoftOrange,
                                selectedTextColor = Ink
                            )
                        )
                    }
                }
            }
        ) { padding ->
            when (selected) {
                Tab.TODAY -> TodayScreen(
                    tasks,
                    { scope.launch { dao.addTask(TaskEntity(title = it)) } },
                    { scope.launch { dao.setTaskDone(it.id, !it.isDone) } },
                    { scope.launch { dao.deleteTask(it.id) } },
                    Modifier.padding(padding)
                )
                Tab.HABITS -> HabitsScreen(
                    habits,
                    { scope.launch { dao.addHabit(HabitEntity(title = it)) } },
                    { scope.launch { dao.setHabitDone(it.id, !it.completedToday) } },
                    { scope.launch { dao.deleteHabit(it.id) } },
                    Modifier.padding(padding)
                )
                Tab.FOCUS -> FocusScreen(Modifier.padding(padding))
                Tab.PROGRESS -> ProgressScreen(
                    tasks.count { it.isDone }, tasks.size,
                    habits.count { it.completedToday }, habits.size,
                    Modifier.padding(padding)
                )
                Tab.SETTINGS -> SettingsScreen(themeMode, { mode ->
                    themeMode = mode
                    preferences.edit().putString("theme_mode", mode.name).apply()
                }, Modifier.padding(padding))
            }
        }
    }
}

@Composable
private fun PageHeader(eyebrow: String, title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(eyebrow.uppercase(), color = Orange, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(title, color = Ink, fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.8).sp)
        Text(subtitle, color = Muted, fontSize = 14.sp)
    }
}

@Composable
private fun TodayScreen(
    tasks: List<TaskEntity>, onAdd: (String) -> Unit,
    onToggle: (TaskEntity) -> Unit, onDelete: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    val done = tasks.count { it.isDone }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item { PageHeader("Your day, with intention", "Make today count.", "A little progress, consistently.") }
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = Ink, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("DAILY MOMENTUM", color = Color(0xFFFFC69D), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("$done", color = SurfaceColor, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                        Text(" / ${tasks.size} tasks completed", color = Color(0xFFCACBC4), modifier = Modifier.padding(bottom = 6.dp))
                    }
                    LinearProgressIndicator(
                        progress = { if (tasks.isEmpty()) 0f else done.toFloat() / tasks.size },
                        modifier = Modifier.fillMaxWidth().height(7.dp),
                        color = Orange, trackColor = Color(0xFF50514B)
                    )
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("Your priorities", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
                TextButton(onClick = { showDialog = true }) {
                    Icon(Icons.Rounded.Add, null, tint = Orange)
                    Text("Add task", color = Orange)
                }
            }
        }
        if (tasks.isEmpty()) item { EmptyCard("Nothing on your list yet", "Add one small priority to get started.") }
        else items(tasks, key = { it.id }) { task ->
            TaskRow(task, { onToggle(task) }, { onDelete(task) })
        }
        item { Text("Keep it simple. Focus on what matters next.", color = Muted, fontSize = 12.sp) }
    }
    if (showDialog) AddItemDialog("New task", "What do you want to get done?", "Add task", { showDialog = false }) {
        onAdd(it); showDialog = false
    }
}

@Composable
private fun TaskRow(task: TaskEntity, onToggle: () -> Unit, onDelete: () -> Unit) {
    Surface(shape = RoundedCornerShape(16.dp), color = SurfaceColor, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = CircleShape, color = if (task.isDone) Orange else Color.White,
                border = if (task.isDone) null else BorderStroke(1.dp, Line),
                modifier = Modifier.size(25.dp).clickable { onToggle() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (task.isDone) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(17.dp))
                }
            }
            Text(
                task.title, modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                color = if (task.isDone) Muted else Ink,
                textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                fontSize = 14.sp
            )
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.DeleteOutline, "Delete task", tint = Muted) }
        }
    }
}

@Composable
private fun HabitsScreen(
    habits: List<HabitEntity>, onAdd: (String) -> Unit,
    onToggle: (HabitEntity) -> Unit, onDelete: (HabitEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { PageHeader("Small actions, repeated", "Build your rhythm.", "Track the habits that support your goals.") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Daily habits", fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Ink)
                TextButton(onClick = { showDialog = true }) {
                    Icon(Icons.Rounded.Add, null, tint = Orange); Text("Add habit", color = Orange)
                }
            }
        }
        if (habits.isEmpty()) item { EmptyCard("Start with one habit", "Choose something small enough to repeat.") }
        items(habits, key = { it.id }) { habit ->
            Surface(shape = RoundedCornerShape(16.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = habit.completedToday, onCheckedChange = { onToggle(habit) }, colors = CheckboxDefaults.colors(checkedColor = Orange))
                    Text(habit.title, Modifier.weight(1f).padding(start = 8.dp), color = Ink, fontSize = 14.sp)
                    IconButton(onClick = { onDelete(habit) }) { Icon(Icons.Rounded.DeleteOutline, "Delete habit", tint = Muted) }
                }
            }
        }
    }
    if (showDialog) AddItemDialog("New habit", "What habit would you like to build?", "Add habit", { showDialog = false }) {
        onAdd(it); showDialog = false
    }
}

@Composable
private fun FocusScreen(modifier: Modifier = Modifier) {
    var minutes by remember { mutableIntStateOf(25) }
    var remaining by remember { mutableIntStateOf(25 * 60) }
    var running by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    LaunchedEffect(running, remaining) {
        if (running && remaining > 0) {
            delay(1000)
            remaining -= 1
            if (remaining == 0) { running = false; finished = true }
        }
    }
    Column(
        modifier = modifier.fillMaxSize().padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        PageHeader("One thing at a time", "Find your focus.", "Give one task your full attention.")
        Spacer(Modifier.height(8.dp))
        Surface(shape = CircleShape, color = Color.White, modifier = Modifier.size(250.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("FOCUS SESSION", color = Muted, fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
                Text("%02d:%02d".format(remaining / 60, remaining % 60), color = Ink, fontSize = 48.sp, fontWeight = FontWeight.Bold)
                Text(if (finished) "Session complete" else if (running) "Stay with it" else "Ready when you are", color = Muted, fontSize = 13.sp)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45).forEach { value ->
                FilterChip(
                    selected = minutes == value,
                    onClick = { if (!running) { minutes = value; remaining = value * 60; finished = false } },
                    label = { Text("$value min") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = SoftOrange, selectedLabelColor = Ink)
                )
            }
        }
        Button(
            onClick = {
                if (running) running = false
                else {
                    if (remaining <= 0 || finished) { remaining = minutes * 60; finished = false }
                    running = true
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = Ink),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text(if (running) "Pause session" else if (finished) "Start again" else "Start focus", fontWeight = FontWeight.SemiBold) }
        OutlinedButton(
            onClick = { running = false; remaining = minutes * 60; finished = false },
            shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Reset timer", color = Ink) }
        Text("This timer runs while DAYFLOW is open in the foreground.", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun ProgressScreen(tasksDone: Int, taskTotal: Int, habitsDone: Int, habitTotal: Int, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        PageHeader("Notice your progress", "Every step adds up.", "A simple snapshot of today.")
        ProgressCard("Tasks completed", tasksDone, taskTotal)
        ProgressCard("Habits checked off", habitsDone, habitTotal)
        Surface(color = SoftOrange, shape = RoundedCornerShape(18.dp)) {
            Text("Consistency is built one day at a time. Keep your next step realistic.", color = Ink, modifier = Modifier.padding(18.dp), fontSize = 14.sp)
        }
    }
}

@Composable
private fun ProgressCard(label: String, done: Int, total: Int) {
    Surface(color = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(label, color = Muted, fontSize = 13.sp)
            Text("$done / $total", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(
                progress = { if (total == 0) 0f else done.toFloat() / total },
                modifier = Modifier.fillMaxWidth().height(7.dp), color = Orange, trackColor = Line
            )
        }
    }
}

@Composable
private fun EmptyCard(title: String, subtitle: String) {
    Surface(color = Color.White, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = Ink, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = Muted, fontSize = 13.sp)
        }
    }
}

@Composable
private fun AddItemDialog(title: String, hint: String, confirm: String, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = Ink) },
        text = { OutlinedTextField(value = value, onValueChange = { value = it }, placeholder = { Text(hint) }, singleLine = true) },
        confirmButton = {
            TextButton(onClick = { if (value.isNotBlank()) onAdd(value.trim()) }, enabled = value.isNotBlank()) {
                Text(confirm, color = Orange)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = Muted) } },
        containerColor = Color.White
    )
}


@Composable
private fun SettingsScreen(
    selected: DayflowThemeMode,
    onSelect: (DayflowThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(22.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { PageHeader("Make it feel like yours", "Appearance", "Choose a calm workspace that suits you.") }
        item {
            Text("PASTEL COLOUR", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChoice("Pastel · Light", DayflowThemeMode.PASTEL_LIGHT, selected, onSelect)
                ThemeChoice("Pastel · Dark", DayflowThemeMode.PASTEL_DARK, selected, onSelect)
            }
        }
        item {
            Text("DOODLE", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeChoice("Doodle · Light", DayflowThemeMode.DOODLE_LIGHT, selected, onSelect)
                ThemeChoice("Doodle · Dark", DayflowThemeMode.DOODLE_DARK, selected, onSelect)
            }
        }
        item { ThemeChoice("Follow device setting", DayflowThemeMode.SYSTEM, selected, onSelect) }
        item { Text("Your choice is saved on this device.", color = Muted, fontSize = 12.sp) }
    }
}

@Composable
private fun ThemeChoice(
    label: String,
    mode: DayflowThemeMode,
    selected: DayflowThemeMode,
    onSelect: (DayflowThemeMode) -> Unit
) {
    Surface(
        color = if (selected == mode) SoftOrange else SurfaceColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, if (selected == mode) Orange else Line),
        modifier = Modifier.fillMaxWidth().clickable { onSelect(mode) }
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = Ink, modifier = Modifier.weight(1f), fontSize = 14.sp)
            if (selected == mode) Icon(Icons.Rounded.CheckCircle, null, tint = Orange)
        }
    }
}

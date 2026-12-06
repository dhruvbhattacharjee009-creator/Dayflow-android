package com.dayflow.app

import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dayflow.app.core.*
import com.dayflow.app.data.*
import com.dayflow.app.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

private val P: DayflowPalette @Composable get() = LocalDayflowPalette.current
private val Ink @Composable get() = P.ink
private val Muted @Composable get() = P.muted
private val Accent @Composable get() = P.accent
private val Soft @Composable get() = P.accentSoft
private val SurfaceTone @Composable get() = P.surface
private val OutlineTone @Composable get() = P.outline

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = DayflowDatabase.get(applicationContext).dayflowDao()
        setContent { DayflowApp(dao) }
    }
}

private enum class NavTab(val label: String) {
    TODAY("Today"), HABITS("Habits"), FOCUS("Focus"), INTELLIGENCE("Intelligence"), SETTINGS("Settings")
}
private data class PlanItem(val title: String, val minutes: Int, val priority: Int, val done: Boolean = false)
private data class GoalItem(val title: String, val outcome: String)
private data class TimeItem(val area: ActivityArea, val minutes: Int)
private data class EstimateItem(val planned: Int, val actual: Int)

private fun enc(value: String) = Base64.encodeToString(value.toByteArray(), Base64.NO_WRAP)
private fun dec(value: String) = runCatching { String(Base64.decode(value, Base64.NO_WRAP)) }.getOrDefault("")
private fun encodePlan(x: PlanItem) = "${enc(x.title)}~${x.minutes}~${x.priority}~${x.done}"
private fun decodePlan(s: String): PlanItem? = runCatching {
    val p=s.split("~"); PlanItem(dec(p[0]),p[1].toInt(),p[2].toInt(),p[3].toBoolean())
}.getOrNull()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayflowApp(dao: DayflowDao) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dayflow_preferences", 0) }
    var tab by remember { mutableStateOf(NavTab.TODAY) }
    var theme by remember {
        mutableStateOf(runCatching { DayflowThemeMode.valueOf(prefs.getString("theme_mode","PASTEL_LIGHT")!!) }
            .getOrDefault(DayflowThemeMode.PASTEL_LIGHT))
    }
    val tasks by dao.observeTasks().collectAsStateWithLifecycle(initialValue = emptyList())
    val habits by dao.observeHabits().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var plans by remember {
        mutableStateOf(prefs.getStringSet("plans", emptySet())!!.mapNotNull(::decodePlan))
    }
    var goals by remember {
        mutableStateOf(prefs.getStringSet("goals", emptySet())!!.mapNotNull { s ->
            runCatching { val p=s.split("~"); GoalItem(dec(p[0]),dec(p[1])) }.getOrNull()
        })
    }
    var times by remember {
        mutableStateOf(prefs.getStringSet("time_records", emptySet())!!.mapNotNull { s ->
            runCatching { val p=s.split("~"); TimeItem(ActivityArea.valueOf(p[0]),p[1].toInt()) }.getOrNull()
        })
    }
    var estimates by remember {
        mutableStateOf(prefs.getStringSet("estimates", emptySet())!!.mapNotNull { s ->
            runCatching { val p=s.split("~"); EstimateItem(p[0].toInt(),p[1].toInt()) }.getOrNull()
        })
    }
    var reflection by remember { mutableStateOf(prefs.getString("reflection","") ?: "") }
    fun savePlans(v: List<PlanItem>) { plans=v; prefs.edit().putStringSet("plans",v.map(::encodePlan).toSet()).apply() }
    fun saveGoals(v: List<GoalItem>) { goals=v; prefs.edit().putStringSet("goals",v.map { enc(it.title)+"~"+enc(it.outcome) }.toSet()).apply() }
    fun saveTimes(v: List<TimeItem>) { times=v; prefs.edit().putStringSet("time_records",v.map { it.area.name+"~"+it.minutes }.toSet()).apply() }
    fun saveEstimates(v: List<EstimateItem>) { estimates=v; prefs.edit().putStringSet("estimates",v.map { it.planned.toString()+"~"+it.actual }.toSet()).apply() }
    DayflowAppearance(theme) {
        Scaffold(
            containerColor = P.background,
            bottomBar = {
                NavigationBar(containerColor = SurfaceTone) {
                    NavTab.entries.forEach { item ->
                        val icon = when(item) {
                            NavTab.TODAY -> Icons.Rounded.Home
                            NavTab.HABITS -> Icons.Rounded.SelfImprovement
                            NavTab.FOCUS -> Icons.Rounded.Timer
                            NavTab.INTELLIGENCE -> Icons.Rounded.AutoAwesome
                            NavTab.SETTINGS -> Icons.Rounded.Settings
                        }
                        NavigationBarItem(selected=tab==item,onClick={tab=item},
                            icon={Icon(icon,null)},label={Text(item.label,fontSize=10.sp)},
                            colors=NavigationBarItemDefaults.colors(selectedIconColor=Accent,indicatorColor=Soft,selectedTextColor=Ink))
                    }
                }
            }
        ) { padding ->
            AnimatedContent(
                targetState = tab,
                label = "dayflow-navigation",
                transitionSpec = {
                    (fadeIn(tween(280)) + slideInHorizontally(spring(dampingRatio=0.88f,stiffness=260f)) { it / 7 } +
                        slideInVertically(spring(dampingRatio=0.9f,stiffness=280f)) { it / 32 }) togetherWith
                        (fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 12 } +
                        slideOutVertically(tween(180)) { -it / 40 })
                }
            ) { destination ->
            when(destination) {
                NavTab.TODAY -> TodayScreen(tasks,{scope.launch{dao.addTask(TaskEntity(title=it))}},
                    {scope.launch{dao.setTaskDone(it.id,!it.isDone)}},{scope.launch{dao.deleteTask(it.id)}},Modifier.padding(padding))
                NavTab.HABITS -> HabitsScreen(habits,{scope.launch{dao.addHabit(HabitEntity(title=it))}},
                    {scope.launch{dao.setHabitDone(it.id,!it.completedToday)}},{scope.launch{dao.deleteHabit(it.id)}},Modifier.padding(padding))
                NavTab.FOCUS -> FocusScreen(Modifier.padding(padding))
                NavTab.INTELLIGENCE -> IntelligenceScreen(
                    plans,::savePlans,goals,::saveGoals,times,::saveTimes,estimates,::saveEstimates,
                    reflection,{ reflection=it; prefs.edit().putString("reflection",it).apply() },Modifier.padding(padding))
                NavTab.SETTINGS -> SettingsScreen(theme) { theme=it; prefs.edit().putString("theme_mode",it.name).apply() }
            }
            }
        }
    }
}

@Composable
private fun Header(kicker:String,title:String,subtitle:String) {
    MotionVisibility(visible=true) {
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)) {
            Text(kicker.uppercase(),color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.4.sp)
            Text(title,color=Ink,fontSize=28.sp,fontWeight=FontWeight.Bold,letterSpacing=(-.6).sp)
            Text(subtitle,color=Muted,fontSize=13.sp)
        }
    }
}
@Composable
private fun Panel(content:@Composable ColumnScope.()->Unit) {
    MotionVisibility(visible=true) {
        Surface(color=SurfaceTone,shape=RoundedCornerShape(18.dp),border=BorderStroke(1.dp,OutlineTone.copy(alpha=.45f)), modifier=Modifier.animateContentSize().dayflowPressScale()) {
            Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp),content=content)
        }
    }
}
@Composable
private fun TodayScreen(tasks:List<TaskEntity>,add:(String)->Unit,toggle:(TaskEntity)->Unit,delete:(TaskEntity)->Unit,modifier:Modifier=Modifier) {
    var dialog by remember { mutableStateOf(false) }
    val done=tasks.count{it.isDone}
    LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(15.dp)) {
        item { Header("Your day, with intention","Make today count.","A little progress, consistently.") }
        item { Panel {
            Text("DAILY MOMENTUM",color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
            Row(verticalAlignment=Alignment.Bottom) {
                AnimatedContent(targetState=done,label="completed-task-count") { value ->
                    Text("$value",fontSize=34.sp,fontWeight=FontWeight.Bold,color=Ink)
                }
                Text(" / ${tasks.size} tasks completed",color=Muted,modifier=Modifier.padding(bottom=6.dp))
            }
            LinearProgressIndicator(progress={if(tasks.isEmpty())0f else done.toFloat()/tasks.size},modifier=Modifier.dayflowPressScale().fillMaxWidth().height(7.dp),color=Accent,trackColor=OutlineTone)
        } }
        item { Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
            Text("Your priorities",fontSize=18.sp,fontWeight=FontWeight.Bold,color=Ink)
            TextButton(onClick={dialog=true}) { Icon(Icons.Rounded.Add,null); Text("Add task") }
        } }
        if(tasks.isEmpty()) item { Panel { Text("Nothing on your list yet",fontWeight=FontWeight.SemiBold,color=Ink); Text("Add one small priority to get started.",color=Muted,fontSize=13.sp) } }
        items(tasks,key={it.id}) { task ->
            MotionVisibility(visible=true) { Panel { Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(task.isDone,{toggle(task)},colors=CheckboxDefaults.colors(checkedColor=Accent))
                Text(task.title,Modifier.weight(1f),color=Ink,textDecoration=if(task.isDone)TextDecoration.LineThrough else TextDecoration.None,fontSize=14.sp)
                IconButton(onClick={delete(task)}) { Icon(Icons.Rounded.DeleteOutline,null,tint=Muted) }
            } } }
        }
    }
    if(dialog) TextEntryDialog("New task","What do you want to get done?","Add task",{dialog=false},add)
}

@Composable
private fun HabitsScreen(habits:List<HabitEntity>,add:(String)->Unit,toggle:(HabitEntity)->Unit,delete:(HabitEntity)->Unit,modifier:Modifier=Modifier) {
    var dialog by remember { mutableStateOf(false) }
    LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { Header("Small actions, repeated","Build your rhythm.","Track the habits that support your goals.") }
        item { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.End) { TextButton(onClick={dialog=true}) { Icon(Icons.Rounded.Add,null); Text("Add habit") } } }
        if(habits.isEmpty()) item { Panel { Text("Start with one habit",color=Ink,fontWeight=FontWeight.SemiBold); Text("Choose something small enough to repeat.",color=Muted) } }
        itemsIndexed(habits,key={_,h->h.id}) { index, h -> MotionVisibility(visible=true, delayMillis=(index*45).coerceAtMost(270)) { Panel { Row(verticalAlignment=Alignment.CenterVertically) {
            Checkbox(h.completedToday,{toggle(h)},colors=CheckboxDefaults.colors(checkedColor=Accent))
            Text(h.title,Modifier.weight(1f),color=Ink)
            IconButton(onClick={delete(h)}) { Icon(Icons.Rounded.DeleteOutline,null,tint=Muted) }
        } } } }
    }
    if(dialog) TextEntryDialog("New habit","What habit would you like to build?","Add habit",{dialog=false},add)
}

@Composable
private fun FocusScreen(modifier:Modifier=Modifier) {
    var duration by remember { mutableIntStateOf(25) }
    var left by remember { mutableIntStateOf(1500) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(running,left) { if(running && left>0) { delay(1000); left--; if(left==0) running=false } }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(18.dp)) {
        Header("One thing at a time","Find your focus.","Give one task your full attention.")
        Spacer(Modifier.height(12.dp))
        DayflowProgressRing(
            progress = (duration * 60 - left).toFloat() / (duration * 60),
            modifier = Modifier.size(238.dp), strokeWidth = 11f
        ) {
            Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                Text("FOCUS SESSION",color=Muted,fontSize=10.sp,fontWeight=FontWeight.Bold)
                AnimatedContent(targetState=left,label="focus-timer-digits",transitionSpec={
                    (fadeIn(tween(150))+slideInVertically(tween(190)){it/3}) togetherWith
                        (fadeOut(tween(100))+slideOutVertically(tween(150)){-it/3})
                }) { seconds -> Text("%02d:%02d".format(seconds/60,seconds%60),color=Ink,fontSize=46.sp,fontWeight=FontWeight.Bold) }
                Text(if(left==0)"Session complete" else if(running)"Stay with it" else "Ready when you are",color=Muted,fontSize=12.sp)
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(7.dp)) { listOf(15,25,45).forEach { m ->
            FilterChip(selected=duration==m,onClick={if(!running){duration=m;left=m*60}},label={Text("$m min")})
        } }
        Button(onClick={if(running)running=false else {if(left==0)left=duration*60;running=true}},modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Accent)) {
            AnimatedContent(targetState=running,label="focus-primary-action") { isRunning -> Text(if(isRunning)"Pause session" else "Start focus") }
        }
        OutlinedButton(onClick={running=false;left=duration*60},modifier=Modifier.fillMaxWidth()) { Text("Reset") }
        Panel { FocusGuardPanel() }
        Panel { StudyIntelligencePanel() }
    }
}

@Composable
private fun IntelligenceScreen(
    plans:List<PlanItem>,savePlans:(List<PlanItem>)->Unit,
    goals:List<GoalItem>,saveGoals:(List<GoalItem>)->Unit,
    times:List<TimeItem>,saveTimes:(List<TimeItem>)->Unit,
    estimates:List<EstimateItem>,saveEstimates:(List<EstimateItem>)->Unit,
    reflection:String,onReflection:(String)->Unit,modifier:Modifier=Modifier
) {
    var section by remember { mutableStateOf("Plan") }
    var dialog by remember { mutableStateOf("") }
    var selectedPlan by remember { mutableStateOf<PlanItem?>(null) }
    var title by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("30") }
    var extra by remember { mutableStateOf("") }
    val history=estimates.map { EstimateHistory(it.planned,it.actual) }
    val calibrated=TaskIntelligence.estimateMinutes(history,30)
    val now=Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY)*60+it.get(Calendar.MINUTE) }
    val slots=AdaptiveDayEngine.reschedule(plans.mapIndexed { i,p -> PlannedAction(i.toString(),p.title,p.minutes,p.priority,p.done) },now,600)
    val total=times.sumOf{it.minutes}
    LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
        item { Header("Your personal operating system","Intelligence","Plan realistically. Learn from your days. Stay balanced.") }
        item {
            ScrollableTabRow(selectedTabIndex=listOf("Plan","Goals","Reality","Reflect","Balance").indexOf(section),edgePadding=0.dp) {
                listOf("Plan","Goals","Reality","Reflect","Balance").forEachIndexed { i,s ->
                    Tab(selected=section==s,onClick={section=s},text={Text(s)})
                }
            }
        }
        when(section) {
            "Plan" -> {
                item { Panel {
                    Text("ADAPTIVE DAY",color=Accent,fontWeight=FontWeight.Bold,fontSize=10.sp)
                    Text("Your next realistic actions",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold)
                    Text("The plan prioritises important unfinished work and fits it into a 10-hour planning window.",color=Muted,fontSize=12.sp)
                    Button(onClick={dialog="plan"},modifier=Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Add,null); Text("Add planned action") }
                } }
                if(slots.isEmpty()) item { Panel { Text("Your plan is clear",color=Ink,fontWeight=FontWeight.SemiBold); Text("Add a few actions to see a suggested schedule.",color=Muted) } }
                items(slots) { slot ->
                    Panel {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(slot.action.title,color=Ink,fontWeight=FontWeight.SemiBold)
                                Text("${slot.action.estimatedMinutes} min · Priority ${slot.action.priority}",color=Muted,fontSize=11.sp)
                                Text("${clock(slot.startMinute)} – ${clock(slot.endMinute)}",color=Accent,fontSize=12.sp)
                            }
                            IconButton(onClick={selectedPlan=plans.firstOrNull{it.title==slot.action.title};dialog="breakdown"}) { Icon(Icons.Rounded.AutoAwesome,null,tint=Accent) }
                            Checkbox(plans.firstOrNull{it.title==slot.action.title}?.done==true,{ val old=plans.firstOrNull{it.title==slot.action.title}; if(old!=null)savePlans(plans.map{if(it==old)it.copy(done=!it.done) else it}) })
                        }
                        TextButton(onClick={selectedPlan=plans.firstOrNull{it.title==slot.action.title};dialog="actual"}) { Text("Record actual time") }
                    }
                }
                item { Text("Completed actions remain saved; the schedule recalculates from unfinished actions.",color=Muted,fontSize=11.sp) }
            }
            "Goals" -> {
                item { Panel {
                    Text("GOAL TO ACTION",color=Accent,fontWeight=FontWeight.Bold,fontSize=10.sp)
                    Text("Turn direction into milestones",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold)
                    Button(onClick={dialog="goal"},modifier=Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Add,null); Text("Create a goal") }
                } }
                if(goals.isEmpty()) item { Panel { Text("No goals added yet",color=Ink); Text("Add a goal to generate editable starter milestones.",color=Muted,fontSize=12.sp) } }
                items(goals) { goal ->
                    Panel {
                        Text(goal.title,color=Ink,fontWeight=FontWeight.Bold)
                        if(goal.outcome.isNotBlank()) Text(goal.outcome,color=Muted,fontSize=12.sp)
                        GoalActionEngine.create(goal.title,goal.outcome).milestones.forEachIndexed { i,m ->
                            Row(verticalAlignment=Alignment.CenterVertically) { Text("${i+1}.",color=Accent,fontWeight=FontWeight.Bold); Text(m,color=Ink,fontSize=13.sp) }
                        }
                        TextButton(onClick={saveGoals(goals-goal)}) { Text("Remove goal") }
                    }
                }
            }
            "Reality" -> {
                item { Panel {
                    Text("REALITY TRACKER",color=Accent,fontWeight=FontWeight.Bold,fontSize=10.sp)
                    Text("Make your estimates more realistic",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold)
                    Text("Based on ${estimates.size} recorded sessions, your suggested estimate for a 30-minute task is $calibrated minutes.",color=Muted,fontSize=13.sp)
                    Text("Typical adjustment factor: ${"%.2f".format(RealityTracker.calibration(history))}×",color=Accent,fontWeight=FontWeight.SemiBold)
                } }
                if(estimates.isEmpty()) item { Panel { Text("Start with your first comparison",color=Ink,fontWeight=FontWeight.SemiBold); Text("From a planned action, choose Record actual time to compare estimate and reality.",color=Muted,fontSize=12.sp) } }
                items(estimates.takeLast(8).reversed()) { e -> Panel { Text("Planned ${e.planned} min · Actual ${e.actual} min",color=Ink) } }
            }
            "Reflect" -> {
                item { Panel {
                    Text("DAILY REFLECTION",color=Accent,fontWeight=FontWeight.Bold,fontSize=10.sp)
                    Text("A small reset, not a judgement",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold)
                    Text("What went well? What interrupted you? What will you adjust tomorrow?",color=Muted,fontSize=12.sp)
                    OutlinedTextField(reflection,onReflection,modifier=Modifier.fillMaxWidth(),minLines=5,placeholder={Text("Today I made progress on…\nTomorrow I will…")})
                    Text("Saved automatically on this device.",color=Muted,fontSize=11.sp)
                } }
            }
            "Balance" -> {
                item { Panel {
                    Text("LIFE BALANCE",color=Accent,fontWeight=FontWeight.Bold,fontSize=10.sp)
                    Text("Make room for more than work",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold)
                    Text("Logged time: ${total/60}h ${total%60}m",color=Muted,fontSize=12.sp)
                    ActivityArea.entries.forEach { area ->
                        val mins=BalanceEngine.totals(times.map{TimeRecord(it.area,it.minutes)})[area] ?: 0
                        Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                            Row { Text(area.name.lowercase().replaceFirstChar{it.uppercase()},Modifier.weight(1f),color=Ink,fontSize=12.sp); Text("$mins min",color=Muted,fontSize=12.sp) }
                            LinearProgressIndicator(progress={if(total==0)0f else mins.toFloat()/total},modifier=Modifier.fillMaxWidth().height(6.dp),color=Accent,trackColor=OutlineTone)
                        }
                    }
                    Button(onClick={dialog="time"},modifier=Modifier.fillMaxWidth()) { Icon(Icons.Rounded.Add,null); Text("Log time") }
                } }
                item { Text("Use your own categories and log estimates or actual time. DAYFLOW does not judge how you spend it.",color=Muted,fontSize=11.sp) }
            }
        }
    }
    if(dialog=="plan") {
        EntryDialog("Add planned action","Task title","Estimated minutes","Priority (1–3)","Save",title,{title=it},number,{number=it},extra,{extra=it},{dialog=""}) {
            val mins=number.toIntOrNull()?.coerceIn(5,480) ?: 30
            val priority=extra.toIntOrNull()?.coerceIn(1,3) ?: 2
            if(title.isNotBlank()) savePlans(plans+PlanItem(title.trim(),mins,priority))
            title="";number="30";extra="";dialog=""
        }
    }
    if(dialog=="goal") {
        EntryDialog("Create a goal","Goal title","Desired outcome","","Create",title,{title=it},extra,{extra=it},"",{},{dialog=""}) {
            if(title.isNotBlank()) saveGoals(goals+GoalItem(title.trim(),extra.trim()))
            title="";extra="";dialog=""
        }
    }
    if(dialog=="time") {
        EntryDialog("Log activity","Minutes spent","Category (LEARNING / RESPONSIBILITIES / PERSONAL / REST / OTHER)","","Save",title,{title=it},number,{number=it},"",{},{dialog=""}) {
            val area=runCatching{ActivityArea.valueOf(title.trim().uppercase())}.getOrDefault(ActivityArea.OTHER)
            saveTimes(times+TimeItem(area,number.toIntOrNull()?.coerceIn(1,1440)?:1))
            title="";number="30";dialog=""
        }
    }
    if(dialog=="actual" && selectedPlan!=null) {
        EntryDialog("Record actual time","Actual minutes","Planned minutes: ${selectedPlan!!.minutes}","","Save",number,{number=it},extra,{extra=it},"",{},{dialog=""}) {
            val actual=number.toIntOrNull()?.coerceIn(1,1440)
            if(actual!=null) saveEstimates(estimates+EstimateItem(selectedPlan!!.minutes,actual))
            number="30";dialog=""
        }
    }
    if(dialog=="breakdown" && selectedPlan!=null) {
        AlertDialog(onDismissRequest={dialog=""},title={Text("Next steps",color=Ink)},text={
            Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                TaskIntelligence.breakdown(selectedPlan!!.title).forEachIndexed { i,s -> Text("${i+1}. $s",color=Ink,fontSize=13.sp) }
            }
        },confirmButton={TextButton(onClick={dialog=""}){Text("Done")}},containerColor=SurfaceTone)
    }
}

private fun clock(minute:Int) = "%02d:%02d".format((minute/60)%24,minute%60)

@Composable
private fun SettingsScreen(theme:DayflowThemeMode,onSelect:(DayflowThemeMode)->Unit) {
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { Header("Make it feel like yours","Appearance","Choose a calm workspace that suits you.") }
        item { Panel {
            Text("PASTEL COLOUR",color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
            ThemeOption("Pastel · Light",DayflowThemeMode.PASTEL_LIGHT,theme,onSelect)
            ThemeOption("Pastel · Dark",DayflowThemeMode.PASTEL_DARK,theme,onSelect)
        } }
        item { Panel {
            Text("DOODLE",color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
            ThemeOption("Doodle · Light",DayflowThemeMode.DOODLE_LIGHT,theme,onSelect)
            ThemeOption("Doodle · Dark",DayflowThemeMode.DOODLE_DARK,theme,onSelect)
        } }
        item { Panel { ThemeOption("Follow device setting",DayflowThemeMode.SYSTEM,theme,onSelect) } }
        item { Text("Your appearance preference is saved on this device.",color=Muted,fontSize=12.sp) }
        item { Panel {
            Text("A NOTE FROM THE DEVELOPER",color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
            Text("Thank you for giving DAYFLOW a place in your day.",color=Ink,fontSize=17.sp,fontWeight=FontWeight.Bold)
            Text("I built DAYFLOW hoping it would help you make steady progress, stay focused, and feel more in control of your time. I truly appreciate you trying it.",color=Muted,fontSize=13.sp)
            Text("— Dhruv, Developer",color=Ink,fontSize=12.sp,fontWeight=FontWeight.SemiBold)
            Divider(color=OutlineTone.copy(alpha=.5f))
            Text("If DAYFLOW has been helpful, please consider rating the app and sharing your feedback. It means a lot and helps guide future improvements.",color=Muted,fontSize=12.sp)
        } }
    }
}
@Composable
private fun ThemeOption(label:String,mode:DayflowThemeMode,current:DayflowThemeMode,onSelect:(DayflowThemeMode)->Unit) {
    Surface(color=if(mode==current)Soft else SurfaceTone,shape=RoundedCornerShape(13.dp),border=BorderStroke(1.dp,if(mode==current)Accent else OutlineTone),modifier=Modifier.fillMaxWidth().dayflowPressScale().clickable{onSelect(mode)}) {
        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(label,Modifier.weight(1f),color=Ink,fontSize=13.sp)
            if(mode==current) Icon(Icons.Rounded.CheckCircle,null,tint=Accent)
        }
    }
}

@Composable
private fun TextEntryDialog(title:String,hint:String,confirm:String,dismiss:()->Unit,submit:(String)->Unit) {
    var value by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest=dismiss,title={Text(title)},text={OutlinedTextField(value,{value=it},placeholder={Text(hint)},singleLine=true)},confirmButton={
        TextButton(onClick={if(value.isNotBlank())submit(value.trim())},enabled=value.isNotBlank()){Text(confirm)}
    },dismissButton={TextButton(onClick=dismiss){Text("Cancel")}},containerColor=SurfaceTone)
}
@Composable
private fun EntryDialog(
    titleText:String,hint1:String,hint2:String,hint3:String,confirm:String,
    v1:String,onV1:(String)->Unit,v2:String,onV2:(String)->Unit,v3:String,onV3:(String)->Unit,
    dismiss:()->Unit,submit:()->Unit
) {
    AlertDialog(onDismissRequest=dismiss,title={Text(titleText,color=Ink)},text={
        Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(v1,onV1,placeholder={Text(hint1)},singleLine=true)
            if(hint2.isNotEmpty()) OutlinedTextField(v2,onV2,placeholder={Text(hint2)},singleLine=true)
            if(hint3.isNotEmpty()) OutlinedTextField(v3,onV3,placeholder={Text(hint3)},singleLine=true)
        }
    },confirmButton={TextButton(onClick=submit){Text(confirm)}},dismissButton={TextButton(onClick=dismiss){Text("Cancel")}},containerColor=SurfaceTone)
}

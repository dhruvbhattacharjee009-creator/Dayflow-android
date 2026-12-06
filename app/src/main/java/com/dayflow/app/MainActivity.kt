package com.dayflow.app

import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import androidx.lifecycle.lifecycleScope
import com.dayflow.app.update.DayflowUpdateManager
import com.dayflow.app.update.DayflowUpdateState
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
        lifecycleScope.launch { DayflowUpdateManager.checkAndAutoDownload(applicationContext) }
        setContent { DayflowLaunch(dao) }
    }
}

private enum class NavTab(val label: String) {
    TODAY("Today"), HABITS("Habits"), FOCUS("Focus"), PROGRESS("Progress"), INTELLIGENCE("Intelligence"), SETTINGS("Settings")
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
fun DayflowApp(dao: DayflowDao) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("dayflow_preferences", 0) }
    var tab by remember { mutableStateOf(NavTab.TODAY) }
    var theme by remember {
        mutableStateOf(runCatching { DayflowThemeMode.valueOf(prefs.getString("theme_mode","DYNAMIC_LIGHT")!!) }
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
                val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
                Surface(
                    color = SurfaceTone.copy(alpha = .97f),
                    shape = CircleShape,
                    tonalElevation = 0.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(1.dp, OutlineTone.copy(alpha = .78f)),
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NavTab.entries.forEach { item ->
                            val selected = tab == item
                            val icon = when(item) {
                                NavTab.TODAY -> Icons.Rounded.Home
                                NavTab.HABITS -> Icons.Rounded.SelfImprovement
                                NavTab.FOCUS -> Icons.Rounded.Timer
                                NavTab.PROGRESS -> Icons.Rounded.Insights
                                NavTab.INTELLIGENCE -> Icons.Rounded.AutoAwesome
                                NavTab.SETTINGS -> Icons.Rounded.Settings
                            }
                            val pill by androidx.compose.animation.animateColorAsState(
                                targetValue = if (selected) Soft else Color.Transparent,
                                animationSpec = tween(220),
                                label = "dayflow-nav-pill"
                            )
                            val tint by androidx.compose.animation.animateColorAsState(
                                targetValue = if (selected) Accent else Muted,
                                animationSpec = tween(220),
                                label = "dayflow-nav-tint"
                            )
                            val iconScale by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (selected) 1.08f else 1f,
                                animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
                                label = "dayflow-nav-scale"
                            )
                            Column(
                                modifier = Modifier.weight(1f).clip(CircleShape).background(pill)
                                    .clickable(
                                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        if (!selected) {
                                            haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                            tab = item
                                        }
                                    }.padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(icon, contentDescription = item.label, tint = tint,
                                    modifier = Modifier.size(21.dp).scale(iconScale))
                                Spacer(Modifier.height(3.dp))
                                Text(item.label, color = tint, fontSize = 9.sp, maxLines = 1,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium)
                            }
                        }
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
                NavTab.PROGRESS -> ProgressScreen(tasks, habits, Modifier.padding(padding))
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
            Text(title,color=Ink,fontSize=31.sp,fontWeight=FontWeight.ExtraBold,letterSpacing=(-.9).sp,lineHeight=36.sp)
            Text(subtitle,color=Muted,fontSize=14.sp,lineHeight=20.sp)
        }
    }
}
@Composable
private fun Panel(content:@Composable ColumnScope.()->Unit) {
    MotionVisibility(visible=true) {
        Surface(color=SurfaceTone,shape=RoundedCornerShape(28.dp),border=BorderStroke(1.dp,OutlineTone.copy(alpha=.58f)),shadowElevation=2.dp, modifier=Modifier.animateContentSize().dayflowPressScale()) {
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
        item {
            Surface(
                color = Color(0xFF242522),
                shape = RoundedCornerShape(30.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("YOUR DAILY MOMENTUM",color=Color(0xFFF0A36B),fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.2.sp)
                        Text("A fresh start.\nA little progress.",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Bold,lineHeight=27.sp)
                        Text("$done of ${tasks.size} priorities completed",color=Color(0xFFD4D1C9),fontSize=12.sp)
                    }
                    DayflowProgressRing(
                        progress = if(tasks.isEmpty()) 0f else done.toFloat()/tasks.size,
                        modifier = Modifier.size(92.dp),
                        strokeWidth = 7f
                    ) {
                        Text("${if(tasks.isEmpty()) 0 else done*100/tasks.size}%",color=Color.White,fontSize=18.sp,fontWeight=FontWeight.Bold)
                    }
                }
            }
        }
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
 val context=LocalContext.current
 val prefs=remember{context.getSharedPreferences("dayflow_floating_timer",0)}
 var duration by remember{mutableIntStateOf(25)}
 var remaining by remember{mutableIntStateOf(prefs.getInt("remaining",1500))}
 var running by remember{mutableStateOf(prefs.getBoolean("running",false))}
 var style by remember{mutableStateOf(prefs.getString("style","BUBBLE")?:"BUBBLE")}
 var mode by remember{mutableStateOf("Focus")}
 var custom by remember{mutableStateOf(false)}
 var customMinutes by remember{mutableStateOf("35")}
 var permissionInfo by remember{mutableStateOf(false)}
 var overlayAllowed by remember{mutableStateOf(Build.VERSION.SDK_INT<23||Settings.canDrawOverlays(context))}
 var cycles by remember{mutableIntStateOf(prefs.getInt("cycles",0))}
 LaunchedEffect(Unit){while(true){
  running=prefs.getBoolean("running",false)
  remaining=if(running)((prefs.getLong("end_elapsed",0L)-SystemClock.elapsedRealtime()).coerceAtLeast(0L)/1000L).toInt() else prefs.getInt("remaining",duration*60)
  overlayAllowed=Build.VERSION.SDK_INT<23||Settings.canDrawOverlays(context)
  if(running&&remaining==0){running=false;cycles++;prefs.edit().putInt("cycles",cycles).apply()}
  delay(500)
 }}
 fun startTimer(){val i=Intent(context,FloatingTimerService::class.java).apply{action=FloatingTimerService.ACTION_START;putExtra(FloatingTimerService.EXTRA_SECONDS,duration*60);putExtra(FloatingTimerService.EXTRA_STYLE,style)};if(Build.VERSION.SDK_INT>=26)context.startForegroundService(i)else context.startService(i)}
 fun action(a:String){context.startService(Intent(context,FloatingTimerService::class.java).setAction(a))}
 Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=18.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(16.dp)){
  Header("Your space to do deep work","Make room for focus.","A calmer, more intentional way to make progress.")
  Surface(color=Soft,shape=RoundedCornerShape(22.dp),modifier=Modifier.fillMaxWidth()){Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically){Icon(Icons.Rounded.AutoAwesome,null,tint=Accent);Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text("FOCUS RHYTHM",color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold);Text("$cycles sessions completed in this visit",color=Ink,fontSize=13.sp,fontWeight=FontWeight.SemiBold)}}}
  Panel{
   Text("SESSION TYPE",color=Muted,fontSize=10.sp,fontWeight=FontWeight.Bold)
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Focus","Short break","Long break").forEach{item->FilterChip(selected=mode==item,onClick={if(!running){mode=item;duration=when(item){"Short break"->5;"Long break"->15;else->25};remaining=duration*60;prefs.edit().putInt("remaining",remaining).apply()}},label={Text(item,fontSize=11.sp)})}}
  }
  DayflowProgressRing(progress=if(duration==0)0f else (duration*60-remaining).toFloat()/(duration*60),modifier=Modifier.size(250.dp),strokeWidth=13f){
   Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
    Text(if(mode=="Focus")"STAY PRESENT" else mode.uppercase(),color=Muted,fontSize=10.sp,fontWeight=FontWeight.Bold)
    AnimatedContent(targetState=remaining,label="timer-value"){v->Text("%02d:%02d".format(v/60,v%60),color=Ink,fontSize=47.sp,fontWeight=FontWeight.Bold)}
    Text(if(remaining==0)"Session complete" else if(running)"You're in your zone" else "Ready when you are",color=Muted,fontSize=12.sp)
   }
  }
  Panel{
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Choose duration",color=Ink,fontSize=15.sp,fontWeight=FontWeight.Bold);TextButton(onClick={custom=true},enabled=!running){Icon(Icons.Rounded.Tune,null);Text("Custom")}}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){listOf(15,25,45,60,90).forEach{m->FilterChip(selected=duration==m&&mode=="Focus",onClick={if(!running){mode="Focus";duration=m;remaining=m*60;prefs.edit().putInt("remaining",remaining).apply()}},label={Text("$m",fontSize=11.sp)})}}
   Text("Minutes · choose a length that suits the task",color=Muted,fontSize=11.sp)
  }
  Button(onClick={if(running)action(FloatingTimerService.ACTION_PAUSE)else if(prefs.getBoolean("paused",false))action(FloatingTimerService.ACTION_RESUME)else startTimer()},modifier=Modifier.fillMaxWidth().height(54.dp),shape=RoundedCornerShape(18.dp),colors=ButtonDefaults.buttonColors(containerColor=Accent)){
   Icon(if(running)Icons.Rounded.Pause else Icons.Rounded.PlayArrow,null);Spacer(Modifier.width(8.dp));Text(if(running)"Pause session" else if(prefs.getBoolean("paused",false))"Resume session" else "Start focus",fontWeight=FontWeight.Bold)
  }
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
   OutlinedButton(onClick={action(FloatingTimerService.ACTION_STOP);remaining=duration*60},modifier=Modifier.weight(1f)){Icon(Icons.Rounded.Refresh,null);Text("Reset")}
   OutlinedButton(onClick={permissionInfo=true},modifier=Modifier.weight(1f)){Icon(Icons.Rounded.PictureInPictureAlt,null);Text(if(overlayAllowed)"Floating timer" else "Enable floating")}
  }
  Panel{
   Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Rounded.PictureInPictureAlt,null,tint=Accent);Spacer(Modifier.width(8.dp));Column{Text("Floating timer",color=Ink,fontSize=16.sp,fontWeight=FontWeight.Bold);Text("Keep your countdown visible over other apps.",color=Muted,fontSize=12.sp)}}
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("BUBBLE" to "Bubble","PILL" to "Pill").forEach{(v,label)->FilterChip(selected=style==v,onClick={style=v;prefs.edit().putString("style",v).apply()},modifier=Modifier.weight(1f),label={Text(label)})}}
   Text(if(overlayAllowed)"Overlay permission is enabled. Start a session to show the floating control." else "Overlay access is optional. The timer still works with its ongoing notification if you decline.",color=Muted,fontSize=11.sp)
  }
  Panel{FocusGuardPanel()}
  Panel{StudyIntelligencePanel()}
 }
 if(custom)AlertDialog(onDismissRequest={custom=false},title={Text("Custom focus duration")},text={OutlinedTextField(customMinutes,{customMinutes=it.filter(Char::isDigit).take(3)},singleLine=true,label={Text("Minutes")})},confirmButton={TextButton(onClick={val m=customMinutes.toIntOrNull()?.coerceIn(1,180);if(m!=null){duration=m;mode="Focus";remaining=m*60;prefs.edit().putInt("remaining",remaining).apply()};custom=false}){Text("Apply")}},dismissButton={TextButton(onClick={custom=false}){Text("Cancel")}})
 if(permissionInfo)AlertDialog(onDismissRequest={permissionInfo=false},title={Text("Floating timer permission")},text={Text("Android asks you to approve 'Display over other apps'. DAYFLOW uses this only for your visible timer bubble or pill. You can decline and keep using the in-app timer and notification.")},confirmButton={TextButton(onClick={permissionInfo=false;if(Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(context))context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+context.packageName)))}){Text("Open settings")}},dismissButton={TextButton(onClick={permissionInfo=false}){Text("Not now")}})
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
    val calibration=RealityTracker.calibration(history)
    val now=Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY)*60+it.get(Calendar.MINUTE) }
    // Adapt future estimates using the user's own recorded actual durations.
    val slots=AdaptiveDayEngine.reschedule(plans.mapIndexed { i,p ->
        PlannedAction(i.toString(),p.title,(p.minutes*calibration).toInt().coerceIn(5,480),p.priority,p.done)
    },now,600)
    val total=times.sumOf{it.minutes}
    LazyColumn(modifier.fillMaxSize(),contentPadding=PaddingValues(18.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
        item { Header("Your personal operating system","Intelligence","Plan realistically. Learn from your days. Stay balanced.") }
        item {
            ScrollableTabRow(selectedTabIndex=listOf("Plan","Study","Goals","Reality","Reflect","Balance").indexOf(section),edgePadding=0.dp) {
                listOf("Plan","Study","Goals","Reality","Reflect","Balance").forEachIndexed { i,s ->
                    Tab(selected=section==s,onClick={section=s},text={Text(s)})
                }
            }
        }
        when(section) {
            "Study" -> { item { StudyIntelligenceDashboard() } }
            "Plan" -> {
                item { Panel {
                    Text("ADAPTIVE DAY",color=Accent,fontWeight=FontWeight.Bold,fontSize=10.sp)
                    Text("Your next realistic actions",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold)
                    Text("Learns from your recorded actual durations and suggests more realistic time blocks. Suggested times never change your tasks automatically. Current adjustment: ${"%.2f".format(calibration)}×.",color=Muted,fontSize=12.sp)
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
private fun DayflowUpdateCard() {
    val context = LocalContext.current
    val state by DayflowUpdateManager.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    Panel {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                Text("DAYFLOW UPDATES",color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)
                Text("Stay up to date",color=Ink,fontSize=18.sp,fontWeight=FontWeight.Bold)
            }
            Icon(Icons.Rounded.SystemUpdateAlt,null,tint=Accent)
        }
        when(val current=state) {
            DayflowUpdateState.Idle, DayflowUpdateState.Checking -> {
                Text("Checking GitHub for the latest stable release…",color=Muted,fontSize=12.sp)
                if(current is DayflowUpdateState.Idle) TextButton(onClick={scope.launch{DayflowUpdateManager.checkAndAutoDownload(context)}}) { Text("Check for updates") }
                else LinearProgressIndicator(modifier=Modifier.fillMaxWidth(),color=Accent)
            }
            DayflowUpdateState.UpToDate -> {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle,null,tint=Accent)
                    Text("You're using the latest stable version.",color=Ink,fontSize=13.sp,modifier=Modifier.padding(start=8.dp))
                }
                TextButton(onClick={scope.launch{DayflowUpdateManager.checkAndAutoDownload(context)}}) { Text("Check again") }
            }
            is DayflowUpdateState.Available -> {
                Text("Version ${current.release.versionName} is available.",color=Ink,fontWeight=FontWeight.SemiBold)
                Text(current.release.notes, color=Muted,fontSize=12.sp,maxLines=5)
                Text(if(current.waitingForWifi) "Waiting for unmetered Wi-Fi. DAYFLOW downloads updates automatically on Wi-Fi." else "Preparing your update…",color=Muted,fontSize=11.sp)
                TextButton(onClick={scope.launch{DayflowUpdateManager.checkAndAutoDownload(context)}}) { Text("Check Wi-Fi and download") }
            }
            is DayflowUpdateState.Downloading -> {
                Text("Downloading version ${current.release.versionName}",color=Ink,fontWeight=FontWeight.SemiBold)
                LinearProgressIndicator(progress={current.percent/100f},modifier=Modifier.fillMaxWidth(),color=Accent)
                Text("${current.percent}% downloaded · Wi-Fi only",color=Muted,fontSize=12.sp)
            }
            is DayflowUpdateState.Ready -> {
                Text("Version ${current.release.versionName} is downloaded and verified.",color=Ink,fontWeight=FontWeight.SemiBold)
                Text(current.release.notes,color=Muted,fontSize=12.sp,maxLines=5)
                Text("Android will ask you to confirm installation. If prompted, allow DAYFLOW to install unknown apps, return here, then tap Install.",color=Muted,fontSize=11.sp)
                Button(onClick={DayflowUpdateManager.install(context,current.apk)},modifier=Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.SystemUpdateAlt,null)
                    Text("Install DAYFLOW update")
                }
            }
            is DayflowUpdateState.Incompatible -> {
                Text("This update isn't compatible with this installation.",color=Ink,fontWeight=FontWeight.SemiBold)
                Text(current.message,color=Muted,fontSize=12.sp)
                TextButton(onClick={scope.launch{DayflowUpdateManager.checkAndAutoDownload(context)}}) { Text("Check again") }
            }
            is DayflowUpdateState.Failed -> {
                Text("Update check couldn't finish.",color=Ink,fontWeight=FontWeight.SemiBold)
                Text(current.message,color=Muted,fontSize=12.sp)
                TextButton(onClick={scope.launch{DayflowUpdateManager.checkAndAutoDownload(context)}}) { Text("Try again") }
            }
        }
        Text("Automatic downloads use unmetered Wi-Fi only. APKs are SHA-256 checked; Android's package installer always asks before installing.",color=Muted,fontSize=10.sp)
    }
}

@Composable
private fun SettingsScreen(theme:DayflowThemeMode,onSelect:(DayflowThemeMode)->Unit) {
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
        item { Header("Make it feel like yours","Appearance","Choose a calm workspace that suits you.") }
        item { DayflowUpdateCard() }
        item { Panel {
            Text("DYNAMIC PREMIUM",color=Accent,fontSize=10.sp,fontWeight=FontWeight.Bold)
            ThemeOption("Dynamic · Light",DayflowThemeMode.DYNAMIC_LIGHT,theme,onSelect)
            ThemeOption("Dynamic · Dark",DayflowThemeMode.DYNAMIC_DARK,theme,onSelect)
        } }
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

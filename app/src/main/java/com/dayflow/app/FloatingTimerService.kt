package com.dayflow.app
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.*
import android.provider.Settings
import android.view.*
import android.widget.TextView
import kotlin.math.abs

/** User-started countdown; the overlay appears only after explicit Android permission. */
class FloatingTimerService:Service(){
 companion object{
  const val ACTION_START="com.dayflow.app.timer.START";const val ACTION_PAUSE="com.dayflow.app.timer.PAUSE";const val ACTION_RESUME="com.dayflow.app.timer.RESUME";const val ACTION_STOP="com.dayflow.app.timer.STOP"
  const val EXTRA_SECONDS="seconds";const val EXTRA_STYLE="style";private const val CHANNEL="dayflow_focus_timer";private const val ID=4102
 }
 private val handler=Handler(Looper.getMainLooper());private val prefs by lazy{getSharedPreferences("dayflow_floating_timer",0)}
 private var wm:WindowManager?=null;private var bubble:TextView?=null;private var style="BUBBLE";private var sx=0;private var sy=0;private var rx=0f;private var ry=0f;private var moved=false
 override fun onBind(intent:Intent?):IBinder?=null
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
  createChannel()
  if(Build.VERSION.SDK_INT>=34)startForeground(ID,notification(0,true),ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)else startForeground(ID,notification(0,true))
  when(intent?.action){
   ACTION_START->{val n=intent.getIntExtra(EXTRA_SECONDS,1500).coerceIn(60,10800);style=intent.getStringExtra(EXTRA_STYLE)?:"BUBBLE";prefs.edit().putInt("remaining",n).putInt("duration",n).putLong("end_elapsed",SystemClock.elapsedRealtime()+n*1000L).putBoolean("running",true).putBoolean("paused",false).putString("style",style).apply()}
   ACTION_PAUSE->{val n=((prefs.getLong("end_elapsed",0L)-SystemClock.elapsedRealtime()).coerceAtLeast(0L)/1000L).toInt();prefs.edit().putInt("remaining",n).putBoolean("running",false).putBoolean("paused",true).apply()}
   ACTION_RESUME->{val n=prefs.getInt("remaining",0);if(n>0)prefs.edit().putLong("end_elapsed",SystemClock.elapsedRealtime()+n*1000L).putBoolean("running",true).putBoolean("paused",false).apply()}
   ACTION_STOP->{prefs.edit().putBoolean("running",false).putBoolean("paused",false).putInt("remaining",prefs.getInt("duration",1500)).apply();stopSelf();return START_NOT_STICKY}
   else->{if(!prefs.getBoolean("running",false)&&!prefs.getBoolean("paused",false)){stopSelf();return START_NOT_STICKY};style=prefs.getString("style","BUBBLE")?:"BUBBLE"}
  }
  handler.removeCallbacks(tick);handler.post(tick);return START_STICKY
 }
 private val tick=object:Runnable{override fun run(){
  val active=prefs.getBoolean("running",false);val n=if(active)((prefs.getLong("end_elapsed",0L)-SystemClock.elapsedRealtime()).coerceAtLeast(0L)/1000L).toInt()else prefs.getInt("remaining",0)
  if(active&&n<=0)prefs.edit().putBoolean("running",false).putBoolean("paused",false).putInt("remaining",0).apply()else prefs.edit().putInt("remaining",n).apply()
  getSystemService(NotificationManager::class.java).notify(ID,notification(n,active&&n>0));ensureBubble();updateBubble(n,active&&n>0)
  if(prefs.getBoolean("running",false)||prefs.getBoolean("paused",false))handler.postDelayed(this,1000L)else stopSelf()
 }}
 private fun createChannel(){if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL,"Focus timer",NotificationManager.IMPORTANCE_LOW))}
 private fun notification(n:Int,active:Boolean):Notification{
  val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE);val t="%02d:%02d".format(n/60,n%60)
  return if(Build.VERSION.SDK_INT>=26)Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(if(active)"DAYFLOW · Focus session"else"DAYFLOW · Session paused").setContentText("$t remaining · Tap to return").setContentIntent(open).setOngoing(active).setOnlyAlertOnce(true).build()
  else @Suppress("DEPRECATION") Notification.Builder(this).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("DAYFLOW · Focus timer").setContentText("$t remaining").setContentIntent(open).setOngoing(active).build()
 }
 private fun ensureBubble(){
  if(Build.VERSION.SDK_INT>=23&&!Settings.canDrawOverlays(this)){removeBubble();return};if(bubble!=null)return
  style=prefs.getString("style",style)?:"BUBBLE";wm=getSystemService(WINDOW_SERVICE)as WindowManager
  val v=TextView(this).apply{gravity=Gravity.CENTER;textSize=if(style=="BUBBLE")15f else 13f;setTextColor(Color.WHITE);setPadding(18,12,18,12);background=shape(true);elevation=12f;contentDescription="DAYFLOW timer. Tap to pause or resume. Drag to move."}
  val p=WindowManager.LayoutParams(if(style=="BUBBLE")78 else -2,if(style=="BUBBLE")78 else -2,if(Build.VERSION.SDK_INT>=26)WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.TOP or Gravity.END;x=22;y=220}
  v.setOnTouchListener{view,event->when(event.action){
   MotionEvent.ACTION_DOWN->{moved=false;sx=p.x;sy=p.y;rx=event.rawX;ry=event.rawY;true}
   MotionEvent.ACTION_MOVE->{val dx=(rx-event.rawX).toInt();val dy=(event.rawY-ry).toInt();if(abs(dx)>5||abs(dy)>5)moved=true;p.x=(sx+dx).coerceAtLeast(0);p.y=(sy+dy).coerceAtLeast(40);runCatching{wm?.updateViewLayout(view,p)};true}
   MotionEvent.ACTION_UP->{if(!moved)toggleTimer();true};else->true}}
  bubble=v;runCatching{wm?.addView(v,p)}.onFailure{bubble=null}
 }
 private fun shape(active:Boolean)=GradientDrawable().apply{setColor(if(active)Color.rgb(43,42,72)else Color.rgb(65,61,91));cornerRadius=if(style=="BUBBLE")1000f else 64f;setStroke(2,Color.rgb(153,139,255))}
 private fun toggleTimer(){val i=Intent(this,FloatingTimerService::class.java).setAction(if(prefs.getBoolean("running",false))ACTION_PAUSE else ACTION_RESUME);if(Build.VERSION.SDK_INT>=26)startForegroundService(i)else startService(i)}
 private fun updateBubble(n:Int,active:Boolean){bubble?.apply{text=if(style=="BUBBLE")"%02d:%02d".format(n/60,n%60)else "◷  %02d:%02d   %s".format(n/60,n%60,if(active)"Ⅱ"else"▶");background=shape(active)}}
 private fun removeBubble(){val v=bubble?:return;runCatching{wm?.removeView(v)};bubble=null}
 override fun onDestroy(){handler.removeCallbacks(tick);removeBubble();super.onDestroy()}
}
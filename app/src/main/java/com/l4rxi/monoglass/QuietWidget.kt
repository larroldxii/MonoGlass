package com.l4rxi.monoglass

import android.appwidget.*
import android.content.*
import android.os.Bundle
import android.view.*
import android.widget.RemoteViews
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.*

class QuietWidget:AppWidgetProvider(){
    override fun onUpdate(c:Context,m:AppWidgetManager,ids:IntArray){ids.forEach{update(c,m,it)}}
    override fun onAppWidgetOptionsChanged(c:Context,m:AppWidgetManager,id:Int,options:Bundle){update(c,m,id)}
    companion object{
        // Rebuild from a small set of appearance fields. No layers, actions, text or credentials.
        fun safe(p:Preset)=Preset(id="quiet",name="Quiet",color=BlackStyle.tone(p.color),glassStyle=p.glassStyle,
            opacity=p.opacity,radius=p.radius,border=p.border,borderWidth=p.borderWidth,glowColor=BlackStyle.tone(p.glowColor),
            highlight=p.highlight,edgeGlow=p.edgeGlow,frost=p.frost,innerShade=p.innerShade,
            gradientAngle=p.gradientAngle,gradientStart=BlackStyle.black,gradientEnd=BlackStyle.black,finish=p.finish)
        fun prefs(c:Context)=c.getSharedPreferences("quiet_style",0)
        fun saved(c:Context)=runCatching{safe(Preset.parse(org.json.JSONObject(prefs(c).getString("look","{}")!!)))}.getOrElse{safe(Preset())}
        fun ids(c:Context)=AppWidgetManager.getInstance(c).getAppWidgetIds(ComponentName(c,QuietWidget::class.java))
        fun views(c:Context,p:Preset,width:Int,height:Int,position:String,info:String):RemoteViews{
            val v=RemoteViews(c.packageName,R.layout.quiet_widget)
            val d=minOf(c.resources.displayMetrics.density,480f/maxOf(width,height))
            val ink=android.graphics.Color.parseColor(p.color)
            v.setImageViewBitmap(R.id.quiet_glass,WidgetImages.background((width*d).toInt().coerceAtLeast(1),(height*d).toInt().coerceAtLeast(1),d,p))
            v.setInt(R.id.quiet_stack,"setGravity",Gravity.CENTER_VERTICAL or when(position){"Left"->Gravity.LEFT;"Right"->Gravity.RIGHT;else->Gravity.CENTER_HORIZONTAL})
            listOf(R.id.quiet_clock,R.id.quiet_date,R.id.quiet_power).forEach{v.setTextColor(it,ink)}
            v.setTextViewTextSize(R.id.quiet_clock,android.util.TypedValue.COMPLEX_UNIT_DIP,minOf(56f,(width-16)/3.4f,height*.48f))
            v.setViewVisibility(R.id.quiet_date,if(info=="Date")View.VISIBLE else View.GONE)
            v.setViewVisibility(R.id.quiet_power,if(info=="Battery")View.VISIBLE else View.GONE)
            if(info=="Battery")v.setTextViewText(R.id.quiet_power,AdvancedElements.battery(c)?.let{"$it%"}?:"—")
            v.setContentDescription(R.id.quiet_power,WidgetSpeech.battery(c))
            return v
        }
        fun update(c:Context,m:AppWidgetManager,id:Int){
            val opts=m.getAppWidgetOptions(id)
            val width=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH,180).coerceIn(68,900)
            val height=opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,90).coerceIn(48,900)
            m.updateAppWidget(id,views(c,saved(c),width,height,prefs(c).getString("position","Center").orEmpty(),prefs(c).getString("info","Date").orEmpty()))
        }
    }
}

@Composable internal fun LockPreview(p:Preset,settings:Boolean=false){
    val c=LocalContext.current
    var open by rememberSaveable{mutableStateOf(false)}
    OutlinedButton(onClick={open=!open},modifier=Modifier.fillMaxWidth().testTag("quiet_preview")){
        Text(if(open)"Close lock screen preview" else if(settings)"Lock screen setup" else "Lock screen preview")
    }
    if(!open)return
    val prefs=QuietWidget.prefs(c)
    var position by rememberSaveable{mutableStateOf(prefs.getString("position","Center").orEmpty())}
    var info by rememberSaveable{mutableStateOf(prefs.getString("info","Date").orEmpty())}
    var wall by rememberSaveable{mutableStateOf("Midnight")}
    var message by remember{mutableStateOf("")}
    val look=remember(p){if(settings)QuietWidget.saved(c) else QuietWidget.safe(p)}
    val image=remember(look){WidgetImages.background(480,200,1.5f,look)}
    val ink=Color(android.graphics.Color.parseColor(look.color))
    val bg=when(wall){"Sand"->listOf(Color(0xfff6cd94),Color(0xff7c4560));"Forest"->listOf(Color(0xff238d85),Color(0xff15243a));else->listOf(Color(0xff262345),Color.Black)}
    Box(Modifier.fillMaxWidth().height(192.dp).background(Brush.linearGradient(bg),RoundedCornerShape(22.dp)).padding(20.dp)){
        Image(image.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
        val align=when(position){"Left"->Alignment.CenterStart;"Right"->Alignment.CenterEnd;else->Alignment.Center}
        Column(Modifier.align(align).padding(horizontal=16.dp),horizontalAlignment=Alignment.CenterHorizontally){
            Text(android.text.format.DateFormat.getTimeFormat(c).format(java.util.Date()),color=ink,fontSize=32.sp)
            if(info=="Date")Text(java.text.SimpleDateFormat("EEE, MMM d",java.util.Locale.getDefault()).format(java.util.Date()),color=ink)
            if(info=="Battery")Text(AdvancedElements.battery(c)?.let{"$it%"}?:"—",color=ink)
        }
    }
    Options(listOf("Midnight","Forest","Sand"),wall){wall=it}
    Options(listOf("Left","Center","Right"),position){position=it}
    Options(listOf("Clock only","Date","Battery"),info){info=it}
    Text("MonoGlass Quiet uses your black glass style. Only the clock and optional date or battery are visible. All tap actions are disabled.",style=MaterialTheme.typography.bodySmall)
    Button(onClick={
        prefs.edit().putString("look",look.json().toString()).putString("info",info).putString("position",position).apply()
        QuietWidget().onUpdate(c,AppWidgetManager.getInstance(c),QuietWidget.ids(c))
        message="Style saved for all Quiet widgets."
    },modifier=Modifier.testTag("save_quiet")){Text("Save Quiet style")}
    if(message.isNotBlank())Text(message)
    val registered=remember{AppWidgetManager.getInstance(c).installedProviders.any{it.provider==ComponentName(c,QuietWidget::class.java)}}
    val lockStar=remember{runCatching{c.packageManager.getApplicationInfo("com.samsung.systemui.lockstar",0).enabled}.getOrDefault(false)}
    Text(if(registered)"Quiet provider registered" else "Quiet provider not detected")
    Text(if(lockStar)"LockStar detected" else "LockStar not detected")
    Text("Check your lock screen widget picker or Samsung Good Lock → LockStar for MonoGlass Quiet. Availability depends on the host. Saving a style does not place a widget.",style=MaterialTheme.typography.bodySmall)
}

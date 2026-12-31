package com.l4rxi.monoglass

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date

internal object WidgetHealth {
    private val dynamic=setOf("HA control","Calendar","Countdown","Battery","Ring","System info","Weather","Slideshow","Agenda","Screen time","Network","Track title","Artist","Album art","Play / pause","Music bars")
    fun periodic(p:Preset)=p.kit.home.agenda || p.kit.pages.isNotEmpty() || p.smart.mode!="Off" || p.type in setOf("Battery","Weather","Music") ||
        p.type=="Custom" && p.layers.any{l-> !l.hidden && (l.daily() || l.option=="Zone label" || l.kind in dynamic || l.accent || l.kind=="Progress" ||
            l.condition.isNotBlank() || l.meter.isNotBlank() || Expressions.token.containsMatchIn(l.value))}
    // A static clock/date uses native launcher views. Refresh its scheduled finish
    // at a boundary, or hourly as a fallback for time zone and clock changes.
    fun samePhase(p:Preset,last:Long,now:Long,zone:java.time.ZoneId=java.time.ZoneId.systemDefault()):Boolean{
        if(last<=0 || now-last !in 0L until 3600000L || p.smart.mode !in
            setOf("Time range","Dawn / dusk","Day and night","Saved styles","Daily light"))return false
        if(periodic(p.copy(smart=SmartRule())))return false
        if(p.smart.mode=="Daily light"){
            fun phase(ms:Long)=StackEngine.dayPeriod(java.time.Instant.ofEpochMilli(ms).atZone(zone).hour)
            return phase(last)==phase(now)
        }
        fun night(ms:Long)=SmartRules.inRange(java.time.Instant.ofEpochMilli(ms).atZone(zone).hour,p.smart.start,p.smart.end)
        return night(last)==night(now)
    }
    fun localStatsOnly(p:Preset)=p.type=="Custom" && p.smart.mode=="Off" &&
        p.kit.pages.isEmpty() && !p.kit.home.live && !p.kit.home.agenda &&
        p.layers.filterNot{it.hidden}.all{
            it.condition.isBlank() && it.meter.isBlank() && !it.accent && !Expressions.token.containsMatchIn(it.value) &&
                (it.kind in listOf("Clock","Date","World clock","Text","Shape","Battery") ||
                    it.kind in listOf("Ring","System info") && it.option in HomePanels.readings+"Battery")
        }
    fun defer(c:Context,id:Int,p:Preset,now:Long):Boolean{
        if(prefs(c).getBoolean("failed$id",false))return false
        val last=last(c,id)
        if(samePhase(p,last,now))return true
        // Local, non-interactive statistics can refresh half as often on low power.
        if(last>0 && now-last in 0L until 1800000L && localStatsOnly(p) && savingPower(c))return true
        // Keep all data fetches, stack changes and automation checks on schedule.
        return p.smart.mode=="Off" && p.kit.pages.isEmpty() && !p.kit.home.agenda &&
            p.type!="Weather" && p.layers.none{it.kind=="Weather" || it.kind=="HA control" || it.option=="Bluetooth battery"} &&
            last>0 && now-last in 0L until (if(savingPower(c))600000L else 90000L)
    }
    fun musicExpression(p:Preset):Boolean{
        fun uses(s:String)=s.contains("playing")||s.contains("progress")||s.contains("remaining")||s.contains("elapsed")
        return uses(p.kit.vars)||p.layers.any{!it.hidden && (uses(it.condition)||uses(it.meter)||uses(it.value))}
    }
    fun onMediaChange(root:Preset,visible:Preset)=
        (root.kit.mode in listOf("Playing","Adaptive") && root.kit.pages.isNotEmpty()) || media(visible) || musicExpression(visible)
    fun needsProgress(p:Preset,expanded:Boolean?=null)=p.type=="Music" && p.showProgress || musicExpression(p) ||
        p.type=="Custom" && p.layers.any{!it.hidden && (expanded==null || WidgetInteraction.active(it,expanded)) && it.meter.isBlank() &&
            (it.kind=="Progress" || it.kind=="Ring" && it.option=="Music" || p.kit.flipCover && expanded!=false && it.kind=="Album art" && it.action=="Toggle details")}
    fun refreshBatteryIfNeeded(c:Context){
        val store=Store(c)
        val now=System.currentTimeMillis()
        GlassWidget.ids(c).forEach{id->
            val p=store.widget(id) ?: return@forEach
            if((p.type=="Battery" || p.smart.mode in listOf("Low battery","Battery colors") || p.layers.any{!it.hidden && (it.kind=="Battery" || it.kind=="Ring" && it.option=="Battery")})
                && now-last(c,id) !in 0L..120000L)Weather.refreshOne(c,id)
        }
    }
    fun mediaLayer(l:CanvasLayer)=!l.hidden && (l.accent || l.option=="Live capsule" ||
        l.action in PlayerTools.modes || l.action in setOf("Previous","Next","Play / pause","Back 10s","Forward 10s") || l.kind in mediaKinds || l.kind=="Progress" && l.meter.isBlank() || l.kind=="Ring" && l.option=="Music" && l.meter.isBlank())
    private val mediaKinds=setOf("Artist","Album art","Track title","Music bars","Play / pause")
    fun media(p:Preset)=p.kit.albumGlow || p.smart.mode=="Playing music" || p.type=="Music" || p.smart.mode=="Album artwork" || p.layers.any(::mediaLayer)
    // Recreate the launcher views and their PendingIntents without replacing the binding
    // or resetting the active page, expanded controls, or checklist values.
    fun repair(c:Context,id:Int):Boolean{
        if(id !in GlassWidget.ids(c))return false
        val saved=Store(c).widget(id)?:return false
        return runCatching{
            Weather.schedule(c)
            GlassWidget.render(c,id)
            val visible=SmartRules.effective(c,StackEngine.resolve(c,id,saved).design)
            if(HomeAssistant.needsRefresh(visible))Weather.refreshOne(c,id,true)
            StudioDiagnostics.record(c,"Widget repair submitted")
            true
        }.getOrElse{StudioDiagnostics.record(c,"Widget repair failed",it);false}
    }
    private fun prefs(c:Context)=c.getSharedPreferences("widget_health",Context.MODE_PRIVATE)
    fun remove(c:Context,id:Int){
        prefs(c).edit().remove("last$id").remove("failed$id").remove("weather$id").remove("count$id").remove("time$id").remove("errors$id").apply()
    }
    @Composable fun performance(c:Context){
        var refresh by remember{mutableIntStateOf(0)}
        val ids=remember(refresh){GlassWidget.ids(c)}
        val data=remember(refresh){prefs(c).all}
        Text("Widget performance",style=MaterialTheme.typography.titleMedium)
        if(ids.isEmpty())Text("Add a widget to see rendering times and failures.")
        else {
            Text("Time to build and submit each widget to Android.")
            ids.forEach{id->
                val count=data["count$id"] as? Long ?: 0L
                val ms=data["time$id"] as? Long ?: 0L
                val errors=data["errors$id"] as? Long ?: 0L
                Text((Store(c).widget(id)?.name?:"Widget")+" · #"+id)
                Text(if(count==0L)"Waiting for first update" else "$count renders · "+ms/count+" ms average · $errors failed",style=MaterialTheme.typography.bodySmall)
            }
            TextButton({refresh++}){Text("Refresh metrics")}
        }
    }
    @Synchronized fun rendered(c:Context,id:Int,ok:Boolean,ms:Long=0L){
        val editor=prefs(c).edit().putBoolean("failed$id",!ok)
        val data=prefs(c)
        editor.putLong("count$id",data.getLong("count$id",0)+1)
        editor.putLong("time$id",data.getLong("time$id",0)+ms)
        if(!ok)editor.putLong("errors$id",data.getLong("errors$id",0)+1)
        if(ok)editor.putLong("last$id",System.currentTimeMillis())
        editor.apply()
    }
    fun weather(c:Context,id:Int,ok:Boolean){prefs(c).edit().putBoolean("weather$id",!ok).apply()}
    fun last(c:Context,id:Int)=prefs(c).getLong("last$id",0L)
    fun status(c:Context,id:Int,p:Preset,now:Long):String {
        val last=last(c,id)
        val age=Weather.oldest(c,p)?.let{now-it}
        return when {
            prefs(c).getBoolean("failed$id",false)->"Widget update failed. Try refreshing."
            Weather.invalidLocation(p)->"Set a weather location in the editor."
            age!=null && prefs(c).getBoolean("weather$id",false)->"Weather refresh failed. Check your connection."
            age!=null && age !in 0L..3600000L->"Weather data is missing or over an hour old."
            last==0L->"No update recorded yet"
            periodic(p) && now-last !in 0L..3600000L->"Update overdue"
            else->"Update sent to launcher"
        }
    }
}

private fun stamp(time:Long)=if(time<=0L)"None yet" else
    DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(time))

@Composable internal fun WidgetHealthDialog(only:Int?=null,close:()->Unit){
    val c=LocalContext.current
    val foreground=foregroundPreview()
    var now by remember{mutableLongStateOf(System.currentTimeMillis())}
    var message by remember{mutableStateOf("")}
    LaunchedEffect(foreground){
        if(foreground)while(true){now=System.currentTimeMillis();delay(3000)}
    }
    val store=remember(c){Store(c)}
    val ids=remember(now,only){GlassWidget.ids(c).filter{only==null || it==only}}
    fun launch(intent:Intent){
        runCatching{c.startActivity(intent)}.onFailure{message="Could not open this setting on your phone."}
    }
    AlertDialog(onDismissRequest=close,title={Text("Widget health")},text={
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).testTag("widget_health"),
            verticalArrangement=Arrangement.spacedBy(8.dp)){
            if(ids.isEmpty())Text("No widgets installed. Add a design to your home screen first.")
            if(ids.size>1)TextButton(onClick={
                val count=ids.count{WidgetHealth.repair(c,it)}
                message="Repair requested for $count of "+ids.size+" widgets"
            }){Text("Repair all widgets")}
            if(message.isNotEmpty())Text(message)
            ids.forEach { id -> key(id){
                val saved=remember(now){store.widget(id)}
                val page=remember(now){saved?.let{StackEngine.resolve(c,id,it)}}
                val p=remember(now){page?.let{SmartRules.effective(c,it.design)}}
                HorizontalDivider()
                Text((p?.name ?: "Unconfigured widget")+" · #"+id,style=MaterialTheme.typography.titleMedium)
                if(p!=null){
                    if(saved!=null && page!=null && saved.kit.pages.isNotEmpty()){
                        Text(saved.kit.mode+" · Page "+(page.index+1)+" of "+page.total)
                        if(saved.kit.mode!="Tap")TextButton(onClick={
                            message=runCatching{StackEngine.resume(c,id);now=System.currentTimeMillis();"Automatic stack resumed"}
                                .getOrDefault("Could not resume stack")
                        }){Text("Resume automatic stack")}
                        if(page.total<=saved.kit.pages.size)Text("Missing stack pages. Reconnect them in the editor.",color=MaterialTheme.colorScheme.error)
                    }
                    val last=WidgetHealth.last(c,id)
                    Text(WidgetHealth.status(c,id,p,now))
                    val home=p.layers.filter{it.kind=="HA control"&&!it.hidden}
                    if(home.isNotEmpty()){
                        if(home.any{!HomeAssistant.valid(it)})Text("Check Home Assistant entity IDs in the editor.")
                        if(home.any{HomeAssistant.status(c,it).startsWith("Stale")||HomeAssistant.status(c,it)=="Check entity"})Text("Some readings are outdated or unavailable.")
                        OutlinedButton(onClick={launch(Intent(c,HomeAssistantActivity::class.java).putExtra("settings",true))}){Text(if(HomeAssistant.configured(c))"Home Assistant connection" else "Connect Home Assistant")}
                    }
                    val issues=remember(now){
                        (StudioChecks.issues(c,saved?:p)+if(saved!=p)StudioChecks.issues(c,p) else emptyList()).distinct()
                    }
                    issues.forEach{Text(it,color=MaterialTheme.colorScheme.error)}
                    Text("Last update · "+stamp(last),style=MaterialTheme.typography.bodySmall)
                    Weather.oldest(c,p)?.let{Text("Weather data · "+stamp(it),style=MaterialTheme.typography.bodySmall)}
                    if(p.layers.any{!it.hidden && it.action in PlayerTools.timers} && !PlayerTools.hasClock(c))
                        Text("Timer buttons need a Clock app that accepts timers.")
                    if(WidgetHealth.media(p) || WidgetHealth.musicExpression(p)){
                        val enabled=Settings.Secure.getString(c.contentResolver,"enabled_notification_listeners")
                            .orEmpty().split(':').any{ComponentName.unflattenFromString(it)==ComponentName(c,MusicListener::class.java)}
                        if(!enabled)Text("Notification access is off. Playback controls and album art need this permission.")
                        if(!enabled)OutlinedButton(onClick={launch(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Allow music notification access")}
                        else if(Music.controller(c,p.kit.player)==null)Text(if(p.kit.player=="Auto")"No active music session. Start playback in your music app." else "Start playback in "+p.kit.player+" or select Auto in the editor.")
                    }
                    if(p.layers.any{!it.hidden && it.action in PlayerTools.modes}){
                        Music.controller(c,p.kit.player)?.let{ctrl->
                            val missing=p.layers.filterNot{it.hidden}.map{it.action}.distinct().filter{it in PlayerTools.modes && !PlayerTools.available(ctrl,it)}
                            if(missing.isNotEmpty())Text("Unavailable in this session · "+missing.joinToString())
                        }
                    }
                    if(p.layers.any{!it.hidden && (it.kind=="Agenda" || it.kind=="Calendar" && it.option=="Week agenda")} && c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)!=PackageManager.PERMISSION_GRANTED)
                        OutlinedButton(onClick={launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+c.packageName)))}){Text("Allow calendar in Permissions")}
                    if(p.layers.any{!it.hidden && it.kind=="Screen time"} && !UtilityElements.hasUsage(c))
                        OutlinedButton(onClick={launch(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}){Text("Allow usage access")}
                    var repairing by remember{mutableStateOf(false)}
                    var feedback by remember{mutableStateOf("")}
                    LaunchedEffect(repairing){
                        if(repairing){
                            val ok=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO){WidgetHealth.repair(c.applicationContext,id)}
                            now=System.currentTimeMillis()
                            feedback=if(ok)"Rebuilt controls and sent the widget to your launcher. Check any remaining settings above." else "Repair failed. Open the editor to check this widget."
                            repairing=false
                        }
                    }
                    OutlinedButton(enabled=!repairing,onClick={repairing=true},modifier=Modifier.testTag("repair_$id")){
                        Text(if(repairing)"Repairing…" else "Repair widget")
                    }
                    if(feedback.isNotEmpty())Text(feedback,style=MaterialTheme.typography.bodySmall)
                    var requested by remember{mutableLongStateOf(0L)}
                    val waiting=requested>last && now-requested<60000L
                    Button(onClick={
                        runCatching{Weather.refreshOne(c,id,true)}.onSuccess{
                            requested=System.currentTimeMillis()
                            message=""
                        }.onFailure{message="Unable to queue refresh."}
                    },enabled=!waiting,modifier=Modifier.testTag("refresh_$id")){Text(if(waiting)"Refresh queued" else "Refresh now")}
                }
                TextButton(onClick={launch(Intent(c,WidgetEditorActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("editing",true))}){Text("Edit widget")}
            }}
        }
    },confirmButton={TextButton(onClick=close){Text("Done")}})
}

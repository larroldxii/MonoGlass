package com.l4rxi.monoglass

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONObject
import org.json.JSONArray

data class HomeOptions(
    val agenda:Boolean=false,val forecast:Boolean=false,val record:Boolean=false,
    val wideStyle:String="",val landscape:Boolean=false,val threshold:Int=20,val hours:List<Int> = listOf(6,9,17,22),
    val live:Boolean=false,val stats:Boolean=false,val strip:Boolean=false,val taps:Boolean=true,
    /** The [SizeForms] sheet this widget follows, if any. */
    val sizes:String=""
){
    fun json()=JSONObject().put("agenda",agenda).put("forecast",forecast).put("record",record)
        .put("wideStyle",wideStyle).put("landscape",landscape).put("threshold",threshold).put("hours",JSONArray(hours)).put("live",live).put("stats",stats).put("strip",strip).put("taps",taps).put("sizes",sizes)
    companion object{
        fun parse(o:JSONObject?):HomeOptions{
            if(o==null)return HomeOptions()
            val times=o.optJSONArray("hours")
            val starts=List(4){times?.optInt(it,-1)?:-1}
            return HomeOptions(o.optBoolean("agenda"),o.optBoolean("forecast"),o.optBoolean("record"),
                o.optString("wideStyle").takeIf{it in QuickStyles.presets}.orEmpty(),
                o.optBoolean("landscape"),o.optInt("threshold",20).coerceIn(5,50),
                starts.takeIf{it.all{h->h in 0..23} && it.zipWithNext().all{(a,b)->a<b}}?:HomeOptions().hours,
                o.optBoolean("live"),o.optBoolean("stats"),o.optBoolean("strip"),o.optBoolean("taps",true),o.optString("sizes").takeIf{it in SizeForms.names}.orEmpty())
        }
    }
}

internal object HomePanels {
    const val stats="Device statistics"
    val readings=listOf("RAM used","Storage used","Battery temperature","Charging status")
    const val events="Clock agenda"
    const val weather="Forecast panel"
    const val art="Cover views"
    fun action(l:CanvasLayer):String?{
        if(l.hidden || l.rotation!=0 || l.locked)return null
        return when{
            l.kind=="System info" && l.value !in BatteryParts.gauges && l.value !in DashArt.figures && l.value !in DashArt.pairs && l.action=="None" && l.option in readings->stats
            l.kind=="Clock" && l.action=="None" && l.option !in listOf("Hours","Minutes")->events
            l.kind=="Weather" && l.option=="Temperature" && l.value !in DashArt.pairs && l.action in listOf("None","Refresh")->weather
            PlaybackStyle.eligible(l) && l.action=="None"->art
            else->null
        }
    }
    fun enabled(p:Preset,kind:String):Boolean=when(kind){
        stats->p.kit.home.stats
        events->p.kit.home.agenda
        weather->p.kit.home.forecast
        art->p.kit.home.record && !p.kit.flipCover
        else->false
    }
    fun count(kind:String)=when(kind){events->2;stats->readings.size;else->3}
    fun project(p:Preset,steps:Map<String,Int>):Preset{
        if(!p.kit.home.run{agenda||forecast||record||stats})return p
        return p.copy(layers=p.layers.map{l->
            val kind=action(l)?:return@map l
            if(!enabled(p,kind))return@map l
            val step=(steps[kind]?:0).coerceIn(0,count(kind)-1)
            val layer=l.copy(action=kind)
            when(kind){
                stats->layer.copy(value=if(SizeForms.follows(p))l.value else "Metric",option=readings[(readings.indexOf(l.option)+step)%readings.size])
                events->if(step==0)layer else layer.copy(kind="Agenda",option="Compact",size=14,font=if(layer.font==WidgetFonts.DM)WidgetFonts.DM else "Sans",bold=false)
                weather->if(step==0)layer else layer.copy(option=if(step==1)"Hourly" else "Seven days",size=14)
                else->when(step){
                    1->layer.copy(spin=false,mask="Rounded",option="Sleeve")
                    2->layer.copy(kind="Music bars",option="Mirror",spin=false)
                    else->layer.copy(spin=true,mask="Circle",option="Vinyl")
                }
            }
        })
    }
    private fun prefs(c:Context,id:Int)=c.getSharedPreferences("stack_"+id,Context.MODE_PRIVATE)
    private fun key(p:Preset,kind:String)="panel:"+p.id+":"+kind
    fun current(c:Context,id:Int,p:Preset):Map<String,Int>{
        if(!p.kit.home.run{agenda||forecast||record||stats})return emptyMap()
        val sp=prefs(c,id)
        return listOf(events,weather,art,stats).associateWith{sp.getInt(key(p,it),0)}
    }
    fun advance(c:Context,id:Int,p:Preset,kind:String):Boolean{
        if(!enabled(p,kind) || p.layers.none{action(it)==kind})return false
        val sp=prefs(c,id)
        val key=key(p,kind)
        sp.edit().putInt(key,(sp.getInt(key,0)+1)%count(kind)).apply()
        return true
    }
}

@Composable internal fun TapPanels(p:Preset,change:(Preset)->Unit){
    val available=p.layers.mapNotNull(HomePanels::action).toSet()
    val options=p.kit.home
    fun update(next:HomeOptions)=change(p.copy(kit=p.kit.copy(home=next)))
    TapTargets.summary(p)?.let{targets->
        FilterChip(options.taps,{update(options.copy(taps=!options.taps))},
            {Text("Tap opens the matching app")},modifier=Modifier.testTag("tap_apps"))
        Text(if(options.taps)"On your home screen, a tap opens $targets. Edit this widget from Library, or press and hold it on your home screen."
            else "On your home screen, a tap opens this editor.",fontSize=12.sp)
    }
    if(available.isEmpty())return
    if(HomePanels.stats in available){
        FilterChip(options.stats,{update(options.copy(stats=!options.stats))},
            {Text("Tap to cycle statistics")},modifier=Modifier.testTag("tap_stats"))
        if(options.stats)Text("Tap a reading to rotate memory, storage, battery temperature and charging status together.",fontSize=12.sp)
    }
    if(HomePanels.events in available){
        FilterChip(options.agenda,{update(options.copy(agenda=!options.agenda))},
            {Text("Tap clock for agenda")},modifier=Modifier.testTag("tap_agenda"))
        if(options.agenda)Text("Event names appear on your home screen. Tap again to return to the clock.",fontSize=12.sp)
    }
    if(HomePanels.weather in available){
        FilterChip(options.forecast,{update(options.copy(forecast=!options.forecast))},
            {Text("Tap temperature for forecast")},modifier=Modifier.testTag("tap_weather"))
        if(options.forecast)Text("Cycle through current, hourly and seven-day forecasts.",fontSize=12.sp)
    }
    if(HomePanels.art in available && !p.kit.flipCover){
        FilterChip(options.record,{update(options.copy(record=!options.record))},
            {Text("Cycle vinyl, cover and waveform")},modifier=Modifier.testTag("tap_record"))
        if(options.record)Text("Tap the artwork to switch views. Open Preview to try it.",fontSize=12.sp)
    }
}

internal object HomeCollection {
    data class SetStyle(val finish:String,val density:String,val corner:String)
    val collections=linkedMapOf(
        "Midnight" to SetStyle("Pure OLED","Compact","Soft"),
        "Glacier" to SetStyle("Frost","Balanced","Rounded"),
        "Mist" to SetStyle("Crystal","Spacious","Rounded"))
    fun matching(folder:String,name:String):List<Preset>{
        val style=collections.getValue(name)
        val base=listOf("Time / mono","Weather station","Now playing","Single charge").map{title->
            StudioLibrary.designs.first{it.title==title}.build()
        }
        return DesignSets.copies(base,folder,style.finish,"#FFFFFF").map{p->
            val surface=if(style.finish=="Crystal")p.copy(opacity=48) else p
            val shaped=FrameStyle.corner(FrameStyle.density(surface,style.density),style.corner)
            shaped.copy(smart=SmartRule(),kit=shaped.kit.copy(home=HomeOptions(
                forecast=p.name=="Weather station",record=p.name=="Now playing")))
        }
    }

    val titles=listOf("Time / mono","Weather station","Now playing","Orbit","Month at a glance")
    fun create(folder:String,style:String,color:String="#FFFFFF"):List<Preset>{
        val base=titles.map{title->StudioLibrary.designs.first{it.title==title}.build()}
        return DesignSets.copies(base,folder,style,color).map{
            it.copy(smart=SmartRule(),kit=it.kit.copy(home=HomeOptions(forecast=it.name=="Weather station",record=it.name=="Now playing")))
        }
    }
}

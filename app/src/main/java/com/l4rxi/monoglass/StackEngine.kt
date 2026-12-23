package com.l4rxi.monoglass

import android.content.Context
import android.media.session.PlaybackState
import android.widget.RemoteViews
import org.json.*

data class Kit(val pages:List<String> = emptyList(),val mode:String="Tap",val minutes:Int=30,val indicator:String="Dots",
    val vars:String="",val ink:String="#B0DFFF",val face:String="Sans",val player:String="Auto",val albumGlow:Boolean=false,val flipCover:Boolean=false,val home:HomeOptions=HomeOptions()){
    fun json()=JSONObject().put("pages",JSONArray(pages)).put("mode",mode).put("minutes",minutes)
        .put("indicator",indicator).put("vars",vars).put("ink",ink).put("face",face).put("player",player).put("albumGlow",albumGlow).put("flipCover",flipCover).put("home",home.json())
    companion object{
        val players=listOf("Auto","Plexamp","Spotify")
        val modes=listOf("Tap","Interval","Daily modes","Day / night","Playing","Low battery","Charging","Adaptive")
        val indicators=listOf("Dots","Numbers","Names")
        val fonts=listOf("Sans","Mono","Serif","Condensed")
        fun parse(o:JSONObject?):Kit{
            if(o==null)return Kit()
            val a=o.optJSONArray("pages")?:JSONArray()
            return Kit((0 until minOf(5,a.length())).map{a.optString(it).take(80)}.filter{it.isNotBlank()}.distinct(),
                o.optString("mode").takeIf{it in modes}?:"Tap",o.optInt("minutes",30).coerceIn(15,1440),
                o.optString("indicator").takeIf{it in indicators}?:"Dots",o.optString("vars").take(480),
                o.optString("ink").takeIf{it.matches(Regex("#[a-fA-F0-9]{6}"))}?:"#B0DFFF",
                o.optString("face").takeIf{it in fonts}?:"Sans",o.optString("player").takeIf{it in players}?:"Auto",o.optBoolean("albumGlow"),o.optBoolean("flipCover"),HomeOptions.parse(o.optJSONObject("home")))
        }
    }
}

internal object StackEngine {
    data class Page(val design:Preset,val index:Int,val total:Int,val indicator:String)
    private fun prefs(c:Context,id:Int)=c.getSharedPreferences("stack_"+id,Context.MODE_PRIVATE)
    fun expanded(c:Context,id:Int,p:Preset)=prefs(c,id).getBoolean("details:"+p.id,false)
    fun toggleDetails(c:Context,id:Int,p:Preset){
        prefs(c,id).edit().putBoolean("details:"+p.id,!expanded(c,id,p)).apply()
    }
    fun resume(c:Context,id:Int){
        prefs(c,id).edit().remove("key").remove("last").remove("manual").apply()
        GlassWidget.render(c,id)
    }
    fun clear(c:Context,id:Int){prefs(c,id).edit().clear().apply()}
    fun dayPeriod(hour:Int)=when(hour){in 6..8->0;in 9..16->1;in 17..21->2;else->3}
    fun index(kit:Kit,count:Int,now:Long,last:Long,manual:Int,hour:Int,playing:Boolean,battery:Int,charging:Boolean=false):Int{
        if(count<=1)return 0
        val elapsed=(now-last).coerceAtLeast(0L)
        val base=manual.coerceIn(0,count-1)
        if(last in 1..now && elapsed<900000L)return base
        return when(kit.mode){
            "Interval"->((base+elapsed/(kit.minutes.coerceAtLeast(15)*60000L))%count).toInt()
            "Daily modes"->kit.home.hours.indexOfLast{hour>=it}.let{if(it<0)3 else it}.coerceAtMost(count-1)
            "Day / night"->if(hour>=18||hour<7)1 else 0
            "Playing"->if(playing)1 else 0
            "Low battery"->if(battery in 0..kit.home.threshold)1 else 0
            "Charging"->if(charging)1 else 0
            "Adaptive"->when{
                charging->1
                battery in 0..kit.home.threshold && count>=3->2
                playing && count>=4->3
                else->0
            }
            else->base
        }
    }
    // Missing designs keep their role vacant. Never substitute another page for a trigger.
    fun rolePage(slots:List<Preset?>,pages:List<Preset>,target:Int):Int{
        val design=slots.getOrNull(target-1)?:return 0
        return pages.indexOfFirst{it.id==design.id}.coerceAtLeast(0)
    }
    fun allowed(p:Preset)=p.layers.none{it.kind=="HA control"}
    fun resolve(c:Context,id:Int,root:Preset,advance:Boolean=false,previous:Boolean=false):Page{
        val kit=root.kit
        if(kit.pages.isEmpty())return Page(root,0,1,kit.indicator)
        val saved=Store(c).presets().associateBy{it.id}
        val slots=kit.pages.map{saved[it]?.takeIf{it.id!=root.id && allowed(it)}}
        val pages=listOf(root)+slots.filterNotNull().distinctBy{it.id}
        val sp=prefs(c,id)
        val now=System.currentTimeMillis()
        val key=root.id+"|"+kit.pages.joinToString("|")+"|"+kit.mode
        val automatic=kit.mode in listOf("Daily modes","Adaptive","Charging","Playing","Low battery","Day / night")
        val same=sp.getString("key",null)==key
        val last=if(same)sp.getLong("last",0) else if(kit.mode=="Interval")now else 0L
        val manual=if(same)sp.getInt("manual",0) else 0
        val useSlots=automatic && !(last in 1..now && now-last<900000L)
        val target=index(kit,if(useSlots)slots.size+1 else pages.size,now,last,manual,java.time.LocalTime.now().hour,
            kit.mode in listOf("Playing","Adaptive") && Music.controller(c,kit.player)?.playbackState?.state==PlaybackState.STATE_PLAYING,
            if(kit.mode in listOf("Low battery","Adaptive"))AdvancedElements.battery(c)?:100 else 100,
            kit.mode in listOf("Charging","Adaptive") && c.getSystemService(android.os.BatteryManager::class.java)?.isCharging==true)
        var i=if(useSlots)rolePage(slots,pages,target) else target
        if(previous)i=(i+pages.size-1)%pages.size else if(advance)i=(i+1)%pages.size
        if(advance || previous || !same)sp.edit().putString("key",key).putLong("last",if(advance || previous)now else last).putInt("manual",i).apply()
        val p=pages[i]
        val design=if(i==0)p else p.copy(layers=p.layers.map{l->
            if(l.kind!="Switch" && l.kind!="Checklist")l else {
                val value=sp.getString(p.id+"/"+l.id+"/"+l.value.hashCode(),null)
                if(value==null)l else l.copy(value=value,habitDay=if(l.daily())sp.getString("day/"+p.id+"/"+l.id,"").orEmpty() else l.habitDay)
            }
        })
        return Page(design,i,pages.size,kit.indicator)
    }
    fun storeTap(c:Context,id:Int,before:Preset,after:Preset){
        val original=Store(c).presets().firstOrNull{it.id==before.id}?:return
        val editor=prefs(c,id).edit()
        after.layers.zip(before.layers).forEach{(a,b)->
            if(a.daily() && a.habitDay!=b.habitDay)editor.putString("day/"+original.id+"/"+a.id,a.habitDay)
            if(a.value!=b.value || a.habitDay!=b.habitDay)original.layers.find{it.id==a.id}?.let{editor.putString(original.id+"/"+it.id+"/"+it.value.hashCode(),a.value)}
        }
        editor.apply()
    }
    fun wrap(c:Context,id:Int,page:Page,body:RemoteViews):RemoteViews{
        if(page.total==1)return body
        return RemoteViews(c.packageName,R.layout.widget_stack).apply{
            removeAllViews(R.id.stack_body)
            addView(R.id.stack_body,body)
            val label=when(page.indicator){
                "Numbers"->"${page.index+1} / ${page.total}"
                "Names"->page.design.name
                else->(0 until page.total).joinToString("  "){if(it==page.index)"●" else "○"}
            }
            setContentDescription(R.id.stack_previous,"Previous widget")
            setOnClickPendingIntent(R.id.stack_previous,WidgetActions.pending(c,id,"stackPrevious"))
            setTextViewText(R.id.stack_next,label+"    ›")
            setContentDescription(R.id.stack_next,"Page ${page.index+1} of ${page.total}. Next widget")
            setOnClickPendingIntent(R.id.stack_next,WidgetActions.pending(c,id,"stackNext"))
        }
    }
}

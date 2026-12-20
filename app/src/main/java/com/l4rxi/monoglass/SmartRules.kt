package com.l4rxi.monoglass

import android.content.Context
import android.content.res.Configuration
import org.json.JSONObject
import java.time.LocalTime

data class SmartRule(val mode:String="Off",val start:Int=18,val end:Int=7,val threshold:Int=20,val style:String="Solid black",val alternate:String=""){
    fun json()=JSONObject().put("mode",mode).put("start",start).put("end",end).put("threshold",threshold).put("style",style).put("alternate",alternate)
    companion object{
        val modes=listOf("Off","Time range","Low battery","System theme","Album artwork","Scheduled design","Day and night","Battery colors","Wallpaper")
        fun parse(j:JSONObject?)=if(j==null)SmartRule()else SmartRule(j.optString("mode").takeIf{it in modes}?:"Off",j.optInt("start",18).coerceIn(0,23),j.optInt("end",7).coerceIn(0,23),j.optInt("threshold",20).coerceIn(5,100),j.optString("style").takeIf{it in QuickStyles.names}?:"Solid black",j.optString("alternate").take(80))
    }
}
object SmartRules{
    fun inRange(hour:Int,start:Int,end:Int)=if(start==end)false else if(start<end)hour in start until end else hour>=start||hour<end
    fun batteryColor(level:Int)=when {
        level<=20 -> "#FFA29A"
        level<=50 -> "#FFD187"
        else -> "#9BE5BD"
    }
    fun effective(c:Context,p:Preset):Preset{
        val rule=p.smart
        val scheduled=inRange(LocalTime.now().hour,rule.start,rule.end)
        return when(rule.mode){
            "Battery colors"->AdvancedElements.battery(c)?.let{QuickStyles.color(p,batteryColor(it))}?:p
            "Day and night"->if(scheduled)
                QuickStyles.color(QuickStyles.apply(p,"Solid black"),"#FFD3AE")
                else QuickStyles.color(QuickStyles.apply(p,"Frosted"),"#D7EEFF")
            "Wallpaper"->{
                val tone=if(android.os.Build.VERSION.SDK_INT>=31)runCatching{c.getColor(android.R.color.system_accent1_200)}.getOrNull() else null
                val color=tone?.let{String.format(java.util.Locale.ROOT,"#%06X",it and 0xffffff)}?:"#B4D8F8"
                QuickStyles.color(p,color).copy(glowColor=color)
            }
            "Time range"->if(scheduled)QuickStyles.apply(p,rule.style)else p
            "Low battery"->if((AdvancedElements.battery(c)?:101)<=rule.threshold)QuickStyles.apply(p,rule.style)else p
            "System theme"->{
                val dark=(c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES
                val accent=if(android.os.Build.VERSION.SDK_INT>=31)runCatching{c.getColor(if(dark)android.R.color.system_accent1_200 else android.R.color.system_accent1_700)}.getOrNull()else null
                val hex=accent?.let{String.format(java.util.Locale.ROOT,"#%06X",it and 0xffffff)}?:if(dark)"#FFFFFF" else "#D0D0D0"
                QuickStyles.color(p,hex)
            }
            "Album artwork"->AdvancedElements.artworkColor(Music.art(Music.controller(c,p.kit.player)))?.let{accent->
                val tinted=QuickStyles.color(p,accent).copy(glowColor=accent)
                if(p.glassStyle!="Gradient")tinted else {
                    val color=android.graphics.Color.parseColor(accent)
                    val dark=android.graphics.Color.rgb(android.graphics.Color.red(color)/3,android.graphics.Color.green(color)/3,android.graphics.Color.blue(color)/3)
                    tinted.copy(gradientStart=String.format(java.util.Locale.ROOT,"#%06X",dark and 0xffffff))
                }
            }?:p
            "Scheduled design"->if(scheduled&&rule.alternate!=p.id)Store(c).presets().find{it.id==rule.alternate&&it.layers.none{l->l.kind in listOf("Checklist","Switch","HA control")}}?.copy(smart=SmartRule())?:p else p
            else->p
        }
    }
}

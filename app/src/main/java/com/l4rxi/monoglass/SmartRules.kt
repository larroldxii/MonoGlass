package com.l4rxi.monoglass

import android.content.Context
import android.content.res.Configuration
import org.json.JSONObject
import java.time.LocalTime

data class SmartRule(val mode:String="Off",val start:Int=18,val end:Int=7,val threshold:Int=20,val style:String="Solid black",val alternate:String="",val night:String="",val nightStart:Int=22,val nightEnd:Int=7){
    fun remap(ids:Map<String,String>):SmartRule{
        val dayTarget=ids[alternate].orEmpty()
        val nightTarget=if(mode=="Home / work / night")ids[night].orEmpty() else ""
        if(mode in switches && dayTarget.isBlank() && nightTarget.isBlank())return SmartRule()
        return copy(alternate=dayTarget,night=nightTarget)
    }
    fun json()=JSONObject().put("mode",mode).put("start",start).put("end",end).put("threshold",threshold).put("style",style).put("alternate",alternate).put("night",night).put("nightStart",nightStart).put("nightEnd",nightEnd)
    companion object{
        val switches=listOf("Scheduled design","Headphones","Charging","Playing music","Home / work / night")
        val modes=listOf("Off","Time range","Low battery","System theme","Album artwork","Scheduled design","Day and night","Battery colors","Wallpaper")+switches.drop(1)
        fun parse(j:JSONObject?)=if(j==null)SmartRule()else SmartRule(j.optString("mode").takeIf{it in modes}?:"Off",j.optInt("start",18).coerceIn(0,23),j.optInt("end",7).coerceIn(0,23),j.optInt("threshold",20).coerceIn(5,100),j.optString("style").takeIf{it in QuickStyles.names}?:"Solid black",j.optString("alternate").take(80),j.optString("night").take(80),j.optInt("nightStart",22).coerceIn(0,23),j.optInt("nightEnd",7).coerceIn(0,23))
    }
}
object SmartRules{
    fun inRange(hour:Int,start:Int,end:Int)=if(start==end)false else if(start<end)hour in start until end else hour>=start||hour<end
    fun batteryColor(level:Int)=when {
        level<=20 -> "#FFA29A"
        level<=50 -> "#FFD187"
        else -> "#9BE5BD"
    }
    fun profile(rule:SmartRule,hour:Int,weekday:Int):String=when{
        inRange(hour,rule.nightStart,rule.nightEnd)->rule.night
        weekday in 1..5 && inRange(hour,rule.start,rule.end)->rule.alternate
        else->""
    }
    fun headphones(c:Context)=runCatching{
        c.getSystemService(android.media.AudioManager::class.java)?.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
            ?.any{it.type in setOf(android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                android.media.AudioDeviceInfo.TYPE_USB_HEADSET,android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                android.media.AudioDeviceInfo.TYPE_BLE_HEADSET)}==true
    }.getOrDefault(false)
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
            in SmartRule.switches->{
                val now=java.time.LocalDateTime.now()
                val target=when(rule.mode){
                    "Home / work / night"->profile(rule,now.hour,now.dayOfWeek.value)
                    "Charging"->if(c.getSystemService(android.os.BatteryManager::class.java)?.isCharging==true)rule.alternate else ""
                    "Headphones"->if(headphones(c))rule.alternate else ""
                    "Playing music"->if(Music.controller(c,p.kit.player)?.playbackState?.state==android.media.session.PlaybackState.STATE_PLAYING)rule.alternate else ""
                    else->if(scheduled)rule.alternate else ""
                }
                if(target.isBlank() || target==p.id)p else Store(c).presets().find{it.id==target &&
                    it.layers.none{l->l.kind in listOf("Checklist","Switch","HA control")}}?.copy(smart=SmartRule())?:p
            }
            else->p
        }
    }
}

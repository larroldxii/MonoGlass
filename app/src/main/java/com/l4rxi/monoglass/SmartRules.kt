package com.l4rxi.monoglass

import android.content.Context
import android.content.res.Configuration
import org.json.JSONObject
import java.time.LocalTime

data class SmartRule(val mode:String="Off",val start:Int=18,val end:Int=7,val threshold:Int=20,val style:String="Solid black",val alternate:String="",val night:String="",val nightStart:Int=22,val nightEnd:Int=7,val dayLook:String="",val nightLook:String=""){
    fun remap(ids:Map<String,String>):SmartRule{
        val dayTarget=ids[alternate].orEmpty()
        val nightTarget=if(mode=="Home / work / night")ids[night].orEmpty() else ""
        if(mode in switches && dayTarget.isBlank() && nightTarget.isBlank())return SmartRule()
        return copy(alternate=dayTarget,night=nightTarget)
    }
    fun json()=JSONObject().put("mode",mode).put("start",start).put("end",end).put("threshold",threshold).put("style",style).put("alternate",alternate).put("night",night).put("nightStart",nightStart).put("nightEnd",nightEnd).put("dayLook",dayLook).put("nightLook",nightLook)
    companion object{
        val switches=listOf("Scheduled design","Headphones","Charging","Playing music","Home / work / night","Wi-Fi","Rain or snow","Clear skies")
        val modes=listOf("Off","Time range","Low battery","System theme","Album artwork","Scheduled design","Day and night","Battery colors","Saved styles","Wallpaper","Weather finish","Daily light","Dawn / dusk")+switches.drop(1)
        fun parse(j:JSONObject?)=if(j==null)SmartRule()else SmartRule(j.optString("mode").takeIf{it in modes}?:"Off",j.optInt("start",18).coerceIn(0,23),j.optInt("end",7).coerceIn(0,23),j.optInt("threshold",20).coerceIn(5,100),j.optString("style").takeIf{it in QuickStyles.names}?:"Solid black",j.optString("alternate").take(80),j.optString("night").take(80),j.optInt("nightStart",22).coerceIn(0,23),j.optInt("nightEnd",7).coerceIn(0,23),j.optString("dayLook").take(40),j.optString("nightLook").take(40))
    }
}
object SmartRules{
    fun inRange(hour:Int,start:Int,end:Int)=if(start==end)false else if(start<end)hour in start until end else hour>=start||hour<end
    fun batteryColor(level:Int)=when {
        level<=20 -> "#FFFFFF"
        level<=50 -> "#DDDDDD"
        else -> "#BEBEBE"
    }
    fun profile(rule:SmartRule,hour:Int,weekday:Int):String=when{
        inRange(hour,rule.nightStart,rule.nightEnd)->rule.night
        weekday in 1..5 && inRange(hour,rule.start,rule.end)->rule.alternate
        else->""
    }
    fun wifi(c: Context): Boolean {
        val manager = c.getSystemService(android.net.ConnectivityManager::class.java) ?: return false
        return manager.getNetworkCapabilities(manager.activeNetwork)
            ?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
    }
    fun headphones(c:Context)=runCatching{
        c.getSystemService(android.media.AudioManager::class.java)?.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS)
            ?.any{it.type in setOf(android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET,android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                android.media.AudioDeviceInfo.TYPE_USB_HEADSET,android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                android.media.AudioDeviceInfo.TYPE_BLE_HEADSET)}==true
    }.getOrDefault(false)
    fun wallpaper(p:Preset,gray:Int):Preset {
        val brightness=gray.coerceIn(0,255)
        val light=brightness>=148
        val base=QuickStyles.apply(p,if(light)"Frost" else "Smoke")
        return base.copy(opacity=if(light)90-(brightness-148)/5 else 53+brightness/5,
            highlight=if(light)16 else 36-brightness/8, radius=p.radius,
            finish=base.finish.copy(contrast=true))
    }
    fun scheduledLook(rule:SmartRule,hour:Int)=if(inRange(hour,rule.start,rule.end))rule.nightLook else rule.dayLook
    fun effective(c:Context,p:Preset):Preset{
        val rule=p.smart
        val scheduled=inRange(LocalTime.now().hour,rule.start,rule.end)
        return when(rule.mode){
            "Battery colors"->AdvancedElements.battery(c)?.let{QuickStyles.color(p,batteryColor(it))}?:p
            "Dawn / dusk"->QuickStyles.apply(p,if(scheduled)"Obsidian" else "Frost")
            "Day and night"->if(scheduled)
                QuickStyles.color(QuickStyles.apply(p,"Solid black"),"#CCCCCC")
                else QuickStyles.color(QuickStyles.apply(p,"Frosted"),"#FFFFFF")
            "Wallpaper"->wallpaper(p,wallpaperGray(c))
            "Saved styles"->{
                val name=scheduledLook(rule,LocalTime.now().hour)
                val raw=c.getSharedPreferences("personal_styles_v1",0).getString(name,null)
                if(raw==null)p else runCatching{PersonalStyle.apply(raw,p)}.getOrDefault(p)
            }
            "Daily light"->BlackSeries.finish(p,listOf("Frost","Matte","Rim","OLED")[StackEngine.dayPeriod(LocalTime.now().hour)])
            "Weather finish"->when(Weather.conditionFor(c,p)){
                "Rain","Drizzle","Fog","Snow"->BlackSeries.finish(p,"Frost")
                "Thunderstorm"->BlackSeries.finish(p,"Rim")
                "Cloudy"->BlackSeries.finish(p,"Matte")
                "Clear"->BlackSeries.finish(p,"OLED")
                else->p
            }
            "Album artwork"->{
                val image=Music.art(Music.controller(c,p.kit.player))?:return p
                runCatching{
                    var total=0
                    for(y in 0..5)for(x in 0..5){
                        val rgb=image.getPixel(x*image.width/6,y*image.height/6)
                        total+=((rgb shr 16 and 255)*30+(rgb shr 8 and 255)*59+(rgb and 255)*11)/100
                    }
                    val light=total/36
                    val ink="#"+(255-light/4).toString(16).repeat(3)
                    p.copy(opacity=100-light/10,highlight=light/5,border=light/4,color=ink,
                        layers=p.layers.map{if(it.kind in listOf("Track title","Progress","Play / pause","Artist"))it.copy(color=ink) else it})
                }.getOrDefault(p)
            }
            "Time range"->if(scheduled)QuickStyles.apply(p,rule.style)else p
            "Low battery"->if((AdvancedElements.battery(c)?:101)<=rule.threshold)QuickStyles.apply(p,rule.style)else p
            "System theme"->{
                val dark=(c.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES
                QuickStyles.color(p,if(dark)"#DDDDDD" else "#FFFFFF")
            }
            in SmartRule.switches->{
                val now=java.time.LocalDateTime.now()
                val target=when(rule.mode){
                    "Home / work / night"->profile(rule,now.hour,now.dayOfWeek.value)
                    "Rain or snow" -> if (Weather.conditionFor(c,p) in listOf("Rain","Snow","Drizzle","Thunderstorm")) rule.alternate else ""
                    "Clear skies" -> if (Weather.conditionFor(c,p)=="Clear") rule.alternate else ""
                    "Wi-Fi" -> if (wifi(c)) rule.alternate else ""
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

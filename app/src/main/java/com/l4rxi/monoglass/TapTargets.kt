package com.l4rxi.monoglass

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings

/**
 * Where a tap leads when a layer has no action of its own: the clock opens alarms, the battery opens battery
 * settings and so on. Anything that still needs setting up keeps opening the editor.
 */
internal object TapTargets {
    const val ALARMS="alarms"
    const val CALENDAR="calendar"
    const val BATTERY="battery settings"
    const val STORAGE="storage settings"
    const val MUSIC="music app"
    const val USAGE="screen time"
    const val NETWORK="network settings"
    const val BLUETOOTH="Bluetooth settings"
    private val wellbeing=listOf("com.samsung.android.forest","com.google.android.apps.wellbeing")

    /** The app or page that belongs to what this layer shows. */
    fun subject(l:CanvasLayer):String?=when(l.kind){
        "Clock","Analog clock","World clock"->ALARMS
        "Date","Calendar","Agenda"->CALENDAR
        "Battery"->BATTERY
        "Album art","Track title","Artist","Music bars"->MUSIC
        "Progress"->if(l.meter.isBlank())MUSIC else null
        "Screen time"->USAGE
        "Network"->NETWORK
        "Ring"->if(l.meter.isNotBlank())null else when(l.option){"Battery"->BATTERY;"Music"->MUSIC;"Storage used"->STORAGE;else->null}
        "System info"->if(l.value in BatteryParts.extras)BATTERY else when(l.option){
            "Battery","Battery temperature","Charging status"->BATTERY
            "Storage used"->STORAGE
            "Next alarm"->ALARMS
            "Bluetooth battery"->BLUETOOTH
            else->null
        }
        else->null
    }
    fun automatic(p:Preset,l:CanvasLayer):String?=if(p.kit.home.taps && l.action=="None")subject(l) else null

    /** Text and decoration support the main content, so they never decide what the rest of the card does. */
    private val supporting=setOf("Text","Icon","Shape","Progress")
    /** What a tap beside the layers opens: the subject of the largest one, or nothing for photos, lists and controls. */
    fun main(p:Preset):String?{
        if(!p.kit.home.taps)return null
        val lead=p.layers.filter{!it.hidden && it.kind !in supporting}.maxByOrNull{it.width*it.height}?:return null
        return automatic(p,lead)
    }
    fun classic(p:Preset):String?=if(!p.kit.home.taps)null else when(p.type){"Clock"->ALARMS;"Battery"->BATTERY;"Music"->MUSIC;else->null}

    private fun Intent.usable(c:Context)=takeIf{it.resolveActivity(c.packageManager)!=null}
    fun calendar(c:Context):Intent?=Intent.makeMainSelectorActivity(Intent.ACTION_MAIN,Intent.CATEGORY_APP_CALENDAR).usable(c)
        ?:Intent(Intent.ACTION_VIEW,CalendarContract.CONTENT_URI.buildUpon().appendPath("time").build()).usable(c)
    fun alarms(c:Context):Intent?=Intent(AlarmClock.ACTION_SHOW_ALARMS).usable(c)

    /** Screen time has no public address. Digital Wellbeing lists its page for the phone's own Settings app. */
    private fun screenTime(c:Context):Intent?{
        val pm=c.packageManager
        for(pkg in wellbeing){
            pm.getLaunchIntentForPackage(pkg)?.let{return it}
            for(action in listOf("com.android.settings.action.IA_SETTINGS","com.android.settings.action.EXTRA_SETTINGS")){
                val page=runCatching{pm.queryIntentActivities(Intent(action).setPackage(pkg),0)}.getOrDefault(emptyList())
                    .firstOrNull{it.activityInfo.exported && it.activityInfo.permission==null}?.activityInfo?:continue
                return Intent(Intent.ACTION_MAIN).setClassName(page.packageName,page.name)
            }
        }
        return Intent(Settings.ACTION_SETTINGS).usable(c)
    }

    /** Null when there is nothing suitable to open, or a permission is still missing. */
    fun intent(c:Context,target:String,player:String="Auto"):Intent?=when(target){
        ALARMS->alarms(c)
        CALENDAR->calendar(c)
        BATTERY->Intent(Intent.ACTION_POWER_USAGE_SUMMARY).usable(c)?:Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS).usable(c)
        STORAGE->Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).usable(c)
        NETWORK->Intent(Settings.ACTION_WIFI_SETTINGS).usable(c)
        BLUETOOTH->Intent(Settings.ACTION_BLUETOOTH_SETTINGS).usable(c)
        USAGE->if(UtilityElements.hasUsage(c))screenTime(c) else null
        MUSIC->if(!Music.allowed(c))null else {
            val packages=listOfNotNull(Music.controller(c,player)?.packageName,
                when(player){"Plexamp"->"tv.plex.labs.plexamp";"Spotify"->"com.spotify.music";else->null},
                c.getSharedPreferences("player",0).getString("package","")?.takeIf{it.isNotBlank()})
            packages.firstNotNullOfOrNull{c.packageManager.getLaunchIntentForPackage(it)}
        }
        else->null
    }
    fun pending(c:Context,id:Int,target:String,player:String="Auto"):PendingIntent?=
        runCatching{intent(c,target,player)}.getOrNull()?.let{
            PendingIntent.getActivity(c,"$id/tap/$target".hashCode(),it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }
    fun calendarAllowed(c:Context)=c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR)==PackageManager.PERMISSION_GRANTED
    /** Events cannot show without permission, so a tap has to lead to where it is granted. */
    fun needsCalendar(l:CanvasLayer)=l.kind=="Agenda" || l.kind=="Calendar" && l.option=="Week agenda"

    /** One line for the editor, such as "Tap opens alarms and calendar". */
    fun summary(p:Preset):String?{
        val targets=(if(p.type=="Custom")p.layers.filterNot{it.hidden}.mapNotNull{l->subject(l).takeIf{l.action=="None"}}
            else listOfNotNull(classic(p.copy(kit=p.kit.copy(home=p.kit.home.copy(taps=true)))))).distinct()
        return if(targets.isEmpty())null else targets.joinToString(" and ")
    }
}

package com.l4rxi.monoglass

import android.content.*
import android.media.*
import android.os.*
import androidx.work.*
import java.util.concurrent.TimeUnit

// Listen only while Android keeps this process alive. Periodic widget updates also
// evaluate the rule after a process restart or a missed device event.
internal object DeviceChanges {
    private var installed=false
    @Synchronized fun install(c:Context){
        if(installed)return
        installed=true
        val handler=Handler(Looper.getMainLooper())
        if(Build.VERSION.SDK_INT>=27)runCatching{
            val manager=android.app.WallpaperManager.getInstance(c)
            val redraw=Runnable{
                val store=Store(c)
                for(id in GlassWidget.ids(c)){
                    val root=store.widget(id)?:continue
                    val p=StackEngine.resolve(c,id,root).design
                    if(p.smart.mode=="Wallpaper" || p.finish.contrast)
                        runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Wallpaper refresh failed",it)}
                }
            }
            manager.addOnColorsChangedListener({_,which->
                if(which and android.app.WallpaperManager.FLAG_SYSTEM != 0){
                    handler.removeCallbacks(redraw)
                    handler.postDelayed(redraw,650)
                }
            },handler)
        }
        val update=Runnable{
            val store=Store(c)
            GlassWidget.ids(c).forEach{id->
                val p=store.widget(id)?:return@forEach
                val triggers = setOf("Charging","Headphones","Wi-Fi")
                if(p.smart.mode in triggers || p.kit.pages.isNotEmpty() || p.hasCapsule()){
                    val page=StackEngine.resolve(c,id,p).design
                    if(page.smart.mode in triggers || page.hasCapsule()) Weather.refreshOne(c,id)
                    else if(p.kit.mode in listOf("Charging","Adaptive","Low battery"))
                        runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Stack refresh failed",it)}
                }
            }
        }
        fun queue(){handler.removeCallbacks(update);handler.postDelayed(update,600)}
        runCatching {
            val manager = c.getSystemService(android.net.ConnectivityManager::class.java)
            var wifi = SmartRules.wifi(c)
            manager?.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                private fun changed(next: Boolean) {
                    if (wifi != next) {
                        wifi = next
                        queue()
                    }
                }
                override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) {
                    changed(caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI))
                }
                override fun onLost(network: android.net.Network) = changed(false)
            })
        }
        runCatching{
            c.getSystemService(AudioManager::class.java)?.registerAudioDeviceCallback(object:AudioDeviceCallback(){
                override fun onAudioDevicesAdded(added:Array<out AudioDeviceInfo>){queue()}
                override fun onAudioDevicesRemoved(removed:Array<out AudioDeviceInfo>){queue()}
            },handler)
        }
        runCatching{
            var level=-1
            var status=-1
            val battery=Runnable{
                LiveSources.render(c,"Battery",LiveSources::battery)
                LiveSources.arm(c)
            }
            val receiver=object:BroadcastReceiver(){
                override fun onReceive(context:Context,intent:Intent){
                    if(intent.action==Intent.ACTION_BATTERY_CHANGED){
                        val next=intent.getIntExtra(BatteryManager.EXTRA_LEVEL,-1)*100 /
                            intent.getIntExtra(BatteryManager.EXTRA_SCALE,100).coerceAtLeast(1)
                        val previous=level
                        level=next
                        // The first broadcast only reports the current state. Voltage and temperature also land here.
                        val charge=intent.getIntExtra(BatteryManager.EXTRA_STATUS,-1)
                        val plugged=status!=-1 && charge!=status
                        status=charge
                        if(plugged || previous>=0 && previous!=next && (!savingPower(c) || next%5==0)){
                            handler.removeCallbacks(battery)
                            handler.postDelayed(battery,600)
                        }
                        if(previous>=0 && (next<=20)!=(previous<=20))LiveMotion.refresh(c)
                        if(previous!=next && previous>=0 && minOf(next,previous)<=50){
                            val store=Store(c)
                            GlassWidget.ids(c).forEach{id->
                                val p=store.widget(id)?:return@forEach
                                val limit=p.kit.home.threshold
                                if(p.kit.mode in listOf("Adaptive","Low battery") && p.kit.pages.isNotEmpty() &&
                                    (next<=limit)!=(previous<=limit)){
                                    runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Battery stack update failed",it)}
                                }
                            }
                        }
                    }else if(intent.action==Intent.ACTION_USER_PRESENT){
                        val now=System.currentTimeMillis()
                        val store=Store(c)
                        for(id in GlassWidget.ids(c)){
                            val p=store.widget(id)?:continue
                            if(WidgetHealth.periodic(p) && !WidgetHealth.defer(c,id,p,now) && now-WidgetHealth.last(c,id) !in 0L..(if(savingPower(c))900000L else 120000L))
                                runCatching{GlassWidget.render(c,id)}.onFailure{StudioDiagnostics.record(c,"Unlock refresh failed",it)}
                        }
                    }else {queue();LiveMotion.refresh(c)}
                }
            }
            val filter=IntentFilter(BatteryManager.ACTION_CHARGING).apply{
                addAction(BatteryManager.ACTION_DISCHARGING)
                addAction(Intent.ACTION_BATTERY_CHANGED)
                addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
                addAction(Intent.ACTION_BATTERY_LOW)
                addAction(Intent.ACTION_BATTERY_OKAY)
                addAction(Intent.ACTION_USER_PRESENT)
            }
            if(Build.VERSION.SDK_INT>=33)c.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED)
            else c.registerReceiver(receiver,filter)
        }
    }
}

class WidgetRecovery:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent){
        if(intent.action in listOf(DayTurn.ACTION,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,Intent.ACTION_LOCALE_CHANGED)){
            GlassWidget.renderAll(context.applicationContext)
            return
        }
        if(intent.action !in listOf(Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED))return
        val c=context.applicationContext
        if(GlassWidget.ids(c).isEmpty() && QuietWidget.ids(c).isEmpty())return
        Weather.schedule(c)
        WorkManager.getInstance(c).enqueueUniqueWork("restore-widgets",ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<RestoreWidgets>().build())
    }
}

class RestoreWidgets(c:Context,params:WorkerParameters):Worker(c,params){
    companion object{
        fun retryResize(c:Context,id:Int){
            val request=OneTimeWorkRequestBuilder<RestoreWidgets>()
                .setInputData(workDataOf("resize" to id))
                .setInitialDelay(2,TimeUnit.SECONDS).build()
            WorkManager.getInstance(c).enqueueUniqueWork("resize-retry-$id",ExistingWorkPolicy.KEEP,request)
        }
    }
    override fun doWork():Result{
        val c=applicationContext
        val store=Store(c)
        var failed=false
        val target=inputData.getInt("resize",-1)
        if(target<0){
            val manager=android.appwidget.AppWidgetManager.getInstance(c)
            for(id in QuietWidget.ids(c)){
                runCatching{QuietWidget.update(c,manager,id)}.onFailure{
                    failed=true
                    StudioDiagnostics.record(c,"Quiet widget recovery failed",it)
                }
            }
        }
        for(id in GlassWidget.ids(c)){
            if(target>=0 && id!=target)continue
            if(store.widget(id)==null)continue
            runCatching{GlassWidget.render(c,id)}.onFailure{
                failed=true
                StudioDiagnostics.record(c,"Widget recovery failed",it)
            }
        }
        return if(failed && runAttemptCount<2)Result.retry() else Result.success()
    }
}

class PreviewExpiry(c:Context,params:WorkerParameters):Worker(c,params){
    override fun doWork():Result{
        val id=inputData.getInt("widget",-1)
        val c=applicationContext
        if(id in GlassWidget.ids(c) && Store(c).widget(id)!=null){
            runCatching{GlassWidget.render(c,id)}.onFailure{return Result.retry()}
        }
        return Result.success()
    }
    companion object{
        fun schedule(c:Context,id:Int){
            val request=OneTimeWorkRequestBuilder<PreviewExpiry>().setInitialDelay(2,TimeUnit.MINUTES)
                .setInputData(workDataOf("widget" to id)).build()
            WorkManager.getInstance(c).enqueueUniqueWork("preview-$id",ExistingWorkPolicy.REPLACE,request)
        }
    }
}

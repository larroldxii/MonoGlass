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
        val update=Runnable{
            val store=Store(c)
            GlassWidget.ids(c).forEach{id->
                val p=store.widget(id)?:return@forEach
                if(p.smart.mode in listOf("Charging","Headphones") || p.kit.pages.isNotEmpty()){
                    val mode=StackEngine.resolve(c,id,p).design.smart.mode
                    if(mode=="Charging" || mode=="Headphones")Weather.refreshOne(c,id)
                }
            }
        }
        fun queue(){handler.removeCallbacks(update);handler.postDelayed(update,600)}
        runCatching{
            c.getSystemService(AudioManager::class.java)?.registerAudioDeviceCallback(object:AudioDeviceCallback(){
                override fun onAudioDevicesAdded(added:Array<out AudioDeviceInfo>){queue()}
                override fun onAudioDevicesRemoved(removed:Array<out AudioDeviceInfo>){queue()}
            },handler)
        }
        runCatching{
            val receiver=object:BroadcastReceiver(){
                override fun onReceive(context:Context,intent:Intent){queue()}
            }
            val filter=IntentFilter(BatteryManager.ACTION_CHARGING).apply{addAction(BatteryManager.ACTION_DISCHARGING)}
            if(Build.VERSION.SDK_INT>=33)c.registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED)
            else c.registerReceiver(receiver,filter)
        }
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

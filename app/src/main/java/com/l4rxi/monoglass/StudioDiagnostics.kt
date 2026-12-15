package com.l4rxi.monoglass

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Local, opt-in-to-share diagnostics. Never record tokens, URLs, preset contents or stack messages.
object StudioDiagnostics {
    private val installed=java.util.concurrent.atomic.AtomicBoolean(false)
    private fun prefs(c:Context)=c.getSharedPreferences("studio_diagnostics",Context.MODE_PRIVATE)
    @Synchronized fun record(c:Context,event:String,error:Throwable?=null){
        val stamp=SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(Date())
        val line=stamp+" · "+event.take(100)+(error?.let{" · "+it.javaClass.simpleName}?:"")
        val p=prefs(c);val old=p.getString("events","").orEmpty().lineSequence().filter{it.isNotBlank()}.toList()
        p.edit().putString("events",(old+line).takeLast(60).joinToString("\n")).apply()
        Log.d("MonoGlass",line)
    }
    fun report(c:Context):String {
        val m=android.appwidget.AppWidgetManager.getInstance(c)
        val version=runCatching{c.packageManager.getPackageInfo(c.packageName,0).versionName}.getOrNull()
        return "MonoGlass "+version+"\nAndroid API "+Build.VERSION.SDK_INT+"\nInstalled widgets: "+GlassWidget.ids(c).size+"\nDirect pin supported: "+m.isRequestPinAppWidgetSupported+"\nBattery saver: "+(c.getSystemService(PowerManager::class.java)?.isPowerSaveMode==true)+"\n\n"+prefs(c).getString("events","No local events yet.").orEmpty()
    }
    fun clear(c:Context){prefs(c).edit().clear().apply()}
    fun install(c:Context){
        if(!installed.compareAndSet(false,true))return
        val app=c.applicationContext;val previous=Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler{thread,error->
            runCatching{record(app,"Uncaught application error",error)}
            previous?.uncaughtException(thread,error)?:android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}

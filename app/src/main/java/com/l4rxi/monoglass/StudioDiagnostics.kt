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
        val cfg=c.resources.configuration
        val sizes=GlassWidget.ids(c).mapIndexed{index,id->
            runCatching{
                val options=m.getAppWidgetOptions(id)
                val w=options.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
                val h=options.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
                val p=Store(c).widget(id)
                val reported=if(Build.VERSION.SDK_INT>=31)options.getParcelableArrayList<android.util.SizeF>(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty() else emptyList()
                val selected=FoldOptions.sizes(reported,p?.wideAt?:0)
                val last=WidgetHealth.last(c,id)
                "Widget "+(index+1)+" · "+(p?.type?:"unbound")+" · "+w+"×"+h+" dp · threshold "+(p?.wideAt?:0)+" · layouts "+selected.joinToString()+" · last send "+if(last==0L)"unknown" else ((System.currentTimeMillis()-last).coerceAtLeast(0L)/60000).toString()+" min ago"
            }.getOrDefault("Widget "+(index+1)+" · details unavailable")
        }.joinToString("\n")
        return "MonoGlass "+version+"\nWindow "+cfg.screenWidthDp+"×"+cfg.screenHeightDp+" dp · font "+cfg.fontScale+" · "+cfg.densityDpi+" dpi\n"+sizes+"\nAndroid API "+Build.VERSION.SDK_INT+"\nInstalled widgets: "+GlassWidget.ids(c).size+"\nDirect pin supported: "+m.isRequestPinAppWidgetSupported+"\nBattery saver: "+(c.getSystemService(PowerManager::class.java)?.isPowerSaveMode==true)+"\n\n"+prefs(c).getString("events","No local events yet.").orEmpty()
    }
    fun clear(c:Context){prefs(c).edit().clear().apply()}
    fun trimImages(){
        StudioThumbnails.clearCache()
        PhotoSoftener.clearCache()
        CanvasArt.clearCache()
        WidgetImages.clearCache()
    }
    fun install(c:Context){
        if(!installed.compareAndSet(false,true))return
        DeviceChanges.install(c.applicationContext)
        val app=c.applicationContext;val previous=Thread.getDefaultUncaughtExceptionHandler()
        app.registerComponentCallbacks(object:android.content.ComponentCallbacks2{
            override fun onConfigurationChanged(newConfig:android.content.res.Configuration){}
            override fun onLowMemory(){trimImages()}
            override fun onTrimMemory(level:Int){
                if(level>=android.content.ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN)trimImages()
            }
        })
        Thread.setDefaultUncaughtExceptionHandler{thread,error->
            runCatching{record(app,"Uncaught application error",error)}
            previous?.uncaughtException(thread,error)?:android.os.Process.killProcess(android.os.Process.myPid())
        }
    }
}

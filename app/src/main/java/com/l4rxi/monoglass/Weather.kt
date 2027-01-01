package com.l4rxi.monoglass

import android.content.Context
import androidx.work.*
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.Locale

object Weather {
    private val executor=Executors.newSingleThreadExecutor()
    private fun prefs(c:Context)=c.getSharedPreferences("weather",Context.MODE_PRIVATE)
    private fun coordinates(lat:String,lon:String):Pair<Double,Double>? {
        val a=lat.trim().toDoubleOrNull()?:return null;val b=lon.trim().toDoubleOrNull()?:return null
        return if(a in -90.0..90.0&&b in -180.0..180.0)a to b else null
    }
    private fun key(lat:Double,lon:Double)=String.format(Locale.ROOT,"%.4f,%.4f",lat,lon)
    private fun data(c:Context,lat:String,lon:String):JSONObject?=coordinates(lat,lon)?.let{(a,b)->prefs(c).getString(key(a,b),null)?.let{runCatching{JSONObject(it)}.getOrNull()}}
    /** False until a classic Weather widget has usable coordinates. */
    fun located(p:Preset)=coordinates(p.title,p.subtitle)!=null
    fun cached(c:Context,p:Preset):Pair<String,String>?=data(c,p.title,p.subtitle)?.let{
        val age=WeatherAge.label(it.optLong("updated"),System.currentTimeMillis())
        WeatherReading.text(it,"Temperature",Units.current(c),HourStyle.is24(c)) to
            WeatherReading.text(it,"Summary",Units.current(c),HourStyle.is24(c))+if(age==null)"" else " · $age"
    }
    fun field(c:Context,l:CanvasLayer):String {
        val data=data(c,l.latitude,l.longitude)?:return if(coordinates(l.latitude,l.longitude)==null)"Set location" else "—"
        return WeatherReading.text(data,l.option,Units.current(c),HourStyle.is24(c))
    }
    /** How old the reading is, once it is too old to pass for the current weather. */
    fun age(c:Context,l:CanvasLayer):String?=data(c,l.latitude,l.longitude)?.let{
        WeatherAge.label(it.optLong("updated"),System.currentTimeMillis())
    }
    internal fun daylight(ctx:Context,l:CanvasLayer,sample:Boolean):SolarWindow {
        if(sample)return SolarWindow("06:42","18:26",java.time.LocalTime.of(10,8),"Full moon")
        val reading=data(ctx,l.latitude,l.longitude)
        val now=java.time.ZonedDateTime.now(UtilityElements.zone(reading?.optString("zone").orEmpty()))
        val current=reading?.takeIf{it.optString("date")==now.toLocalDate().toString()}
        return SolarWindow(current?.optString("Sunrise","—")?:"—",current?.optString("Sunset","—")?:"—",
            now.toLocalTime(),AdvancedElements.moonPhase(System.currentTimeMillis()))
    }

    internal fun curve(c:Context,l:CanvasLayer,sample:Boolean):List<ForecastPoint>{
        val units=Units.current(c)
        val full=HourStyle.is24(c)
        if(sample)return listOf(20.0,20.6,21.7,22.2,21.1,20.0).mapIndexed { i,temp ->
            ForecastPoint.of("${10+i}:00",units.temp(temp),listOf(2,0,0,2,3,61)[i],full)
        }
        return data(c,l.latitude,l.longitude)?.let{WeatherReading.hours(it,units,full)}.orEmpty()
    }
    /** The forecast behind the sized weather charts, or null before the first download. */
    internal fun outlook(c:Context,l:CanvasLayer,sample:Boolean):Outlook?{
        val units=Units.current(c)
        val full=HourStyle.is24(c)
        if(sample){
            val hours=curve(c,l,true).mapIndexed{i,p->Outlook.Hour(if(i==0)"Now" else p.short.trimEnd('a','p'),LumenArt.sky(p.code.takeIf{i>0}?:0),p.degrees)}
            val today=java.time.LocalDate.now()
            val days=listOf(Triple(0,14.4,22.2),Triple(2,12.8,20.6),Triple(61,11.1,17.2),Triple(61,10.0,16.1),Triple(3,11.7,18.9),Triple(0,13.3,21.7),Triple(0,13.9,22.8))
                .mapIndexed{i,(code,low,high)->Outlook.Day(WeatherReading.day(today.plusDays(i.toLong()),today),LumenArt.sky(code),units.temp(low),units.temp(high))}
            return Outlook(units.temp(20.0),"Clear",hours,days)
        }
        return data(c,l.latitude,l.longitude)?.let{
            WeatherReading.outlook(it,units,full,java.time.ZonedDateTime.now(UtilityElements.zone(it.optString("zone"))).toLocalDateTime())
        }
    }
    private fun condition(code:Int)=when(code){0->"Clear";1,2,3->"Cloudy";45,48->"Fog";51,53,55,56,57->"Drizzle";61,63,65,66,67,80,81,82->"Rain";71,73,75,77,85,86->"Snow";95,96,99->"Thunderstorm";else->"Weather"}
    private fun fetch(c:Context,lat:String,lon:String,force:Boolean=false):Boolean {
        val (a,b)=coordinates(lat,lon)?:return false
        val old=data(c,lat,lon);if(!force&&old!=null&&old.has("celsius")&&System.currentTimeMillis()-old.optLong("updated") in 0L until 25*60000L)return true
        val conn=URL("https://api.open-meteo.com/v1/forecast?latitude=$a&longitude=$b&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset,weather_code&hourly=temperature_2m,weather_code&timezone=auto&forecast_days=7").openConnection() as HttpURLConnection
        conn.connectTimeout=6000;conn.readTimeout=6000
        try{
            val root=JSONObject(conn.inputStream.bufferedReader().use{it.readText()});val j=root.getJSONObject("current")
            val payload=WeatherReading.pack(root,condition(j.getInt("weather_code")),System.currentTimeMillis())
            prefs(c).edit().putString(key(a,b),payload.toString()).apply()
            return true
        }finally{conn.disconnect()}
    }
    /** Redraws every widget after a display setting changes. */
    fun redraw(c:Context){
        StudioThumbnails.clearCache()
        val app=c.applicationContext
        executor.execute{GlassWidget.renderAll(app)}
    }
    fun request(c:Context,l:CanvasLayer,done:(Boolean)->Unit){val app=c.applicationContext;executor.execute{val ok=runCatching{fetch(app,l.latitude,l.longitude,true)}.getOrDefault(false);android.os.Handler(android.os.Looper.getMainLooper()).post{done(ok)}}}
    fun refreshAll(c:Context,done:(()->Unit)?=null){
        try{val wm=WorkManager.getInstance(c);wm.enqueueUniqueWork("monoglass-refresh-now",ExistingWorkPolicy.KEEP,OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build());schedule(c)}finally{done?.invoke()}
    }
    fun schedule(c:Context){
        DeviceChanges.install(c.applicationContext)
        LiveSources.arm(c)
        val wm=WorkManager.getInstance(c)
        val store=Store(c)
        if(GlassWidget.ids(c).none{id->store.widget(id)?.let{WidgetHealth.periodic(it)}==true}){wm.cancelUniqueWork("monoglass-periodic");return}
        wm.enqueueUniquePeriodicWork("monoglass-periodic",ExistingPeriodicWorkPolicy.UPDATE,PeriodicWorkRequestBuilder<WidgetRefreshWorker>(if(manualSaver(c))60L else 15L,TimeUnit.MINUTES)
            .setInputData(workDataOf("periodic" to true)).build())
    }
    fun locations(p:Preset):Set<Pair<String,String>> = when(p.type){
        "Weather" -> setOf(p.title to p.subtitle)
        "Custom" -> p.layers.filter{!it.hidden && it.kind=="Weather" && (it.option!="Live capsule" || it.latitude.isNotBlank() || it.longitude.isNotBlank())}.map{it.latitude to it.longitude}.toSet()
        else -> emptySet()
    }
    fun conditionFor(c: Context, p: Preset): String? {
        val (lat,lon) = locations(p).firstOrNull() ?: return null
        return data(c,lat,lon)?.optString("condition")
    }
    fun oldest(c:Context,p:Preset):Long? = locations(p).minOfOrNull{(a,b)->data(c,a,b)?.optLong("updated") ?: 0L}
    fun invalidLocation(p:Preset)=locations(p).any{(a,b)->coordinates(a,b)==null}

    fun refreshOne(c:Context,id:Int,manual:Boolean=false){
        val request=OneTimeWorkRequestBuilder<WidgetRefreshWorker>()
            .setInputData(workDataOf("widget" to id,"manual" to manual)).build()
        WorkManager.getInstance(c).enqueueUniqueWork("widget-$id-$manual",ExistingWorkPolicy.KEEP,request)
    }

    fun update(c:Context,target:Int=0,manual:Boolean=false,periodic:Boolean=false):Boolean{
        val store=Store(c)
        var accessoryChecked=false
        val entities=mutableMapOf<String,Boolean>()
        val outcomes=mutableMapOf<Pair<String,String>,Boolean>()
        var ok=true
        for(id in GlassWidget.ids(c)){
            if(target!=0 && id!=target)continue
            val original=store.widget(id) ?: continue
            if(periodic && !manual && (!WidgetHealth.periodic(original) || WidgetHealth.defer(c,id,original,System.currentTimeMillis())))continue
            runCatching {
                val page=StackEngine.resolve(c,id,original).design
                val p=SmartRules.effective(c,page)
                if (!accessoryChecked && p.layers.any { !it.hidden && it.option=="Bluetooth battery" }) {
                    accessoryChecked=true
                    AccessoryBattery.refresh(c)
                }
                if(HomeAssistant.configured(c)){
                    for(layer in p.layers.filter{HomeAssistant.readable(it)}){
                        val read=entities.getOrPut(layer.value){entities.size<24 && HomeAssistant.refresh(c,layer,manual)}
                        if(!read)ok=false
                    }
                }
                val places=locations(p)+locations(page)
                val fresh=places.map { location ->
                    outcomes.getOrPut(location){
                        outcomes.size<24 && runCatching{fetch(c,location.first,location.second,manual)}.getOrDefault(false)
                    }
                }.all{it}
                if(store.widget(id)!=original || id !in GlassWidget.ids(c))return@runCatching
                WidgetHealth.weather(c,id,fresh)
                if(!fresh)ok=false
                GlassWidget.render(c,id)
            }.onFailure{
                ok=false
                WidgetHealth.rendered(c,id,false)
                StudioDiagnostics.record(c,"Widget refresh failed",it)
            }
        }
        return ok
    }
}

class WidgetRefreshWorker(context:Context,params:WorkerParameters):Worker(context,params){
    override fun doWork():Result {
        val id=inputData.getInt("widget",0)
        val manual=inputData.getBoolean("manual",false)
        val ok=Weather.update(applicationContext,id,manual,inputData.getBoolean("periodic",false))
        LiveSources.arm(applicationContext)
        return if(ok)Result.success() else Result.failure()
    }
}

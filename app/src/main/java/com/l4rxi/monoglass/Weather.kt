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
    fun cached(c:Context,p:Preset):Pair<String,String>?=data(c,p.title,p.subtitle)?.let{it.optString("temp","—") to it.optString("description","Weather")}
    fun field(c:Context,l:CanvasLayer):String {
        val data=data(c,l.latitude,l.longitude)?:return if(coordinates(l.latitude,l.longitude)==null)"Set location" else "—"
        if (l.option in listOf("Hourly","Seven days","Sunrise","Sunset")) return data.optString(l.option,"Refresh forecast")
        val field=when(l.option){"Feels like"->"feels";"Condition"->"condition";"Humidity"->"humidity";"Wind"->"wind";"Today high / low"->"highlow";"Rain chance"->"rain";else->"temp"}
        return data.optString(field,"—")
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
        if(sample)return listOf(68,69,71,72,70,68).mapIndexed { i,temp ->
            ForecastPoint("${10+i}:00",temp,listOf(2,0,0,2,3,61)[i])
        }
        val points=data(c,l.latitude,l.longitude)?.optJSONArray("curve")?:return emptyList()
        return (0 until minOf(6,points.length())).mapNotNull { i->
            val point=points.optJSONObject(i)?:return@mapNotNull null
            ForecastPoint(point.optString("time"),point.optInt("degrees"),point.optInt("code",3))
        }
    }
    private fun condition(code:Int)=when(code){0->"Clear";1,2,3->"Cloudy";45,48->"Fog";51,53,55,56,57->"Drizzle";61,63,65,66,67,80,81,82->"Rain";71,73,75,77,85,86->"Snow";95,96,99->"Thunderstorm";else->"Weather"}
    private fun fetch(c:Context,lat:String,lon:String,force:Boolean=false):Boolean {
        val (a,b)=coordinates(lat,lon)?:return false
        val old=data(c,lat,lon);if(!force&&old!=null&&old.has("Sunrise")&&System.currentTimeMillis()-old.optLong("updated") in 0L until 25*60000L)return true
        val conn=URL("https://api.open-meteo.com/v1/forecast?latitude=$a&longitude=$b&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset&hourly=temperature_2m,weather_code&timezone=auto&forecast_days=7&temperature_unit=fahrenheit&wind_speed_unit=mph").openConnection() as HttpURLConnection
        conn.connectTimeout=6000;conn.readTimeout=6000
        try{
            val root=JSONObject(conn.inputStream.bufferedReader().use{it.readText()});val j=root.getJSONObject("current");val daily=root.getJSONObject("daily")
            fun deg(n:Double)="${n.toInt()}°F"
            val con=condition(j.getInt("weather_code"));val humidity="${j.getInt("relative_humidity_2m")}%"
            val payload=JSONObject().put("zone",root.optString("timezone")).put("date",j.getString("time").take(10)).put("updated",System.currentTimeMillis()).put("temp",deg(j.getDouble("temperature_2m"))).put("feels",deg(j.getDouble("apparent_temperature"))).put("condition",con).put("humidity",humidity).put("wind","${j.getDouble("wind_speed_10m").toInt()} mph").put("highlow",deg(daily.getJSONArray("temperature_2m_max").getDouble(0))+" / "+deg(daily.getJSONArray("temperature_2m_min").getDouble(0))).put("rain","${daily.getJSONArray("precipitation_probability_max").optInt(0,-1).let{if(it<0)"—" else "$it%"}}").put("description","$con · Humidity $humidity")
            for (event in listOf("Sunrise","Sunset")) {
                val stamp = daily.optJSONArray(event.lowercase())?.optString(0).orEmpty()
                payload.put(event,stamp.substringAfter('T',"—"))
            }
            val hourly = root.getJSONObject("hourly")
            val times = hourly.getJSONArray("time")
            val start = (0 until times.length()).firstOrNull { times.getString(it) >= j.getString("time") }
            if(start!=null){
                val points=org.json.JSONArray()
                val codes=hourly.optJSONArray("weather_code")
                for(i in start until minOf(start+6,times.length())){
                    val temperature=hourly.getJSONArray("temperature_2m").optDouble(i)
                    if(!temperature.isFinite())continue
                    points.put(JSONObject().put("time",times.getString(i).takeLast(5))
                        .put("degrees",temperature.toInt()).put("code",codes?.optInt(i,3)?:3))
                }
                payload.put("curve",points)
            }
            if (start != null) payload.put("Hourly", (start until minOf(start+6,times.length())).joinToString("\n") {
                times.getString(it).takeLast(5) + "   " + deg(hourly.getJSONArray("temperature_2m").getDouble(it))
            })
            payload.put("Seven days", (0 until minOf(7,daily.getJSONArray("time").length())).joinToString("\n") {
                val day = java.time.LocalDate.parse(daily.getJSONArray("time").getString(it))
                day.format(java.time.format.DateTimeFormatter.ofPattern("EEE")) + "   " +
                    deg(daily.getJSONArray("temperature_2m_max").getDouble(it)) + " / " +
                    deg(daily.getJSONArray("temperature_2m_min").getDouble(it))
            })
            prefs(c).edit().putString(key(a,b),payload.toString()).apply();return true
        }finally{conn.disconnect()}
    }
    fun request(c:Context,l:CanvasLayer,done:(Boolean)->Unit){val app=c.applicationContext;executor.execute{val ok=runCatching{fetch(app,l.latitude,l.longitude,true)}.getOrDefault(false);android.os.Handler(android.os.Looper.getMainLooper()).post{done(ok)}}}
    fun refreshAll(c:Context,done:(()->Unit)?=null){
        try{val wm=WorkManager.getInstance(c);wm.enqueueUniqueWork("monoglass-refresh-now",ExistingWorkPolicy.KEEP,OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build());schedule(c)}finally{done?.invoke()}
    }
    fun schedule(c:Context){
        DeviceChanges.install(c.applicationContext)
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
        return if(ok)Result.success() else Result.failure()
    }
}

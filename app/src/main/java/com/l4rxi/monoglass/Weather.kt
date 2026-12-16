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
        val field=when(l.option){"Feels like"->"feels";"Condition"->"condition";"Humidity"->"humidity";"Wind"->"wind";"Today high / low"->"highlow";"Rain chance"->"rain";else->"temp"}
        return data.optString(field,"—")
    }
    private fun condition(code:Int)=when(code){0->"Clear";1,2,3->"Cloudy";45,48->"Fog";51,53,55,56,57->"Drizzle";61,63,65,66,67,80,81,82->"Rain";71,73,75,77,85,86->"Snow";95,96,99->"Thunderstorm";else->"Weather"}
    private fun fetch(c:Context,lat:String,lon:String,force:Boolean=false):Boolean {
        val (a,b)=coordinates(lat,lon)?:return false
        val old=data(c,lat,lon);if(!force&&old!=null&&System.currentTimeMillis()-old.optLong("updated")<25*60000L)return true
        val conn=URL("https://api.open-meteo.com/v1/forecast?latitude=$a&longitude=$b&current=temperature_2m,apparent_temperature,relative_humidity_2m,weather_code,wind_speed_10m&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1&temperature_unit=fahrenheit&wind_speed_unit=mph").openConnection() as HttpURLConnection
        conn.connectTimeout=6000;conn.readTimeout=6000
        try{
            val root=JSONObject(conn.inputStream.bufferedReader().use{it.readText()});val j=root.getJSONObject("current");val daily=root.getJSONObject("daily")
            fun deg(n:Double)="${n.toInt()}°F"
            val con=condition(j.getInt("weather_code"));val humidity="${j.getInt("relative_humidity_2m")}%"
            val payload=JSONObject().put("updated",System.currentTimeMillis()).put("temp",deg(j.getDouble("temperature_2m"))).put("feels",deg(j.getDouble("apparent_temperature"))).put("condition",con).put("humidity",humidity).put("wind","${j.getDouble("wind_speed_10m").toInt()} mph").put("highlow",deg(daily.getJSONArray("temperature_2m_max").getDouble(0))+" / "+deg(daily.getJSONArray("temperature_2m_min").getDouble(0))).put("rain","${daily.getJSONArray("precipitation_probability_max").optInt(0,-1).let{if(it<0)"—" else "$it%"}}").put("description","$con · Humidity $humidity")
            prefs(c).edit().putString(key(a,b),payload.toString()).apply();return true
        }finally{conn.disconnect()}
    }
    fun request(c:Context,l:CanvasLayer,done:(Boolean)->Unit){val app=c.applicationContext;executor.execute{val ok=runCatching{fetch(app,l.latitude,l.longitude,true)}.getOrDefault(false);android.os.Handler(android.os.Looper.getMainLooper()).post{done(ok)}}}
    fun refreshAll(c:Context,done:(()->Unit)?=null){
        try{val wm=WorkManager.getInstance(c);wm.enqueueUniqueWork("monoglass-refresh-now",ExistingWorkPolicy.APPEND_OR_REPLACE,OneTimeWorkRequestBuilder<WidgetRefreshWorker>().build());schedule(c)}finally{done?.invoke()}
    }
    fun schedule(c:Context){
        val wm=WorkManager.getInstance(c)
        if(GlassWidget.ids(c).isEmpty()){wm.cancelUniqueWork("monoglass-periodic");return}
        wm.enqueueUniquePeriodicWork("monoglass-periodic",ExistingPeriodicWorkPolicy.KEEP,PeriodicWorkRequestBuilder<WidgetRefreshWorker>(15,TimeUnit.MINUTES).build())
    }
    fun update(c:Context){
        val store=Store(c);val ids=GlassWidget.ids(c);val locations=mutableSetOf<Pair<String,String>>()
        ids.forEach{id->store.widget(id)?.let{SmartRules.effective(c,it)}?.let{p->if(p.type=="Weather")locations.add(p.title to p.subtitle);if(p.type=="Custom")p.layers.filter{it.kind=="Weather"&&!it.hidden}.forEach{locations.add(it.latitude to it.longitude)}}}
        locations.take(24).forEach{(lat,lon)->runCatching{fetch(c,lat,lon)}}
        ids.forEach{runCatching{GlassWidget.render(c,it)}}
    }
}

class WidgetRefreshWorker(context:Context,params:WorkerParameters):Worker(context,params){
    override fun doWork():Result {Weather.update(applicationContext);return Result.success()}
}

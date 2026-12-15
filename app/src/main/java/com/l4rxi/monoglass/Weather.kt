package com.l4rxi.monoglass

import android.content.Context
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.util.concurrent.Executors

object Weather {
    private val executor=Executors.newSingleThreadExecutor()
    private fun prefs(c:Context)=c.getSharedPreferences("weather",Context.MODE_PRIVATE)
    private fun key(p:Preset)="${p.title.trim()},${p.subtitle.trim()}"
    fun cached(c:Context,p:Preset):Pair<String,String>? = prefs(c).getString(key(p),null)?.let{runCatching{val j=JSONObject(it);j.getString("temp") to j.getString("description")}.getOrNull()}
    private fun condition(code:Int)=when(code){0->"Clear";1,2,3->"Cloudy";45,48->"Fog";51,53,55,56,57->"Drizzle";61,63,65,66,67,80,81,82->"Rain";71,73,75,77,85,86->"Snow";95,96,99->"Thunderstorm";else->"Weather"}
    fun refreshAll(c:Context,done:(()->Unit)?=null){val app=c.applicationContext;executor.execute{try{val store=Store(app);GlassWidget.ids(app).asSequence().mapNotNull{store.widget(it)}.filter{it.type=="Weather"}.distinctBy{key(it)}.forEach{p->runCatching{val lat=p.title.trim().toDouble();val lon=p.subtitle.trim().toDouble();require(lat in -90.0..90.0&&lon in -180.0..180.0);val conn=URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,weather_code&temperature_unit=fahrenheit").openConnection() as HttpURLConnection;conn.connectTimeout=5000;conn.readTimeout=5000;try{val j=JSONObject(conn.inputStream.bufferedReader().use{it.readText()}).getJSONObject("current");val temp="${j.getDouble("temperature_2m").toInt()}°F";val desc="${condition(j.getInt("weather_code"))} · Humidity ${j.getInt("relative_humidity_2m")}%";prefs(app).edit().putString(key(p),JSONObject().put("temp",temp).put("description",desc).toString()).apply()}finally{conn.disconnect()}}};GlassWidget.ids(app).filter{store.widget(it)?.type=="Weather"}.forEach{GlassWidget.render(app,it)}}finally{done?.invoke()}}}
}

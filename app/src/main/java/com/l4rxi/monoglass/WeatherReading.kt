package com.l4rxi.monoglass

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Keeps forecasts in metric form so units and clock style can change without another download. */
internal object WeatherReading {
    fun pack(root:JSONObject,condition:String,now:Long):JSONObject{
        val current=root.getJSONObject("current")
        val daily=root.getJSONObject("daily")
        val out=JSONObject().put("updated",now).put("zone",root.optString("timezone"))
            .put("date",current.getString("time").take(10)).put("condition",condition)
            .put("celsius",current.getDouble("temperature_2m")).put("feelsC",current.getDouble("apparent_temperature"))
            .put("humidity","${current.getInt("relative_humidity_2m")}%").put("kmh",current.getDouble("wind_speed_10m"))
            .put("rain",daily.getJSONArray("precipitation_probability_max").optInt(0,-1).let{if(it<0)"—" else "$it%"})
        for(event in listOf("Sunrise","Sunset"))
            out.put(event,daily.optJSONArray(event.lowercase(Locale.ROOT))?.optString(0).orEmpty().substringAfter('T',"—"))
        val days=JSONArray()
        val dates=daily.getJSONArray("time")
        for(i in 0 until minOf(7,dates.length())){
            val high=daily.getJSONArray("temperature_2m_max").optDouble(i)
            val low=daily.getJSONArray("temperature_2m_min").optDouble(i)
            if(high.isFinite() && low.isFinite())days.put(JSONObject().put("date",dates.getString(i)).put("high",high).put("low",low)
                .apply{daily.optJSONArray("weather_code")?.let{codes->put("code",codes.optInt(i,3))}})
        }
        out.put("days",days)
        val hourly=root.getJSONObject("hourly")
        val times=hourly.getJSONArray("time")
        val temperatures=hourly.getJSONArray("temperature_2m")
        val codes=hourly.optJSONArray("weather_code")
        val start=(0 until times.length()).firstOrNull{times.getString(it)>=current.getString("time")}?:return out
        val hours=JSONArray()
        for(i in start until minOf(start+6,times.length())){
            val value=temperatures.optDouble(i)
            if(value.isFinite())hours.put(JSONObject().put("time",times.getString(i).takeLast(5)).put("c",value).put("code",codes?.optInt(i,3)?:3))
        }
        return out.put("hours",hours)
    }

    fun hours(data:JSONObject,units:Units,full:Boolean):List<ForecastPoint>{
        val rows=data.optJSONArray("hours")
        // Forecasts saved by 0.6.12 and earlier, shown until the next refresh replaces them.
        val old=if(rows==null)data.optJSONArray("curve")?:return emptyList() else rows
        return (0 until minOf(6,old.length())).mapNotNull{i->
            val row=old.optJSONObject(i)?:return@mapNotNull null
            val degrees=if(rows==null)units.temp((row.optInt("degrees")-32)*5.0/9) else units.temp(row.getDouble("c"))
            ForecastPoint.of(row.optString("time"),degrees,row.optInt("code",3),full)
        }
    }

    fun day(date:LocalDate,today:LocalDate)=if(date==today)"Today" else date.format(DateTimeFormatter.ofPattern("EEE"))

    fun outlook(data:JSONObject,units:Units,full:Boolean,now:java.time.LocalDateTime):Outlook?{
        if(!data.has("celsius"))return null
        val rise=data.optString("Sunrise");val set=data.optString("Sunset")
        // Times are all HH:mm, so they compare as text.
        fun sky(name:String,time:String)=if(name=="Clear" && ':' in rise && ':' in set && (time<rise || time>=set))"Moon" else name
        val clock=now.toLocalTime().toString().take(5)
        val degrees=units.temp(data.getDouble("celsius"))
        val condition=sky(data.optString("condition"),clock)
        val rows=data.optJSONArray("hours")?:JSONArray()
        val hours=listOf(Outlook.Hour("Now",condition,degrees))+(0 until minOf(5,rows.length())).map{i->
            val row=rows.getJSONObject(i);val time=row.getString("time")
            Outlook.Hour(HourStyle.tiny(time,full).trimEnd('a','p'),sky(LumenArt.sky(row.optInt("code",3)),time),units.temp(row.getDouble("c")))
        }
        val list=data.optJSONArray("days")?:JSONArray()
        val today=now.toLocalDate()
        val days=(0 until list.length()).mapNotNull{i->
            val row=list.getJSONObject(i)
            val date=runCatching{LocalDate.parse(row.getString("date"))}.getOrNull()?.takeIf{it>=today}?:return@mapNotNull null
            Outlook.Day(day(date,today),if(row.has("code"))LumenArt.sky(row.getInt("code")) else null,units.temp(row.getDouble("low")),units.temp(row.getDouble("high")))
        }
        return Outlook(degrees,condition,hours,days)
    }

    fun text(data:JSONObject,option:String,units:Units,full:Boolean):String{
        if(option=="Sunrise" || option=="Sunset")return HourStyle.show(data.optString(option,"—"),full)
        if(!data.has("celsius"))return legacy(data,option)
        fun range(o:JSONObject)=units.degrees(o.getDouble("high"))+" / "+units.degrees(o.getDouble("low"))
        val days=data.optJSONArray("days")?:JSONArray()
        return when(option){
            "Feels like"->units.degrees(data.getDouble("feelsC"))
            "Condition"->data.optString("condition","—")
            "Humidity"->data.optString("humidity","—")
            "Wind"->units.wind(data.getDouble("kmh"))
            "Rain chance"->data.optString("rain","—")
            "Summary"->data.optString("condition","Weather")+" · Humidity "+data.optString("humidity","—")
            "Today high / low"->days.optJSONObject(0)?.let(::range)?:"—"
            "Hourly"->data.optJSONArray("hours")?.let{rows->
                (0 until rows.length()).joinToString("\n"){
                    val row=rows.getJSONObject(it)
                    HourStyle.hour(row.getString("time"),full)+"   "+units.degrees(row.getDouble("c"))
                }
            }?.ifEmpty{null}?:"Refresh forecast"
            "Seven days"->(0 until days.length()).joinToString("\n"){
                val row=days.getJSONObject(it)
                LocalDate.parse(row.getString("date")).format(DateTimeFormatter.ofPattern("EEE"))+"   "+range(row)
            }.ifEmpty{"Refresh forecast"}
            else->units.degrees(data.getDouble("celsius"))
        }
    }
    private fun legacy(data:JSONObject,option:String)=if(option in listOf("Hourly","Seven days"))data.optString(option,"Refresh forecast")
        else data.optString(when(option){"Feels like"->"feels";"Condition"->"condition";"Humidity"->"humidity";"Wind"->"wind"
            "Today high / low"->"highlow";"Rain chance"->"rain";"Summary"->"description";else->"temp"},"—")
}

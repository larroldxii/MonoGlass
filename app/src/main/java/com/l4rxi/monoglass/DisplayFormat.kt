package com.l4rxi.monoglass

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Follows the phone's 12 or 24-hour setting. Stored times stay in 24-hour form. */
internal object HourStyle {
    fun is24(c:Context)=android.text.format.DateFormat.is24HourFormat(c)
    fun pattern(full:Boolean)=if(full)"HH:mm" else "h:mm a"
    fun format(time:LocalTime,full:Boolean,locale:Locale=Locale.getDefault()):String=
        time.format(DateTimeFormatter.ofPattern(pattern(full),locale))
    /** Leaves placeholders such as a dash untouched. */
    fun show(raw:String,full:Boolean,locale:Locale=Locale.getDefault())=
        if(full)raw else runCatching{format(LocalTime.parse(raw),false,locale)}.getOrDefault(raw)
    fun hour(raw:String,full:Boolean,locale:Locale=Locale.getDefault())=if(full)raw else runCatching{
        LocalTime.parse(raw).format(DateTimeFormatter.ofPattern("h a",locale))
    }.getOrDefault(raw)
    /** One or two digits and at most one letter, for the narrow hourly columns. */
    fun tiny(raw:String,full:Boolean)=if(full)raw.substringBefore(':') else runCatching{
        val h=LocalTime.parse(raw).hour
        "${if(h%12==0)12 else h%12}${if(h<12)"a" else "p"}"
    }.getOrDefault(raw)
    /** World clocks name the half of the day, in smaller letters so the digits keep their size. */
    fun worldPattern():CharSequence=SpannableString("h:mm a").apply{
        setSpan(RelativeSizeSpan(.5f),4,6,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
}

internal data class Units(val fahrenheit:Boolean,val miles:Boolean){
    fun temp(celsius:Double)=(if(fahrenheit)celsius*9/5+32 else celsius).roundToInt()
    fun degrees(celsius:Double)="${temp(celsius)}°${if(fahrenheit)"F" else "C"}"
    fun wind(kmh:Double)=if(miles)"${(kmh/1.609344).roundToInt()} mph" else "${kmh.roundToInt()} km/h"
    companion object{
        val choices=listOf("Automatic","°F · mph","°C · km/h","°C · mph")
        private fun prefs(c:Context)=c.getSharedPreferences("weather_units",0)
        fun choice(c:Context)=prefs(c).getString("choice",null)?.takeIf{it in choices}?:choices.first()
        fun choose(c:Context,value:String){if(value in choices)prefs(c).edit().putString("choice",value).apply()}
        fun of(choice:String,country:String)=when(choice){
            "°F · mph"->Units(true,true)
            "°C · km/h"->Units(false,false)
            "°C · mph"->Units(false,true)
            else->Units(country in setOf("US","LR","BS","BZ","KY","PW","FM","MH","PR","GU","VI","AS","MP"),
                country in setOf("US","GB","LR","PR","GU","VI","AS","MP"))
        }
        fun current(c:Context)=of(choice(c),Locale.getDefault().country)
    }
}

internal object WeatherAge {
    const val limit=2*3600000L
    /** Null while a reading is recent enough to show as current. */
    fun label(updated:Long,now:Long):String?{
        val age=now-updated
        if(updated<=0 || age<limit)return null
        val hours=age/3600000L
        return if(hours<48)"${hours}h ago" else "${hours/24}d ago"
    }
}

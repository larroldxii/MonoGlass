package com.l4rxi.monoglass

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.util.SizeF
import androidx.compose.runtime.compositionLocalOf
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** The size of the placed widget being edited, or null for a design that is not on the home screen. */
internal val LocalHomeSize=compositionLocalOf<Pair<Int,Int>?>{null}

/** Sizes in dp that a launcher really gives a widget, so previews keep the same shape and text scale. */
internal object HomeSize {
    const val PLACED="Placed"
    /** One launcher cell on a phone. Cells are taller than wide, so a 2 by 2 widget is not a square. */
    val phoneCell=90f to 108f

    fun pick(sizes:List<Pair<Int,Int>>,minW:Int,maxW:Int,minH:Int,maxH:Int,landscape:Boolean):Pair<Int,Int>? {
        // Launchers report the portrait size as narrowest by tallest, and landscape the other way round.
        val current=if(landscape)maxW to minH else minW to maxH
        val known=sizes.filter{it.first>0 && it.second>0}
        if(current.first<=0 || current.second<=0)return known.firstOrNull()
        return known.minByOrNull{kotlin.math.abs(it.first-current.first)+kotlin.math.abs(it.second-current.second)}?:current
    }

    fun placed(c:Context,id:Int):Pair<Int,Int>? {
        if(id<=AppWidgetManager.INVALID_APPWIDGET_ID)return null
        val o=runCatching{AppWidgetManager.getInstance(c).getAppWidgetOptions(id)}.getOrNull()?:return null
        val listed=if(Build.VERSION.SDK_INT>=31)
            @Suppress("DEPRECATION") o.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty()
                .map{it.width.roundToInt() to it.height.roundToInt()} else emptyList()
        return pick(listed,o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
            o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
            c.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE)
            ?.takeIf{it.first in 36..1200 && it.second in 24..1200}
    }

    /** The card drawn inside a launcher space. A 2 by 2 space is rarely square, so its card is, centered with clear margins. */
    fun card(w:Int,h:Int):Pair<Int,Int> {
        val square=w>0 && h>0 && maxOf(w,h)<=260 && w.toFloat()/h in .72f..1.15f
        return if(square)minOf(w,h).let{it to it} else w to h
    }

    fun box(p:Preset,size:String,placed:Pair<Int,Int>?=null):Pair<Int,Int> {
        val (w,h)=phoneCell
        fun cells(x:Int,y:Int)=(w*x).roundToInt() to (h*y).roundToInt()
        return when(size){
            // A stack keeps 36 dp for its page buttons.
            PLACED->placed?.let{if(p.kit.pages.isEmpty())it else it.first to (it.second-36).coerceAtLeast(24)}?.let{card(it.first,it.second)}?:cells(2,2).let{card(it.first,it.second)}
            "Small"->cells(2,2).let{card(it.first,it.second)}
            "Wide"->cells(4,2).let{maxOf(it.first,p.wideAt) to it.second}
            // The cover layout stays visible here even when four cells reach the unfolded width.
            "Large"->cells(4,4).let{(if(p.wideAt>0)minOf(it.first,p.wideAt-1) else it.first) to it.second}
            "Custom"->p.canvasWidth.coerceAtLeast(1) to p.canvasHeight.coerceAtLeast(1)
            else->cells(3,2)
        }
    }

    fun ratio(p:Preset,size:String,placed:Pair<Int,Int>?=null)=
        box(p,size,placed).let{it.first.toFloat()/it.second}.coerceIn(.25f,6f)

    fun wide(p:Preset,size:String,placed:Pair<Int,Int>?=null)=
        p.wideAt>0 && box(p,size,placed).first>=p.wideAt

    fun label(size:String)=when(size){"Small"->"2×2";"Medium"->"3×2";"Wide"->"4×2";"Large"->"4×4";PLACED->"On home screen";else->size}
}

/** Dates in the app's own font are part of the drawn picture, so they need a redraw after midnight. */
internal object DayTurn {
    const val ACTION="com.l4rxi.monoglass.NEW_DAY"
    fun next(now:Long,zone:ZoneId=ZoneId.systemDefault())=
        java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()+1000
    fun schedule(c:Context){
        val alarm=c.getSystemService(AlarmManager::class.java)?:return
        val pending=PendingIntent.getBroadcast(c,0,Intent(c,WidgetRecovery::class.java).setAction(ACTION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if(GlassWidget.ids(c).isEmpty()){alarm.cancel(pending);return}
        // Never wakes the phone. If it is asleep at midnight, this runs when it next wakes.
        alarm.setWindow(AlarmManager.RTC,next(System.currentTimeMillis()),10*60_000L,pending)
    }
}

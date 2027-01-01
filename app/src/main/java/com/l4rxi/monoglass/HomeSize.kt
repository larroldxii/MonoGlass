package com.l4rxi.monoglass

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.runtime.compositionLocalOf
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.roundToInt

/** The size of the placed widget being edited, or null for a design that is not on the home screen. */
internal val LocalHomeSize=compositionLocalOf<HomeSpace?>{null}

/** What a launcher reports for a placed widget: dp size, and cells when it says. */
internal data class HomeSpace(val width:Int,val height:Int,val span:Pair<Int,Int>?=null)

/** Sizes in dp that a launcher really gives a widget, so previews keep the same shape and text scale. */
internal object HomeSize {
    const val PLACED="Placed"
    /** One launcher cell on a phone. Cells are taller than wide, so a 2 by 2 widget is not a square. */
    val phoneCell=90f to 108f
    @Volatile private var cell=phoneCell

    fun pick(sizes:List<Pair<Int,Int>>,minW:Int,maxW:Int,minH:Int,maxH:Int,landscape:Boolean):Pair<Int,Int>? {
        // Launchers report the portrait size as narrowest by tallest, and landscape the other way round.
        val current=if(landscape)maxW to minH else minW to maxH
        val known=sizes.filter{it.first>0 && it.second>0}
        if(current.first<=0 || current.second<=0)return known.firstOrNull()
        return known.minByOrNull{kotlin.math.abs(it.first-current.first)+kotlin.math.abs(it.second-current.second)}?:current
    }

    fun placed(c:Context,id:Int):HomeSpace? {
        if(id<=AppWidgetManager.INVALID_APPWIDGET_ID)return null
        val o=runCatching{AppWidgetManager.getInstance(c).getAppWidgetOptions(id)}.getOrNull()?:return null
        val listed=if(Build.VERSION.SDK_INT>=31)
            @Suppress("DEPRECATION") o.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES).orEmpty()
                .map{it.width.roundToInt() to it.height.roundToInt()} else emptyList()
        return pick(listed,o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH),o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH),
            o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT),o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT),
            c.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE)
            ?.takeIf{it.first in 36..1200 && it.second in 24..1200}?.let{HomeSpace(it.first,it.second,span(o))}
    }

    /**
     * The card drawn inside a launcher space. A 2 by 2 space is rarely square, so its card is, centered with clear margins.
     * Launchers that don't report cells are judged by size.
     */
    fun card(w:Int,h:Int,span:Pair<Int,Int>?=null):Pair<Int,Int> {
        val square=w>0 && h>0 && if(span!=null)span==2 to 2 else maxOf(w,h)<=300 && w.toFloat()/h in .72f..1.15f
        return if(square)minOf(w,h).let{it to it} else w to h
    }

    /** Samsung's launcher says how many cells a widget covers. Its sizes in dp can be larger than what it shows. */
    fun span(o:Bundle):Pair<Int,Int>? {
        val columns=o.getInt("semAppWidgetColumnSpan",0);val rows=o.getInt("semAppWidgetRowSpan",0)
        return if(columns>0 && rows>0)columns to rows else null
    }

    /** Keep the cell size of a placed widget, so previews of new designs match this phone. */
    fun learn(c:Context,id:Int){
        val space=placed(c,id)?:return
        val (columns,rows)=space.span?:return
        val next=space.width.toFloat()/columns to space.height.toFloat()/rows
        if(next==cell || next.first !in 50f..240f || next.second !in 50f..240f)return
        cell=next
        c.getSharedPreferences("home_cell",0).edit().putFloat("w",next.first).putFloat("h",next.second).apply()
    }

    fun load(c:Context){
        val saved=c.getSharedPreferences("home_cell",0)
        if(saved.contains("w") && saved.contains("h"))cell=saved.getFloat("w",phoneCell.first) to saved.getFloat("h",phoneCell.second)
    }

    fun box(p:Preset,size:String,placed:HomeSpace?=null):Pair<Int,Int> {
        val (w,h)=cell
        fun cells(x:Int,y:Int)=(w*x).roundToInt() to (h*y).roundToInt()
        fun small()=cells(2,2).let{card(it.first,it.second,2 to 2)}
        return when(size){
            // A stack keeps 36 dp for its page buttons.
            PLACED->placed?.let{card(it.width,if(p.kit.pages.isEmpty())it.height else (it.height-36).coerceAtLeast(24),it.span)}?:small()
            "Small"->small()
            "Short"->cells(2,1)
            "Row"->cells(4,1)
            "Wide"->cells(4,2).let{maxOf(it.first,p.wideAt) to it.second}
            // The cover layout stays visible here even when four cells reach the unfolded width.
            "Large"->cells(4,4).let{(if(p.wideAt>0)minOf(it.first,p.wideAt-1) else it.first) to it.second}
            "Custom"->p.canvasWidth.coerceAtLeast(1) to p.canvasHeight.coerceAtLeast(1)
            else->cells(3,2)
        }
    }

    fun ratio(p:Preset,size:String,placed:HomeSpace?=null)=
        box(p,size,placed).let{it.first.toFloat()/it.second}.coerceIn(.25f,6f)

    fun wide(p:Preset,size:String,placed:HomeSpace?=null)=
        p.wideAt>0 && box(p,size,placed).first>=p.wideAt

    fun label(size:String)=when(size){"Short"->"2×1";"Row"->"4×1";"Small"->"2×2";"Medium"->"3×2";"Wide"->"4×2";"Large"->"4×4";PLACED->"On home screen";else->size}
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

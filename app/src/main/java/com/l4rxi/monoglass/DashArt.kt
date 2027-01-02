package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import android.os.BatteryManager
import android.os.PowerManager
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.*

/** The parts of the sized dashboards. Each is one centered group in its own box, so every part keeps its own tap. */
internal object DashArt {
    /** A number over its name, on a tile or plain. The smallest sizes leave the name out, and the largest add an icon. */
    const val TILE="Reading tile"
    const val TILE_BARE="Reading tile, number only"
    const val TILE_ICON="Reading tile with icon"
    const val FIGURE="Reading"
    const val FIGURE_BARE="Reading, number only"
    const val FIGURE_ICON="Reading with icon"
    private val tiles=setOf(TILE,TILE_BARE,TILE_ICON)
    private val bare=setOf(TILE_BARE,FIGURE_BARE)
    private val pictured=setOf(TILE_ICON,FIGURE_ICON)
    val figures=tiles+setOf(FIGURE,FIGURE_BARE,FIGURE_ICON)
    /** An icon with its value below it, beside it, or beside it with a second line. */
    const val STACK="Icon above"
    const val PAIR="Icon beside"
    const val LINES="Icon and two lines"
    val pairs=setOf(STACK,PAIR,LINES)

    fun name(source:String)=if(source=="Battery temperature")"Temp" else BatteryParts.title(source)
    fun glyph(source:String)=when(source){"RAM used"->"Memory";"Storage used"->"Folder";"Battery temperature"->"Thermometer";else->"Battery"}
    fun value(c:Context,source:String,sample:Boolean):String=
        if(source=="Battery temperature")BatteryParts.plain(c,source,sample)?.trimEnd('C','F')?:"—" else BatteryParts.reading(c,source,sample)

    /** "6 h left" or "Full in 40 min". Null where the phone gives no estimate. */
    fun remaining(c:Context,sample:Boolean):String?{
        if(sample)return "6 h left"
        return runCatching{
            if(BatteryParts.charging(c)){
                if(android.os.Build.VERSION.SDK_INT<28)null
                else c.getSystemService(BatteryManager::class.java).computeChargeTimeRemaining().takeIf{it>0}?.let{"Full in "+span(it/60000)}
            }else if(android.os.Build.VERSION.SDK_INT<31)null
            else c.getSystemService(PowerManager::class.java).batteryDischargePrediction?.toMinutes()?.takeIf{it>0}?.let{span(it)+" left"}
        }.getOrNull()
    }
    fun span(minutes:Long)=when{minutes<60->"${max(1,minutes)} min";minutes<48*60->"${(minutes+30)/60} h";else->"${(minutes+720)/1440} days"}
    fun status(c:Context,sample:Boolean)=remaining(c,sample)?:BatteryParts.plain(c,"Charging status",sample)?:"—"

    /** The next event in words short enough for a card. */
    class Event(val title:String,val short:String,val full:String)
    fun event(title:String,start:java.time.LocalDateTime,allDay:Boolean,full:Boolean,today:LocalDate=LocalDate.now(),locale:Locale=Locale.getDefault()):Event{
        // Something that began earlier and is still on counts as today.
        val date=maxOf(start.toLocalDate(),today)
        val day=when(date){today->"Today";today.plusDays(1)->"Tomorrow";else->date.dayOfWeek.getDisplayName(TextStyle.FULL,locale)}
        val brief=date.dayOfWeek.getDisplayName(TextStyle.SHORT,locale)
        if(allDay)return Event(title,if(date==today)"Today" else brief,"$day, all day")
        if(start.toLocalDate()<today)return Event(title,"Now","Now")
        val time=start.format(DateTimeFormatter.ofPattern(if(full)"HH:mm" else "h:mm a",locale))
        return Event(title,if(date==today)time.substringBefore(' ') else brief,if(date==today)time else "$day, $time")
    }

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt().coerceIn(0,255),Color.red(ink),Color.green(ink),Color.blue(ink))

    /** One reading. [size] is the number's type size in pixels, and [scale] the pixels in a dp. */
    fun figure(c:Canvas,r:RectF,kind:String,source:String,value:String,name:String,ink:Int,size:Float,scale:Float,plain:Typeface,bold:Typeface){
        if(kind in tiles)c.drawRoundRect(r,8*scale,8*scale,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=fade(ink,.06f)})
        val dp=size/scale
        val words=min(7+.24f*dp,if(dp>100)20f else 17f)*scale
        val gap=max(8*scale,size*(if(kind in tiles).34f else .2f).coerceAtMost(.6f))
        val icon=if(kind in pictured)(if(dp>100)40 else 30)*scale else 0f
        val text=Text(r.width()-8*scale)
        val big=text.fit(value,size,bold)
        val named=kind !in bare
        val total=big*.7f+(if(named)gap+words*.7f else 0f)+(if(icon>0)icon+gap else 0f)
        var y=r.centerY()-total/2
        if(icon>0){FlatArt.glyph(c,RectF(r.centerX()-icon/2,y,r.centerX()+icon/2,y+icon),glyph(source),ink);y+=icon+gap}
        text.draw(c,value,r.centerX(),y+big*.35f,big,bold,ink,Paint.Align.CENTER)
        if(named)text.draw(c,name,r.centerX(),y+big*.7f+gap+words*.35f,text.fit(name,words,plain),plain,fade(ink,.64f),Paint.Align.CENTER)
    }

    /** An icon and its words as one group, since their lengths differ. */
    fun pair(c:Canvas,r:RectF,kind:String,value:String,detail:String,ink:Int,size:Float,scale:Float,plain:Typeface,medium:Typeface,draw:(RectF)->Unit){
        val icon=size*1.24f
        if(kind==STACK){
            val text=Text(r.width()-4*scale)
            val fit=text.fit(value,size,medium)
            val gap=size*.56f
            val top=r.centerY()-(icon+gap+fit*.7f)/2
            draw(RectF(r.centerX()-icon/2,top,r.centerX()+icon/2,top+icon))
            text.draw(c,value,r.centerX(),top+icon+gap+fit*.35f,fit,medium,ink,Paint.Align.CENTER)
            return
        }
        val space=size*.44f
        val text=Text(r.width()-icon-space-4*scale)
        val big=text.fit(value,size,medium)
        val second=if(kind==LINES && detail.isNotBlank())detail else ""
        val small=text.fit(second,max(14*scale,size*.6f),plain)
        val wide=max(text.width(value,big,medium),if(second.isEmpty())0f else text.width(second,small,plain))
        val x=r.centerX()-(icon+space+wide)/2
        draw(RectF(x,r.centerY()-icon/2,x+icon,r.centerY()+icon/2))
        val gap=11*scale
        val total=big*.7f+if(second.isEmpty())0f else gap+small*.7f
        val top=r.centerY()-total/2
        text.draw(c,value,x+icon+space,top+big*.35f,big,medium,ink,Paint.Align.LEFT)
        if(second.isNotEmpty())text.draw(c,second,x+icon+space,top+total-small*.35f,small,plain,fade(ink,.64f),Paint.Align.LEFT)
    }

    /** Lines that shrink to two thirds to fit, then shorten. */
    private class Text(val room:Float){
        private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
        private fun set(size:Float,face:Typeface){p.typeface=face;p.textSize=size;p.letterSpacing=-.015f}
        fun fit(s:String,size:Float,face:Typeface):Float{
            set(size,face)
            val need=p.measureText(s)
            return if(need<=room)size else size*max(.67f,.98f*room/need)
        }
        private fun shown(s:String):String{
            if(p.measureText(s)<=room+1)return s
            var end=s.length
            while(end>1 && p.measureText(s.substring(0,end).trimEnd()+"…")>room)end--
            return s.substring(0,end).trimEnd()+"…"
        }
        fun width(s:String,size:Float,face:Typeface):Float{set(size,face);return p.measureText(shown(s))}
        /** Digits and capitals are .7 of the type size, so this centers what is visible. */
        fun draw(c:Canvas,s:String,x:Float,middle:Float,size:Float,face:Typeface,color:Int,align:Paint.Align){
            set(size,face);p.color=color;p.textAlign=align
            c.drawText(shown(s),x,middle+size*.35f,p)
        }
    }
}

package com.l4rxi.monoglass

import android.graphics.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.*

/** What the sized month layouts draw. Type follows the layer's size, and rows share whatever height is left. */
internal object MonthArt {
    const val GRID="Month weeks"
    const val THIS="Current week"
    const val NEXT="Two weeks"
    /** A dot per day, either under its weekday or in three plain rows. */
    const val DOTS="Month dots"
    const val ROWS="Month rows"
    /** The date as tall as the box with its names beside it, placed as one group because names differ in length. */
    const val SHORT="Date and short names"
    const val NAMES="Date and names"
    const val YEAR="Date, names and year"
    const val WEEK="Date, names and week"
    /** One line of text. */
    const val LEFT="Days left"
    const val LEFT_SHORT="Left"
    const val NUMBER="Week number"
    private val grids=setOf(GRID,THIS,NEXT)
    private val heads=setOf(SHORT,NAMES,YEAR,WEEK)
    val drawn=grids+heads+setOf(DOTS,ROWS)
    val lines=setOf(LEFT,LEFT_SHORT,NUMBER)

    /** Weeks starting on Monday are numbered the ISO way. Elsewhere January 1 is always in week 1. */
    fun line(option:String,start:DayOfWeek,today:LocalDate=LocalDate.now()):String{
        val left=today.lengthOfMonth()-today.dayOfMonth
        return when{
            option==NUMBER->"Week ${today.get(WeekFields.of(start,if(start==DayOfWeek.MONDAY)4 else 1).weekOfWeekBasedYear())}"
            left==0->"Last day"
            option==LEFT_SHORT->"$left left"
            else->"$left day${if(left==1)"" else "s"} left"
        }
    }
    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))
    private fun offset(first:LocalDate,start:DayOfWeek)=(first.dayOfWeek.value-start.value+7)%7
    fun weeks(today:LocalDate,start:DayOfWeek)=(offset(today.withDayOfMonth(1),start)+today.lengthOfMonth()+6)/7

    fun draw(c:Canvas,r:RectF,option:String,ink:Int,size:Float,align:String,plain:Typeface,medium:Typeface,bold:Typeface,start:DayOfWeek,
             today:LocalDate=LocalDate.now(),locale:Locale=Locale.getDefault(),soft:Float=.64f){
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        when(option){
            DOTS,ROWS->dots(c,r,p,option==DOTS,ink,start,today)
            in heads->head(c,r,p,option,ink,size,align,plain,medium,bold,start,today,locale,soft)
            else->grid(c,r,p,option,ink,size,plain,medium,bold,start,today,locale)
        }
    }

    private fun grid(c:Canvas,r:RectF,p:Paint,option:String,ink:Int,size:Float,plain:Typeface,medium:Typeface,bold:Typeface,start:DayOfWeek,today:LocalDate,locale:Locale){
        val cell=r.width()/7
        val first=if(option==GRID)today.withDayOfMonth(1).let{it.minusDays(offset(it,start).toLong())} else today.minusDays(offset(today,start).toLong())
        val rows=when(option){GRID->weeks(today,start);NEXT->2;else->1}
        val letters=size*1.67f
        val row=(r.height()-letters)/rows
        val round=min(min(cell,row)*.96f,size*2.1f)/2
        p.textAlign=Paint.Align.CENTER
        fun put(s:String,x:Float,y:Float){c.drawText(s,x,y-(p.ascent()+p.descent())/2,p)}
        for(i in 0..6){
            val day=first.plusDays(i.toLong())
            val now=day.dayOfWeek==today.dayOfWeek
            p.typeface=if(now)bold else plain;p.textSize=min(size*.85f,cell*.6f);p.color=if(now)ink else fade(ink,.45f)
            put(day.dayOfWeek.getDisplayName(TextStyle.NARROW,locale),r.left+(i+.5f)*cell,r.top+letters*.45f)
        }
        p.textSize=min(size,cell*.62f)
        repeat(rows*7){i->
            val day=first.plusDays(i.toLong())
            val x=r.left+(i%7+.5f)*cell;val y=r.top+letters+(i/7+.5f)*row
            p.typeface=if(day==today)bold else medium
            if(day==today){
                p.color=ink;c.drawCircle(x,y,round,p)
                p.color=if(Color.red(ink)>128)Color.BLACK else Color.WHITE
            }else p.color=if(day.month==today.month)ink else fade(ink,.32f)
            put(day.dayOfMonth.toString(),x,y)
        }
    }

    private fun dots(c:Canvas,r:RectF,p:Paint,weekdays:Boolean,ink:Int,start:DayOfWeek,today:LocalDate){
        val columns=if(weekdays)7 else 11
        val skip=if(weekdays)offset(today.withDayOfMonth(1),start) else 0
        val rows=(skip+today.lengthOfMonth()+columns-1)/columns
        val across=r.width()/columns;val down=r.height()/rows
        val radius=min(across,down)*.35f
        for(day in 1..today.lengthOfMonth()){
            val at=day-1+skip
            val x=r.left+(at%columns+.5f)*across;val y=r.top+(at/columns+.5f)*down
            p.style=Paint.Style.FILL;p.color=if(day<today.dayOfMonth)ink else fade(ink,.17f)
            if(day==today.dayOfMonth){
                p.style=Paint.Style.STROKE;p.color=ink;p.strokeWidth=radius*.34f
                c.drawCircle(x,y,radius-p.strokeWidth/2,p)
            }else c.drawCircle(x,y,radius,p)
        }
    }

    private fun head(c:Canvas,r:RectF,p:Paint,option:String,ink:Int,size:Float,align:String,plain:Typeface,medium:Typeface,bold:Typeface,start:DayOfWeek,today:LocalDate,locale:Locale,soft:Float){
        val style=if(option==SHORT)TextStyle.SHORT else TextStyle.FULL
        val month=today.month.getDisplayName(style,locale)
        val names=listOfNotNull(today.dayOfWeek.getDisplayName(style,locale),if(option==SHORT || option==NAMES)month else "$month ${today.year}",
            if(option==WEEK)line(NUMBER,start,today) else null)
        val day=today.dayOfMonth.toString()
        // Work from the digits' own ink, so the group is centered by what is visible and not by font spacing.
        val ink2=Rect()
        p.typeface=bold;p.textSize=100f;p.letterSpacing=-.02f;p.getTextBounds(day,0,day.length,ink2)
        var big=100f*r.height()/ink2.height().coerceAtLeast(1)
        var type=size
        fun face(i:Int){p.typeface=if(i==0)medium else plain;p.textSize=if(i==0)type else type*.77f;p.letterSpacing=-.01f}
        fun wide()=names.indices.maxOf{face(it);p.measureText(names[it])}
        val gap=size*(if(option==SHORT)0.8f else 1.2f)
        val need=ink2.width()*big/100+gap+wide()
        val fit=min(1f,r.width()/need);big*=fit;type*=fit
        val digits=ink2.width()*big/100;val total=need*fit
        val left=when(align){"Left"->r.left;"Right"->r.right-total;else->r.centerX()-total/2}
        p.textAlign=Paint.Align.LEFT;p.color=ink
        p.typeface=bold;p.textSize=big;p.letterSpacing=-.02f
        c.drawText(day,left-ink2.left*big/100,r.centerY()-(ink2.top+ink2.bottom)/2f*big/100,p)
        val step=type*1.25f
        names.forEachIndexed{i,name->
            face(i);p.color=if(i==0)ink else fade(ink,soft)
            val cap=p.textSize*.7f
            c.drawText(name,left+digits+gap*fit,r.centerY()+(i-(names.size-1)/2f)*step+cap/2,p)
        }
        p.letterSpacing=0f
    }
}

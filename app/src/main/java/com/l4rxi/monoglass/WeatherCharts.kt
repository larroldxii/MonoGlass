package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import kotlin.math.*

/** Everything a forecast chart draws, already in the units and clock style of the phone. */
internal class Outlook(val degrees:Int,val sky:String,val hours:List<Hour>,val days:List<Day>){
    class Hour(val label:String,val sky:String,val degrees:Int)
    /** Forecasts saved before 0.6.22 have no sky for each day. */
    class Day(val label:String,val sky:String?,val low:Int,val high:Int)
}

/** Flat forecast charts for the sized weather layouts. Text and icons scale together from the box they get. */
internal object WeatherCharts {
    const val HOURS="Hour columns"
    const val GLANCE="Hour glance"
    const val BARS="Hour bars"
    const val DAYS="Day ranges"
    const val TODAY="Today range"
    /** Text forms used beside the charts. */
    const val BARE="Bare"
    const val LETTERS="Letters"
    const val LINE="Condition line"
    const val STAT="Stat"
    val charts=setOf(HOURS,GLANCE,BARS,DAYS,TODAY)

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt().coerceIn(0,255),Color.red(ink),Color.green(ink),Color.blue(ink))

    fun draw(c:Canvas,r:RectF,kind:String,ink:Int,o:Outlook,plain:Typeface,medium:Typeface,scale:Float){
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        fun label(s:String,x:Float,y:Float,size:Float,color:Int,face:Typeface=plain,align:Paint.Align=Paint.Align.CENTER,room:Float=Float.MAX_VALUE){
            p.typeface=face;p.textSize=size;p.color=color;p.textAlign=align
            val need=p.measureText(s)
            if(need>room)p.textSize=size*room/need
            c.drawText(s,x,y-(p.ascent()+p.descent())/2,p)
        }
        fun bar(left:Float,top:Float,right:Float,bottom:Float,color:Int){
            p.color=color
            val round=min(right-left,bottom-top)/2
            c.drawRoundRect(left,top,right,bottom,round,round,p)
        }
        when(kind){
            HOURS,GLANCE->{
                val glance=kind==GLANCE
                val wide=r.width()>=200*scale
                val shown=(if(glance)o.hours.drop(1) else o.hours).take(if(wide)6 else 4)
                if(shown.isEmpty())return
                val step=r.width()/shown.size
                val u=min(r.height()/(if(glance)42f else 64f),step/38f)
                val top=r.centerY()-(if(glance)21f else 32f)*u
                shown.forEachIndexed{i,h->
                    val x=r.left+(i+.5f)*step
                    if(!glance)label(h.label,x,top+8*u,13*u,fade(ink,.64f),room=step*.92f)
                    val y=top+(if(glance)10 else 31)*u
                    // The icon art leaves a margin of its own.
                    LumenArt.icon(c,RectF(x-13*u,y-13*u,x+13*u,y+13*u),ink,h.sky)
                    label("${h.degrees}°",x,top+(if(glance)34 else 55)*u,14*u,ink,medium,room=step*.95f)
                }
            }
            BARS->{
                val shown=o.hours.take(if(r.width()>=200*scale)6 else 5)
                if(shown.isEmpty())return
                val step=r.width()/shown.size
                val u=min(1.15f*scale,step/32f)
                val low=shown.minOf{it.degrees};val high=shown.maxOf{it.degrees}
                val floor=r.bottom-20*u
                val tall=floor-r.top-20*u
                shown.forEachIndexed{i,h->
                    val x=r.left+(i+.5f)*step
                    val part=if(high==low).7f else .5f+.5f*(h.degrees-low)/(high-low)
                    val head=floor-max(tall*part,14*u)
                    bar(x-7*u,head,x+7*u,floor,if(i==0)ink else fade(ink,.27f))
                    label("${h.degrees}°",x,head-10*u,13*u,ink,medium,room=step*.95f)
                    label(h.label,x,r.bottom-7*u,12*u,fade(ink,.64f),room=step*.92f)
                }
            }
            DAYS->{
                // Short widgets list fewer days instead of smaller ones.
                val shown=o.days.take((r.height()/(32*scale)).toInt().coerceIn(1,7))
                if(shown.isEmpty())return
                val step=min(r.height()/shown.size,44*scale)
                val size=min(step*.45f,r.width()*.05f)
                val low=o.days.minOf{it.low};val span=(o.days.maxOf{it.high}-low).coerceAtLeast(1)
                shown.forEachIndexed{i,d->
                    val y=r.top+(i+.5f)*step
                    label(d.label,r.left,y,size,ink,if(i==0)medium else plain,Paint.Align.LEFT,r.width()*.2f)
                    d.sky?.let{val x=r.left+r.width()*.26f;val half=size*.8f;LumenArt.icon(c,RectF(x-half,y-half,x+half,y+half),ink,it)}
                    label("${d.low}°",r.left+r.width()*.41f,y,size,fade(ink,.64f),align=Paint.Align.RIGHT)
                    val start=r.left+r.width()*.47f;val run=r.width()*.37f;val half=size*.16f
                    bar(start,y-half,start+run,y+half,fade(ink,.13f))
                    bar(start+run*(d.low-low)/span,y-half,max(start+run*(d.high-low)/span,start+run*(d.low-low)/span+2*half),y+half,ink)
                    label("${d.high}°",r.right,y,size,ink,medium,Paint.Align.RIGHT)
                }
            }
            TODAY->{
                val day=o.days.firstOrNull()?:return
                val u=r.height()/32f
                val part=((o.degrees-day.low).toFloat()/(day.high-day.low).coerceAtLeast(1)).coerceIn(0f,1f)
                bar(r.left,r.top+2*u,r.right,r.top+7*u,fade(ink,.16f))
                bar(r.left,r.top+2*u,max(r.left+5*u,r.left+r.width()*part),r.top+7*u,ink)
                label("${day.low}°",r.left,r.top+22*u,14*u,fade(ink,.64f),align=Paint.Align.LEFT)
                label("${day.high}°",r.right,r.top+22*u,14*u,fade(ink,.64f),align=Paint.Align.RIGHT)
            }
        }
    }

    /** A reading reworded for a sized layout. Messages such as "Set location" pass through. */
    fun reword(l:CanvasLayer,field:String,o:Outlook?):String {
        val range=o?.days?.firstOrNull()?.let{"H ${it.high}°  L ${it.low}°"}
        return when(l.value){
            BARE->field.removeSuffix("F").removeSuffix("C")
            LETTERS->range?:field
            LINE->if(range==null)field else "$field  ${range.replace("  "," ")}"
            else->field
        }
    }
}

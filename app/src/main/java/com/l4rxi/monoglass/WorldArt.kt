package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import android.text.SpannableString
import android.text.Spanned
import android.text.style.RelativeSizeSpan
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.*

/**
 * Everything on the sized world clocks that does not tick: names, offsets, dividers and lines of daylight.
 * Android's own clocks sit on top and keep the time. Cities come from the widget's three world clock layers.
 */
internal object WorldArt {
    const val PLATE="World plate"
    /** An analog face that is light while the city has daytime. Its layer's value says which city it shows. */
    const val FACE="City face"
    private const val HOME="Home first"
    private const val DIALS="Dials"
    private const val LINES="Day lines"
    fun option(look:String,size:SizeForms.Size)="$look ${size.name}"
    private val options=listOf(HOME,DIALS,LINES).flatMap{look->SizeForms.Size.entries.map{option(look,it)}}.toSet()
    fun supports(option:String)=option in options

    fun cities(p:Preset)=p.layers.filter{it.kind=="World clock"}
    /** False once the city was hidden in the editor. */
    fun shown(l:CanvasLayer)=!l.hidden || l.displayOn==SizeForms.UNPLACED
    private fun look(p:Preset)=p.layers.firstOrNull{it.kind=="Shape" && supports(it.option)}?.option?.substringBeforeLast(' ')
    fun city(p:Preset,l:CanvasLayer)=cities(p).getOrNull(l.value.toIntOrNull()?:0)
    fun zone(p:Preset,l:CanvasLayer):ZoneId=city(p,l)?.let{UtilityElements.zone(it.option)}?:ZoneId.systemDefault()
    fun daytime(at:Instant,zone:ZoneId)=at.atZone(zone).hour in 6..17

    /** How a world clock writes the half of the day in these designs, or null for the usual way. */
    enum class Half{ NONE,SMALL }
    fun half(p:Preset,l:CanvasLayer):Half?=when(look(p)){
        HOME->if(cities(p).firstOrNull()?.id==l.id)Half.NONE else Half.SMALL
        LINES->Half.NONE
        else->null
    }
    private const val little=.52f
    fun pattern(half:Half?):CharSequence=when(half){
        null->HourStyle.worldPattern()
        Half.NONE->"h:mm"
        Half.SMALL->SpannableString("h:mm a").apply{setSpan(RelativeSizeSpan(little),4,length,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)}
    }
    /** The widest this clock can get at the paint's size. */
    fun widest(half:Half,full:Boolean,p:Paint)=p.measureText("00:00")+if(half==Half.SMALL && !full)p.measureText(" PM")*little else 0f
    /** The preview of a clock with a small half of the day, centered the way Android's clock is. */
    fun time(c:Canvas,r:RectF,at:Instant,zone:ZoneId,half:Half,full:Boolean,align:String,inset:Float,p:Paint){
        val local=at.atZone(zone)
        val main=local.format(DateTimeFormatter.ofPattern(if(full)"HH:mm" else "h:mm",Locale.getDefault()))
        val end=if(full || half!=Half.SMALL)"" else " "+local.format(DateTimeFormatter.ofPattern("a",Locale.getDefault()))
        val size=p.textSize;val wide=p.measureText(main)
        p.textSize=size*little;val rest=p.measureText(end);p.textSize=size
        p.textAlign=Paint.Align.LEFT
        val x=when(align){"Left"->r.left+inset;"Right"->r.right-inset-wide-rest;else->r.centerX()-(wide+rest)/2}
        val y=r.centerY()-(p.ascent()+p.descent())/2
        c.drawText(main,x,y,p)
        p.textSize=size*little;c.drawText(end,x+wide,y,p);p.textSize=size
    }

    fun offset(at:Instant,city:ZoneId,home:ZoneId):String{
        val minutes=(at.atZone(city).offset.totalSeconds-at.atZone(home).offset.totalSeconds)/60
        return if(minutes==0)"Local time" else (if(minutes>0)"+" else "−")+abs(minutes)/60+(if(minutes%60==0)"" else ":%02d".format(Locale.ROOT,abs(minutes)%60))+" h"
    }
    /** "Tomorrow, +6 h". */
    fun detail(at:Instant,city:ZoneId,home:ZoneId):String{
        val there=at.atZone(city).toLocalDate();val here=at.atZone(home).toLocalDate()
        val day=when{there>here->"Tomorrow";there<here->"Yesterday";else->"Today"}
        val gap=offset(at,city,home)
        return if(gap=="Local time")gap else "$day, $gap"
    }

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt().coerceIn(0,255),Color.red(ink),Color.green(ink),Color.blue(ink))

    /** The face under Android's hands. Returns the color those hands need. */
    fun hands(ink:Int,day:Boolean)=if(!day)ink else if(Color.red(ink)>128)Color.rgb(13,13,13) else Color.WHITE
    fun face(c:Canvas,r:RectF,ink:Int,day:Boolean){
        val d=min(r.width(),r.height());val u=d/100
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=if(day)ink else fade(ink,.09f);strokeCap=Paint.Cap.ROUND}
        c.drawCircle(r.centerX(),r.centerY(),d/2,p)
        val mark=hands(ink,day)
        repeat(12){i->
            val a=i*PI/6;val x=sin(a).toFloat();val y=-cos(a).toFloat()
            p.color=if(i%3==0)mark else fade(mark,.45f);p.strokeWidth=1.7f*u
            c.drawLine(r.centerX()+x*41*u,r.centerY()+y*41*u,r.centerX()+x*45*u,r.centerY()+y*45*u,p)
        }
    }

    fun draw(ctx:Context,c:Canvas,r:RectF,option:String,preset:Preset,at:Instant,home:ZoneId=ZoneId.systemDefault()){
        val size=SizeForms.Size.valueOf(option.substringAfterLast(' '))
        val unit=min(r.width()/size.width,r.height()/size.height)
        val cities=cities(preset)
        if(unit<=0 || cities.isEmpty())return
        val l=cities.first()
        c.save()
        c.translate(r.left,r.top);c.scale(unit,unit)
        Card(c,r.width()/unit,r.height()/unit,size,cities,at,home,WidgetFonts.detail(ctx,l,400),WidgetFonts.detail(ctx,l,600),WidgetFonts.detail(ctx,l,700)).draw(option.substringBeforeLast(' '))
        c.restore()
    }

    private class Card(c:Canvas,w:Float,h:Float,size:SizeForms.Size,val cities:List<CanvasLayer>,val at:Instant,val home:ZoneId,plain:Typeface,medium:Typeface,bold:Typeface):CardText(c,w,h,size,plain,medium,bold){
        private fun ink(i:Int)=cities[i].let{val k=Color.parseColor(it.color);Color.argb(it.opacity*255/100,Color.red(k),Color.green(k),Color.blue(k))}
        private val lead=ink(0)
        private fun shown(i:Int)=i<cities.size && shown(cities[i])
        private fun zone(i:Int)=UtilityElements.zone(cities[i].option)
        private fun words(i:Int,s:String,x:Float,y:Float,z:Float,room:Float,align:Paint.Align,loud:Boolean=false){
            if(shown(i))put(line(s,z,if(loud)medium else plain,if(loud)ink(i) else fade(ink(i),.64f)),sx(x),sy(y),sx(room),align)}
        private fun name(i:Int,x:Float,y:Float,z:Float,room:Float,loud:Boolean=false,align:Paint.Align=Paint.Align.CENTER){if(shown(i))words(i,WorldCities.name(cities[i]),x,y,z,room,align,loud)}
        private fun detail(i:Int,x:Float,y:Float,z:Float,room:Float,align:Paint.Align=Paint.Align.CENTER){if(shown(i))words(i,detail(at,zone(i),home),x,y,z,room,align)}
        private fun gap(i:Int,x:Float,y:Float,z:Float,room:Float){if(shown(i))words(i,offset(at,zone(i),home),x,y,z,room,Paint.Align.LEFT)}
        private fun rule(x:Float,y:Float,right:Float){p.style=Paint.Style.FILL;p.color=fade(lead,.13f);c.drawRect(sx(x),sy(y)-.5f,sx(right),sy(y)+.5f,p)}
        private fun wall(x:Float,y:Float,bottom:Float){p.style=Paint.Style.FILL;p.color=fade(lead,.13f);c.drawRect(sx(x)-.5f,sy(y),sx(x)+.5f,sy(bottom),p)}

        /** Midnight to midnight, lightest at noon, with a dot for the time there. */
        private fun daylight(i:Int,x:Float,y:Float,width:Float,tall:Float){
            if(!shown(i))return
            val left=sx(x);val right=sx(x+width);val m=sy(y);val k=ink(i)
            p.style=Paint.Style.FILL;p.color=k
            p.shader=LinearGradient(left,0f,right,0f,intArrayOf(fade(k,.1f),fade(k,.1f),fade(k,.53f),fade(k,.84f),fade(k,.53f),fade(k,.1f),fade(k,.1f)),
                floatArrayOf(0f,.2f,.34f,.5f,.68f,.82f,1f),Shader.TileMode.CLAMP)
            c.drawRoundRect(left,m-tall/2,right,m+tall/2,tall/2,tall/2,p)
            p.shader=null
            val now=at.atZone(zone(i)).toLocalTime().toSecondOfDay()/86400f
            val dot=(left+(right-left)*now).coerceIn(left+tall*.5f,right-tall*.5f)
            p.color=if(Color.red(k)>128)Color.rgb(13,13,13) else Color.WHITE;c.drawCircle(dot,m,tall*.97f,p)
            p.color=k;c.drawCircle(dot,m,tall*.57f,p)
        }

        fun draw(look:String)=when(look){
            HOME->when(size){
                SizeForms.Size.Short->{name(0,53f,77f,14f,92f);wall(106f,24f,84f);name(1,143f,46f,12f,66f);name(2,143f,92f,12f,66f)}
                SizeForms.Size.Square->{name(0,90f,94f,16f,152f);rule(16f,120f,164f);name(1,47f,161f,12f,80f);name(2,133f,161f,12f,80f)}
                SizeForms.Size.Row->{name(0,88f,86f,15f,150f);wall(172f,24f,84f);name(1,223f,72f,14f,90f);name(2,317f,72f,14f,90f)}
                SizeForms.Size.Wide->{name(0,185f,118f,18f,320f);rule(20f,140f,350f);name(1,102f,194f,15f,155f);name(2,268f,194f,15f,155f)}
                SizeForms.Size.Large->{
                    name(0,185f,52f,24f,320f,true)
                    words(0,at.atZone(zone(0)).format(DateTimeFormatter.ofPattern("EEEE, MMMM d",Locale.getDefault())),185f,224f,18f,320f,Paint.Align.CENTER)
                    rule(24f,262f,346f);if(shown(2))wall(185f,290f,400f)
                    for(i in 1..2){val x=if(i==1)99f else 271f;name(i,x,300f,18f,160f,true);detail(i,x,393f,14f,160f)}
                }
            }
            DIALS->when(size){
                SizeForms.Size.Short->{name(0,48f,93f,12f,78f);name(1,132f,93f,12f,78f)}
                SizeForms.Size.Square->{name(0,48f,97f,12f,78f);name(1,132f,97f,12f,78f);if(shown(2))rule(16f,112f,164f);name(2,20f,137f,15f,86f,true,Paint.Align.LEFT)
                    gap(2,20f,157f,13f,86f)}
                SizeForms.Size.Row->for(i in 0..2)name(i,64f+i*121,94f,14f,112f)
                SizeForms.Size.Wide->for(i in 0..2)name(i,68f+i*117,155f,17f,112f,true)
                SizeForms.Size.Large->{name(0,185f,233f,22f,320f,true);for(i in 1..2){val x=if(i==1)100f else 270f;name(i,x,389f,17f,160f,true);detail(i,x,411f,14f,160f)}}
            }
            else->when(size){
                SizeForms.Size.Short->for(i in 0..1){name(i,16f,27f+i*48,15f,84f,true,Paint.Align.LEFT);daylight(i,16f,47f+i*48,148f,6f)}
                SizeForms.Size.Square->for(i in 0..2){name(i,16f,27f+i*54,15f,84f,true,Paint.Align.LEFT);daylight(i,16f,48f+i*54,148f,6f)}
                SizeForms.Size.Row->for(i in 0..2){name(i,22f+i*116,30f,14f,94f,false,Paint.Align.LEFT);daylight(i,22f+i*116,82f,94f,6f)}
                SizeForms.Size.Wide->for(i in 0..2){name(i,22f,36f+i*64,20f,210f,true,Paint.Align.LEFT);daylight(i,22f,61f+i*64,326f,8f)}
                SizeForms.Size.Large->for(i in 0..2){name(i,24f,56f+i*130,24f,180f,true,Paint.Align.LEFT);detail(i,24f,82f+i*130,15f,180f,Paint.Align.LEFT);daylight(i,24f,116f+i*130,322f,10f)}
            }
        }
    }
}

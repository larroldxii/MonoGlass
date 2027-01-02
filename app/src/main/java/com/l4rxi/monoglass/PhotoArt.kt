package com.l4rxi.monoglass

import android.graphics.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.min

/** The sized photo layouts. [SizeForms] names the look and size in the photo's option, and the words come from the caption. */
internal object PhotoArt {
    fun option(look:String,size:SizeForms.Size)="$look ${size.name}"
    private val options=listOf("Full","Print","Date").flatMap{look->SizeForms.Size.entries.map{option(look,it)}}.toSet()
    fun supports(option:String)=option in options
    private const val paper=0xfff4f1ea.toInt()
    private const val pencil=0xff1a1a1a.toInt()

    /** [photo] draws the picture into a box with a corner radius, both in pixels, or is null until one is chosen. */
    fun draw(c:Canvas,r:RectF,option:String,title:String,ink:Int,radius:Float,plain:Typeface,medium:Typeface,bold:Typeface,
             today:LocalDate=LocalDate.now(),locale:Locale=Locale.getDefault(),photo:((RectF,Float)->Unit)?){
        val size=SizeForms.Size.valueOf(option.substringAfter(' '))
        val unit=min(r.width()/size.width,r.height()/size.height)
        if(unit<=0)return
        c.save()
        c.translate(r.left,r.top);c.scale(unit,unit)
        val card=Card(c,r.width()/unit,r.height()/unit,size,title,radius/unit,plain,medium,bold,today,locale,photo)
        when(option.substringBefore(' ')){"Full"->card.full();"Print"->card.print();else->card.date(ink)}
        c.restore()
    }

    private class Card(c:Canvas,w:Float,h:Float,size:SizeForms.Size,val title:String,val corner:Float,plain:Typeface,medium:Typeface,bold:Typeface,
                       val today:LocalDate,val locale:Locale,val photo:((RectF,Float)->Unit)?):CardText(c,w,h,size,plain,medium,bold){
        private val white=Color.WHITE
        private val pale=Color.argb(228,255,255,255)
        private fun show(pattern:String)=today.format(DateTimeFormatter.ofPattern(pattern,locale))
        private fun box(x:Float,y:Float,right:Float,bottom:Float,round:Float,quiet:Int=Color.rgb(42,42,42),words:Int=Color.rgb(190,190,190)){
            val area=RectF(x,y,right,bottom)
            if(photo!=null){photo.invoke(area,round);return}
            p.style=Paint.Style.FILL;p.color=quiet;c.drawRoundRect(area,round,round,p)
            put(line("Choose photo",15f,medium,words),area.centerX(),area.centerY(),area.width()-12,Paint.Align.CENTER)
        }
        private fun shade(top:Int,bottom:Int,from:Float){
            p.style=Paint.Style.FILL
            p.color=Color.BLACK
            p.shader=LinearGradient(0f,h*from,0f,h,top,bottom,Shader.TileMode.CLAMP)
            c.drawRoundRect(0f,0f,w,h,corner,corner,p)
            p.shader=null
        }
        fun full(){
            box(0f,0f,w,h,corner)
            if(photo==null)return
            shade(Color.TRANSPARENT,Color.argb(170,0,0,0),.42f)
            val day=show("MMMM d")
            val (top,name,sub)=when(size){SizeForms.Size.Short->Triple(66f,16f,0f);SizeForms.Size.Square->Triple(118f,17f,14f);SizeForms.Size.Row->Triple(48f,19f,14f)
                SizeForms.Size.Wide->Triple(140f,23f,16f);SizeForms.Size.Large->Triple(334f,28f,18f)}
            center(sy(top),h-sy(top),if(size==SizeForms.Size.Large)15f else 12f,*listOfNotNull(line(title,name,medium,white),if(sub>0)line(day,sub,plain,pale) else null).toTypedArray())
        }
        fun print(){
            p.style=Paint.Style.FILL;p.color=paper;c.drawRoundRect(0f,0f,w,h,corner,corner,p)
            val soft=Color.rgb(107,107,107);val blank=Color.rgb(222,218,208)
            fun beside(pad:Float,width:Float,name:Float,sub:Float,day:String){
                box(pad,pad,pad+width,h-pad,4f,blank,soft)
                val left=pad+width;val room=w-left-18
                stack((left+w)/2,0f,h,room,11f,Paint.Align.CENTER,wrapped(listOf(line(title,name,medium,pencil),line(day,sub,plain,soft)),room))
            }
            fun above(pad:Float,border:Float,name:Float,sub:Float){
                box(pad,pad,w-pad,h-border,4f,blank,soft)
                center(h-border,border,10f,*listOfNotNull(line(title,name,medium,pencil),if(sub>0)line(show("MMMM d"),sub,plain,soft) else null).toTypedArray())
            }
            when(size){
                SizeForms.Size.Short->beside(9f,min(h-18,w*.52f),16f,13f,show("MMM d"))
                SizeForms.Size.Square->above(10f,40f,16f,0f)
                SizeForms.Size.Row->beside(10f,w*.54f,19f,15f,show("MMMM d"))
                SizeForms.Size.Wide->above(12f,46f,19f,0f)
                SizeForms.Size.Large->above(14f,84f,24f,16f)
            }
        }
        private fun day(size:Float,ink:Int)=line(today.dayOfMonth.toString(),size,bold,ink)
        private fun grouped(x:Float,y:Float,right:Float,bottom:Float,cap:Float,type:Float,option:String,ink:Int,soft:Float){
            val top=(y+bottom-cap)/2
            MonthArt.draw(c,RectF(x,top,right,top+cap),option,ink,type,"Center",plain,medium,bold,java.time.DayOfWeek.SUNDAY,today,locale,soft)
        }
        fun date(ink:Int){
            val soft=Color.argb((Color.alpha(ink)*.64f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))
            when(size){
                SizeForms.Size.Short,SizeForms.Size.Square->{
                    box(0f,0f,w,h,corner)
                    if(photo==null)return
                    shade(Color.argb(107,0,0,0),Color.argb(107,0,0,0),0f)
                    if(size==SizeForms.Size.Short)grouped(12f,0f,w-12,h,52f,20f,MonthArt.SHORT,white,.9f)
                    else center(0f,h,19f,line(show("EEEE"),17f,medium,white),day(100f,white),line(show("MMMM"),17f,plain,pale))
                }
                SizeForms.Size.Row->{
                    box(8f,8f,w*.5f,h-8,8f)
                    grouped(w*.5f+14,0f,w-14,h,53f,18f,MonthArt.NAMES,ink,.64f)
                }
                SizeForms.Size.Wide->{
                    val right=min(h-10,w*.56f)
                    box(10f,10f,right,h-10,8f)
                    stack((right+w)/2,0f,h,w-right-24,22f,Paint.Align.CENTER,listOf(line(show("EEEE"),20f,medium,ink),day(112f,ink),line(show("MMMM"),18f,plain,soft)))
                }
                SizeForms.Size.Large->{
                    box(12f,12f,w-12,sy(282f),8f)
                    grouped(20f,sy(282f),w-20,h,88f,24f,MonthArt.YEAR,ink,.64f)
                }
            }
        }
    }
}

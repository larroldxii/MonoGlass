package com.l4rxi.monoglass

import android.graphics.*
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.*

/**
 * The sized countdown layouts. One drawing holds the number, title and date, because they are centered as a group
 * and Fill swaps their colors partway through a letter. [SizeForms] names the look and size in the layer's option.
 */
internal object CountdownArt {
    const val PLAIN="Days until"
    private const val FILL="Fill"
    fun option(look:String,size:SizeForms.Size)="$look ${size.name}"
    private val options=listOf("Number","Ring","Fill").flatMap{look->SizeForms.Size.entries.map{option(look,it)}}.toSet()
    fun supports(option:String)=option in options

    class Words(val number:String,val unit:String,val long:String,val title:String,val short:String,val full:String,val named:String,val start:String,val part:Float)
    fun words(target:String,start:String,title:String,today:LocalDate=LocalDate.now(),sample:Boolean=false,locale:Locale=Locale.getDefault()):Words{
        val date=runCatching{LocalDate.parse(target.trim())}.getOrNull()?:return Words("Set date","","",title,"","",title,"",0f)
        val begin=runCatching{LocalDate.parse(start)}.getOrDefault(today)
        val days=ChronoUnit.DAYS.between(today,date)
        fun show(d:LocalDate,pattern:String)=d.format(DateTimeFormatter.ofPattern(pattern,locale))
        val unit=if(days<=0)"" else if(days==1L)"day" else "days"
        // A gallery sample starts today, which would show an empty gauge.
        val part=if(sample && begin>=today).6f else EditionArt.progress(begin,date,today)
        return Words(when{days<0->"Done";days==0L->"Today";else->days.toString()},unit,if(unit.isEmpty())"" else "$unit to go",title,
            show(date,"MMM d"),show(date,"EEEE, MMMM d"),if(unit.isEmpty() || title.isBlank())title.ifBlank{if(unit.isEmpty())"" else "$unit to go"} else "$unit to $title",show(begin,"MMM d"),part)
    }

    fun draw(c:Canvas,r:RectF,option:String,words:Words,ink:Int,heading:Int,radius:Float,grow:Float,plain:Typeface,medium:Typeface,bold:Typeface){
        val look=option.substringBefore(' ')
        val size=SizeForms.Size.valueOf(option.substringAfter(' '))
        val unit=min(r.width()/size.width,r.height()/size.height)
        if(unit<=0)return
        c.save()
        c.translate(r.left,r.top);c.scale(unit,unit)
        val w=r.width()/unit;val h=r.height()/unit
        fun fade(color:Int,f:Float)=Color.argb((Color.alpha(color)*f).toInt(),Color.red(color),Color.green(color),Color.blue(color))
        if(look==FILL){
            val content=Content(c,w,h,size,words,grow,plain,medium,bold)
            content.fill(ink,heading,fade(ink,.64f))
            if(words.part>0){
                c.save()
                c.clipPath(Path().apply{addRoundRect(0f,0f,w,h,radius/unit,radius/unit,Path.Direction.CW)})
                if(size==SizeForms.Size.Square || size==SizeForms.Size.Large)c.clipRect(0f,h*(1-words.part),w,h) else c.clipRect(0f,0f,w*words.part,h)
                c.drawColor(ink)
                val paper=if(Color.red(ink)>128)Color.rgb(13,13,13) else Color.WHITE
                content.fill(paper,paper,fade(paper,.68f))
                c.restore()
            }
        }else{
            val content=Content(c,w,h,size,words,grow,plain,medium,bold)
            if(look=="Ring")content.ring(ink,heading,fade(ink,.64f),fade(ink,.13f)) else content.number(ink,heading,fade(ink,.64f),fade(ink,.13f))
        }
        c.restore()
    }

    private class Content(c:Canvas,w:Float,h:Float,size:SizeForms.Size,val words:Words,val grow:Float,plain:Typeface,medium:Typeface,bold:Typeface):CardText(c,w,h,size,plain,medium,bold){
        private fun big(size:Float,color:Int)=Line(words.number,size*grow,bold,color)
        private fun numberBeside(size:Float,share:Float,space:Float,top:Float,height:Float,gap:Float,ink:Int,lines:List<Line>){
            val number=big(size,ink)
            val fit=sized(number,w*share)
            set(number,fit);val wide=p.measureText(number.text)
            val left=beside(wide,space,top,height,gap,lines)
            put(number,left,top+height/2,wide+1,Paint.Align.LEFT)
        }
        private fun bar(y:Float,tall:Float,ink:Int,track:Int){
            val left=sx(20f);val right=w-left
            p.style=Paint.Style.FILL
            p.color=track;c.drawRoundRect(left,y-tall/2,right,y+tall/2,tall/2,tall/2,p)
            p.color=ink;if(words.part>0)c.drawRoundRect(left,y-tall/2,left+max(tall,(right-left)*words.part),y+tall/2,tall/2,tall/2,p)
        }
        private fun row(ink:Int,heading:Int,soft:Int,face:Typeface)=numberBeside(78f,.36f,22f,0f,h,13f,ink,
            listOf(line(words.named,20f,medium,heading),line(words.full,16f,face,soft)))

        fun number(ink:Int,heading:Int,soft:Int,track:Int){
            when(size){
                SizeForms.Size.Short->numberBeside(70f,if(words.unit.isEmpty()).56f else .52f,15f,0f,h,11f,ink,listOf(line(words.unit,19f,medium,ink),line(words.short,15f,plain,soft)))
                SizeForms.Size.Square->center(0f,h,19f,line(words.title,17f,medium,heading),big(92f,ink),line(words.unit.ifEmpty{words.short},17f,plain,soft))
                SizeForms.Size.Row->row(ink,heading,soft,plain)
                SizeForms.Size.Wide->{
                    numberBeside(136f,.5f,28f,0f,sy(172f),14f,ink,listOf(line(words.title,23f,medium,heading),line(words.long,17f,plain,soft),line(words.short,17f,plain,soft)))
                    bar(sy(187f),8f,ink,track)
                }
                SizeForms.Size.Large->{
                    center(0f,sy(350f),34f,line(words.title,26f,medium,heading),big(236f,ink),line(words.long,20f,plain,soft))
                    bar(sy(368f),10f,ink,track)
                    put(line(words.start,15f,plain,soft),sx(20f),sy(398f),w*.4f,Paint.Align.LEFT)
                    put(line(words.short,15f,medium,ink),w-sx(20f),sy(398f),w*.4f,Paint.Align.RIGHT)
                }
            }
        }
        private fun circle(x:Float,y:Float,d:Float,stroke:Float,ink:Int,track:Int){
            val box=RectF(x-(d-stroke)/2,y-(d-stroke)/2,x+(d-stroke)/2,y+(d-stroke)/2)
            p.style=Paint.Style.STROKE;p.strokeWidth=stroke;p.strokeCap=Paint.Cap.ROUND
            p.color=track;c.drawOval(box,p)
            p.color=ink;if(words.part>0)c.drawArc(box,-90f,360*words.part,false,p)
        }
        private fun inside(x:Float,y:Float,d:Float,number:Float,type:Float,gap:Float,ink:Int,soft:Int)=
            stack(x,y-d/2,d,d*.68f,gap,Paint.Align.CENTER,listOfNotNull(big(number,ink),if(type>0)line(words.unit,type,plain,soft) else null))
        fun ring(ink:Int,heading:Int,soft:Int,track:Int){
            val there=if(words.unit.isEmpty())"" else "${(words.part*100).roundToInt()}% there"
            when(size){
                SizeForms.Size.Short->{
                    val x=beside(76f,14f,0f,h,10f,listOf(line(words.title,17f,medium,heading),line(words.short,14f,plain,soft)))+38
                    circle(x,h/2,76f,8f,ink,track);inside(x,h/2,76f,28f,0f,0f,ink,soft)
                }
                SizeForms.Size.Square->{circle(w/2,h/2,148f,14f,ink,track);inside(w/2,h/2,148f,56f,15f,11f,ink,soft)}
                SizeForms.Size.Row->{
                    val x=beside(80f,20f,0f,h,12f,listOf(line(words.title,21f,medium,heading),line(words.full,16f,plain,soft)))+40
                    circle(x,h/2,80f,8f,ink,track);inside(x,h/2,80f,30f,0f,0f,ink,soft)
                }
                SizeForms.Size.Wide->{
                    val x=sx(108f);circle(x,h/2,172f,15f,ink,track);inside(x,h/2,172f,64f,17f,13f,ink,soft)
                    val left=x+96;val room=w-left-sx(14f);stack((left+w-sx(6f))/2,0f,h,room,16f,Paint.Align.CENTER,
                        wrapped(listOf(line(words.title,23f,medium,heading),line(words.short,17f,plain,soft),line(there,17f,plain,soft)),room))
                }
                SizeForms.Size.Large->{
                    circle(w/2,sy(160f),256f,20f,ink,track);inside(w/2,sy(160f),256f,112f,22f,18f,ink,soft)
                    center(sy(296f),sy(130f),18f,line(words.title,26f,medium,heading),line(words.full,18f,plain,soft))
                }
            }
        }
        fun fill(ink:Int,heading:Int,soft:Int){
            when(size){
                SizeForms.Size.Short->center(0f,h,13f,big(62f,ink),line(words.unit.ifEmpty{words.short},16f,medium,ink))
                SizeForms.Size.Square->center(0f,h,19f,line(words.title,17f,medium,heading),big(92f,ink),line(words.unit.ifEmpty{words.short},17f,medium,soft))
                SizeForms.Size.Row->row(ink,heading,soft,medium)
                SizeForms.Size.Wide->center(0f,h,22f,line(words.title,20f,medium,heading),big(128f,ink),line(words.long.ifEmpty{words.short},17f,medium,soft))
                SizeForms.Size.Large->center(0f,h,38f,line(words.title,26f,medium,heading),big(236f,ink),line(words.long.ifEmpty{words.short},20f,medium,soft))
            }
        }
    }
}

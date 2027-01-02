package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.*

internal object SignatureArt {
    private val hills by lazy { landscape(0) }

    private val sky by lazy { landscape(0,moon=false) }
    fun scene(c:Canvas,r:RectF,p:Preset,scale:Float,opacity:Int,weather:Boolean=false) {
        val hills=if(weather)sky else this.hills
        val factor=max(r.width()/hills.width,r.height()/hills.height)
        val dx=hills.width*factor/2
        val dy=min(hills.height*factor/2,r.height()*.64f)
        c.clipPath(GlassEffects.shape(r,"Rounded",p.radius*scale))
        val light=QuickStyles.light(p.glassStyle)
        val paint=Paint(Paint.FILTER_BITMAP_FLAG).apply {
            alpha=opacity*(if(light)60 else 190)/100
            if(p.glassStyle=="Clear")alpha=0
        }
        c.drawBitmap(hills,null,RectF(r.centerX()-dx,r.top,r.centerX()+dx,r.top+2*dy),paint)
    }

    fun index(ctx:Context,c:Canvas,r:RectF,color:Int,time:LocalTime) {
        val radius=min(r.width(),r.height())/2
        c.translate(r.centerX(),r.centerY())
        fun draw(id:Int,angle:Float){
            val d=ctx.getDrawable(id)?.mutate() ?: return
            d.setTint(color)
            val size=radius.roundToInt()
            d.setBounds(-size,-size,size,size)
            c.save()
            c.rotate(angle)
            d.draw(c)
            c.restore()
        }
        draw(R.drawable.index_dial,0f)
        draw(R.drawable.analog_hour,(time.hour%12)*30f+time.minute*.5f)
        draw(R.drawable.analog_minute,time.minute*6f)
    }

    fun precision(c:Canvas,r:RectF,color:Int,part:Float?,face:Typeface,show:Boolean){
        val radius=min(r.width(),r.height())*.485f
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            strokeWidth=radius*.029f
            strokeCap=Paint.Cap.ROUND
            textAlign=Paint.Align.CENTER
            textSize=radius*.57f
            typeface=face
            this.color=color
        }
        val count=part?.let{(it*100).roundToInt().coerceIn(0,100)}
        c.translate(r.centerX(),r.centerY())
        c.save()
        repeat(100){i->
            paint.alpha=if(i<(count?:0)) Color.alpha(color) else Color.alpha(color)/5
            c.drawLine(0f,-radius,0f,-radius*.86f,paint)
            c.rotate(3.6f)
        }
        c.restore()
        paint.color=color
        if(show)c.drawText(count?.let{"$it%"}?:"—",0f,-(paint.ascent()+paint.descent())/2,paint)
    }

    /** Just the weekday letters and dates, for widgets that already name the month. */
    const val DAYS="Month days"
    fun days(c:Canvas,r:RectF,color:Int,face:Typeface,start:java.time.DayOfWeek)=
        paper(c,RectF(r.left,r.bottom-r.height()/.82f,r.right,r.bottom),color,face,start,titled=false)

    fun paper(c:Canvas,r:RectF,color:Int,face:Typeface,start:java.time.DayOfWeek=java.time.DayOfWeek.MONDAY,heading:Typeface?=null,titled:Boolean=true){
        val date=LocalDate.now()
        val first=date.withDayOfMonth(1)
        val offset=(first.dayOfWeek.value-start.value+7)%7
        val weeks=(offset+date.lengthOfMonth()+6)/7
        val width=r.width()/7
        val height=r.height()*.82f/(weeks+1)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            this.color=color
            typeface=face
            textSize=min(r.height()*.102f,r.width()*.073f)
        }
        val locale=Locale.getDefault()
        val month=date.month.getDisplayName(TextStyle.FULL,locale)
        paint.textSize*=min(1f,r.width()*.73f/paint.measureText(month).coerceAtLeast(1f))
        if(heading!=null)paint.typeface=heading
        if(titled)c.drawText(month,r.left+width*.2f,r.top+r.height()*.115f,paint)
        paint.typeface=face
        if(heading!=null)paint.alpha=Color.alpha(color)*66/100
        paint.textAlign=Paint.Align.RIGHT
        if(titled)c.drawText(date.year.toString(),r.right-width*.2f,r.top+r.height()*.115f,paint)
        paint.textSize=min(width*.46f,height*.57f)
        paint.textAlign=Paint.Align.CENTER
        repeat((weeks+1)*7){i->
            val day=first.plusDays((i-7-offset).toLong())
            val x=r.left+width*(i%7+.5f)
            val y=r.top+r.height()*.18f+height*(i/7+.5f)
            paint.color=color
            if(i<7 || day.month!=date.month)paint.alpha=Color.alpha(color)*(if(i<7)7 else 4)/10
            else if(day==date){
                c.drawCircle(x,y,min(width,height)*.47f,paint)
                paint.color=if(Color.red(color)>128)Color.BLACK else Color.WHITE
                paint.alpha=Color.alpha(color)
            }
            val label=if(i<7)day.dayOfWeek.getDisplayName(TextStyle.NARROW,locale) else day.dayOfMonth.toString()
            c.drawText(label,x,y-(paint.ascent()+paint.descent())/2,paint)
        }
    }

    fun curve(c:Canvas,r:RectF,color:Int,hours:List<ForecastPoint>,face:Typeface=Typeface.DEFAULT){
        val step=r.width()/hours.size
        val low=hours.minOf{it.degrees}
        val high=hours.maxOf{it.degrees}
        fun x(i:Int)=r.left+(i+.5f)*step
        fun y(i:Int)=r.top+r.height()*(if(high==low).21f else .075f+.27f*(high-hours[i].degrees)/(high-low))
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            this.color=color
            typeface=face
            textSize=min(step*.30f,r.height()*.135f)
            textAlign=Paint.Align.CENTER
            strokeWidth=min(step,r.height())*.035f
            style=Paint.Style.STROKE
        }
        val path=Path()
        path.moveTo(x(0),y(0))
        for(i in 1 until hours.size){
            val mid=x(i)-step/2
            path.cubicTo(mid,y(i-1),mid,y(i),x(i),y(i))
        }
        c.drawPath(path,paint)
        paint.style=Paint.Style.FILL
        hours.forEachIndexed { i,hour->
            c.drawCircle(x(i),y(i),paint.strokeWidth*1.8f,paint)
            c.drawText("${hour.degrees}°",x(i),r.top+r.height()*.544f,paint)
            c.drawText(hour.time,x(i),r.top+r.height()*.95f,paint)
            c.save()
            c.translate(x(i),r.top+r.height()*.714f)
            val unit=min(step*.026f,r.height()*.011f)
            c.scale(unit,unit)
            symbol(c,hour.code,color)
            c.restore()
        }
    }

    fun symbol(c:Canvas,code:Int,color:Int){
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            this.color=color
            style=Paint.Style.STROKE
            strokeWidth=1.5f
            strokeCap=Paint.Cap.ROUND
        }
        if(code<=1){
            c.drawCircle(0f,0f,5f,p)
            repeat(8){c.drawLine(0f,-8f,0f,-10f,p);c.rotate(45f)}
            return
        }
        val cloud=Path().apply {
            moveTo(-6f,3f)
            cubicTo(-13f,3f,-12f,-6f,-6f,-5f)
            cubicTo(-4f,-13f,6f,-11f,6f,-5f)
            cubicTo(13f,-5f,12f,3f,6f,3f)
            close()
        }
        c.drawPath(cloud,p)
        when(code){
            45,48->c.drawLine(-7f,7f,7f,7f,p)
            in 71..77,85,86->for(i in -1..1)c.drawCircle(i*6f,7f,.8f,p)
            in 95..99->c.drawPath(Path().apply{moveTo(2f,4f);lineTo(-2f,7f);lineTo(2f,7f);lineTo(-1f,11f)},p)
            in 51..82->for(i in -1..1)c.drawLine(i*6f,6f,i*6f-1,9f,p)
        }
    }
}

/** [time] is ready to show. [short] fits the narrow hourly columns. */
internal data class ForecastPoint(val time:String,val degrees:Int,val code:Int,val short:String=time.substringBefore(":")){
    companion object{
        fun of(raw:String,degrees:Int,code:Int,full:Boolean)=ForecastPoint(HourStyle.hour(raw,full),degrees,code,HourStyle.tiny(raw,full))
    }
}

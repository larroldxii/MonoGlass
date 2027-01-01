package com.l4rxi.monoglass

import android.graphics.*
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.*

internal object NocturneArt {
    const val surface="Nocturne"

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt().coerceIn(0,255),Color.red(ink),Color.green(ink),Color.blue(ink))
    private fun white(a:Float)=Color.argb(a.roundToInt().coerceIn(0,255),255,255,255)
    private fun centered(c:Canvas,s:String,x:Float,y:Float,p:Paint)=c.drawText(s,x,y-(p.ascent()+p.descent())/2,p)

    /** Black glass lit by one soft source above. Highlight sets the light and border sets the rim. */
    fun panel(c:Canvas,r:RectF,radius:Float,scale:Float,p:Preset){
        val outline=p.finish.outline(r,radius,scale)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        val alpha=p.opacity*255/100
        fun gray(n:Int)=Color.argb(alpha,n,n,n)
        paint.shader=LinearGradient(0f,r.top,0f,r.bottom,intArrayOf(gray(25),gray(11),gray(5)),
            floatArrayOf(0f,.42f,1f),Shader.TileMode.CLAMP)
        c.drawPath(outline,paint)
        val light=p.highlight*p.opacity/10000f
        if(light>0f){
            // The source sits outside the panel, so there is no visible hot spot or reflection edge.
            paint.shader=RadialGradient(r.left+r.width()*.26f,r.top-r.height()*.35f,max(r.width(),r.height())*.95f,
                intArrayOf(white(62*light),white(20*light),Color.TRANSPARENT),floatArrayOf(0f,.52f,1f),Shader.TileMode.CLAMP)
            c.drawPath(outline,paint)
        }
    }

    fun rim(c:Canvas,r:RectF,radius:Float,scale:Float,p:Preset){
        if(p.borderWidth<=0 || p.border<=0)return
        val level=p.border/100f
        val width=(scale*p.borderWidth).coerceAtLeast(1f)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply{style=Paint.Style.STROKE}
        fun stroke(inset:Float,line:Float,vararg stops:Float){
            val b=RectF(r).apply{inset(inset,inset)}
            if(b.width()<=0 || b.height()<=0)return
            paint.strokeWidth=line
            paint.shader=LinearGradient(b.left,b.top,b.left+b.width()*.34f,b.bottom,
                stops.map{white(it*level)}.toIntArray(),floatArrayOf(0f,.3f,.72f,1f),Shader.TileMode.CLAMP)
            c.drawPath(p.finish.outline(b,(radius-inset).coerceAtLeast(0f),scale),paint)
        }
        stroke(width/2,width,205f,70f,34f,92f)
        stroke(width*2,width*1.6f,34f,8f,0f,10f)
    }

    /** Artwork meets the panel edges. It melts into the glass on wide cards and under text on square ones. */
    fun bleed(c:Canvas,r:RectF,card:RectF,radius:Float,scale:Float,p:Preset,art:Bitmap,opacity:Int){
        val full=r.width()>=card.width()*.9f
        c.save()
        c.clipPath(p.finish.outline(card,radius,scale))
        c.saveLayer(r,null)
        val z=max(r.width()/art.width,r.height()/art.height)
        val w=art.width*z/2
        val h=art.height*z/2
        c.drawBitmap(art,null,RectF(r.centerX()-w,r.centerY()-h,r.centerX()+w,r.centerY()+h),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{alpha=opacity*255/100})
        val paint=Paint(Paint.DITHER_FLAG)
        if(full){
            paint.shader=LinearGradient(0f,r.top,0f,r.bottom,
                intArrayOf(0x22000000,0x33000000,0xD9000000.toInt(),0xF5000000.toInt()),
                floatArrayOf(0f,.28f,.62f,1f),Shader.TileMode.CLAMP)
            c.drawRect(r,paint)
        }else{
            paint.shader=LinearGradient(r.left,0f,r.right,0f,
                intArrayOf(Color.BLACK,Color.BLACK,0x66000000,Color.TRANSPARENT),
                floatArrayOf(0f,.5f,.8f,1f),Shader.TileMode.CLAMP)
            paint.xfermode=PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            c.drawRect(r,paint)
        }
        c.restore()
        c.restore()
        rim(c,card,radius,scale,p)
    }

    /** The whole card is the meter. */
    fun level(c:Canvas,r:RectF,radius:Float,scale:Float,p:Preset,ink:Int,part:Float){
        val x=r.left+r.width()*part.coerceIn(0f,1f)
        if(x<=r.left)return
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        c.save()
        c.clipPath(p.finish.outline(r,radius,scale))
        paint.shader=LinearGradient(r.left,0f,x,0f,fade(ink,.05f),fade(ink,.25f),Shader.TileMode.CLAMP)
        c.drawRect(r.left,r.top,x,r.bottom,paint)
        if(part<1f){
            paint.shader=LinearGradient(0f,r.top,0f,r.bottom,
                intArrayOf(fade(ink,.95f),fade(ink,.6f),fade(ink,.16f)),null,Shader.TileMode.CLAMP)
            c.drawRect(x-max(1f,scale*1.25f),r.top,x,r.bottom,paint)
        }
        c.restore()
    }

    fun hours(c:Canvas,r:RectF,ink:Int,points:List<ForecastPoint>,face:Typeface,scale:Float){
        if(points.isEmpty())return
        val step=r.width()/points.size
        val tall=r.height()>step*2.7f
        val text=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            textAlign=Paint.Align.CENTER
            typeface=face
            textSize=min(min(step*.44f,r.height()*(if(tall).11f else .23f)),14f*scale)
        }
        val low=points.minOf{it.degrees}
        val high=points.maxOf{it.degrees}
        points.forEachIndexed{i,point->
            val x=r.left+(i+.5f)*step
            val tone=if(i==0)1f else .66f
            text.color=fade(ink,tone*.8f)
            centered(c,point.short,x,r.top+text.textSize*.62f,text)
            val icon=min(step*.70f,r.height()*(if(tall).2f else .36f))
            val y=r.top+r.height()*(if(tall).27f else .5f)
            val sky=when(point.code){
                0->"Clear";1,2,3->"Cloudy";45,48->"Fog";in 71..77,85,86->"Snow";in 95..99->"Thunderstorm";else->"Rain"
            }
            LumenArt.icon(c,RectF(x-icon/2,y-icon/2,x+icon/2,y+icon/2),fade(ink,tone),sky)
            text.color=fade(ink,if(i==0)1f else .86f)
            if(!tall){
                centered(c,"${point.degrees}°",x,r.bottom-text.textSize*.62f,text)
                return@forEachIndexed
            }
            val warmth=if(high==low).5f else (point.degrees-low).toFloat()/(high-low)
            val top=r.top+r.height()*(.70f-.16f*warmth)
            centered(c,"${point.degrees}°",x,top-text.textSize*.45f,text)
            val half=min(step*.16f,5f*scale)
            val bar=Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG).apply{
                shader=LinearGradient(0f,top,0f,r.bottom,fade(ink,tone*.9f),fade(ink,.06f),Shader.TileMode.CLAMP)
            }
            c.drawRoundRect(x-half,top+text.textSize*.55f,x+half,r.bottom,half,half,bar)
        }
    }

    /** Dates only. The month name belongs to the layout around it. */
    fun month(c:Canvas,r:RectF,ink:Int,face:Typeface,today:LocalDate=LocalDate.now(),locale:Locale=Locale.getDefault(),start:DayOfWeek=WeekFields.of(locale).firstDayOfWeek){
        val first=today.withDayOfMonth(1)
        val offset=(first.dayOfWeek.value-start.value+7)%7
        val rows=(offset+first.lengthOfMonth()+6)/7+1
        val w=r.width()/7
        val h=r.height()/rows
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{textAlign=Paint.Align.CENTER;typeface=face;textSize=min(w*.5f,h*.66f)}
        for(i in 0..6){
            p.color=fade(ink,.5f)
            centered(c,start.plus(i.toLong()).getDisplayName(TextStyle.NARROW,locale),r.left+(i+.5f)*w,r.top+h/2,p)
        }
        for(n in 1..first.lengthOfMonth()){
            val cell=offset+n-1
            val x=r.left+(cell%7+.5f)*w
            val y=r.top+(cell/7+1.5f)*h
            if(n==today.dayOfMonth){
                p.color=ink
                c.drawCircle(x,y,min(w,h)*.52f,p)
                p.color=if(Color.red(ink)>128)Color.BLACK else Color.WHITE
            }else p.color=fade(ink,if(n<today.dayOfMonth).42f else .95f)
            centered(c,n.toString(),x,y,p)
        }
    }

    /** This week in one row. A month grid needs more height than a single launcher cell. */
    /** One line of dates, for rows too short for weekday letters. */
    const val DATES="Week numbers"
    /** Weekday letters and dates in one type size. */
    const val EVEN="Week even"
    fun week(c:Canvas,r:RectF,ink:Int,face:Typeface,named:Boolean,today:LocalDate=LocalDate.now(),locale:Locale=Locale.getDefault(),
             start:DayOfWeek=WeekFields.of(locale).firstDayOfWeek,letters:Boolean=true,even:Boolean=false){
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=face}
        var left=r.left
        if(named){
            val width=r.height()*1.05f
            p.textSize=r.height()*.34f
            val month=today.month.getDisplayName(TextStyle.SHORT,locale)
            p.textSize*=min(1f,width*.86f/p.measureText(month).coerceAtLeast(1f))
            p.color=ink
            c.drawText(month,left,r.top+r.height()*.33f-(p.ascent()+p.descent())/2,p)
            p.textSize=r.height()*.21f
            p.color=fade(ink,.6f)
            c.drawText(today.year.toString(),left,r.top+r.height()*.71f-(p.ascent()+p.descent())/2,p)
            left+=width
        }
        val step=(r.right-left)/7
        val first=today.minusDays((today.dayOfWeek.value-start.value+7L)%7)
        p.textAlign=Paint.Align.CENTER
        for(i in 0..6){
            val day=first.plusDays(i.toLong())
            val x=left+(i+.5f)*step
            p.textSize=if(even)min(r.height()*.215f,step*.57f) else min(r.height()*.2f,step*.4f)
            p.color=fade(ink,if(day==today)1f else .55f)
            if(letters)centered(c,day.dayOfWeek.getDisplayName(TextStyle.NARROW,locale),x,r.top+r.height()*.2f,p)
            val y=r.top+r.height()*(if(letters).66f else .5f)
            if(!even)p.textSize=min(r.height()*(if(letters).27f else .5f),step*(if(letters).52f else .56f))
            if(day==today){
                p.color=ink
                c.drawCircle(x,y,min(r.height()*(if(even).25f else if(letters).29f else .5f),step*.49f),p)
                p.color=if(Color.red(ink)>128)Color.BLACK else Color.WHITE
            }else p.color=fade(ink,if(day<today).45f else .95f)
            centered(c,day.dayOfMonth.toString(),x,y,p)
        }
    }
}

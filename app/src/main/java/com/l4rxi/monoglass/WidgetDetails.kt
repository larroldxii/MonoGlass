package com.l4rxi.monoglass

import android.graphics.*
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.*

/** These decorations follow the layer bounds, including user edits and Fold transforms. */
internal object WidgetDetails {
    fun datePattern(option:String)=when(option){
        "Weekday"->"EEEE"
        "Month day"->"MMM d"
        "Short weekday"->"EEE"
        "Long date"->"MMMM d"
        TwoTone.DATE->"EEEE  MMMM d"
        "Short day"->"EEE d"
        "Full line"->"EEEE, MMMM d"
        "Day"->"d"
        "Month"->"MMMM"
        "Year"->"yyyy"
        else->"EEE, MMM d"
    }

    fun gauge(c:Canvas,r:RectF,ink:Int,part:Float?,face:Typeface,showValue:Boolean){
        val radius=min(r.width(),r.height())*.46f
        if(radius<=0)return
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            color=ink
            strokeWidth=radius*.095f
            strokeCap=Paint.Cap.ROUND
            style=Paint.Style.STROKE
        }
        val level=part?.coerceIn(0f,1f)
        c.translate(r.centerX(),r.centerY())
        val arc=RectF(-radius,-radius,radius,radius)
        p.alpha=Color.alpha(ink)/6
        c.drawArc(arc,135f,270f,false,p)
        p.color=ink
        if(level!=null)c.drawArc(arc,135f,270f*level,false,p)
        c.save()
        c.rotate(-135f)
        p.strokeWidth=radius*.025f
        repeat(25){i->
            p.alpha=Color.alpha(ink)/(if(i%4==0)2 else 4)
            c.drawLine(0f,-radius*.83f,0f,-radius*(if(i%4==0).68f else .76f),p)
            c.rotate(11.25f)
        }
        c.restore()
        if(showValue){
            p.color=ink
            p.style=Paint.Style.FILL
            p.typeface=face
            p.textAlign=Paint.Align.CENTER
            p.textSize=radius*.46f
            c.drawText(level?.let{"${(it*100).roundToInt()}%"}?:"—",0f,-(p.ascent()+p.descent())/2,p)
        }
    }

    fun condition(c:Canvas,r:RectF,ink:Int,field:String):RectF{
        val code=when(field){
            "Clear"->0
            "Cloudy"->3
            "Fog"->45
            "Rain","Drizzle"->61
            "Snow"->71
            "Thunderstorm"->95
            else->return r
        }
        val side=min(r.height()*.82f,r.width()*.245f)
        val gap=side*.32f
        val width=min(r.width()-side-gap,field.length*side*.4f)
        val left=r.centerX()-(side+gap+width)/2
        c.save()
        c.translate(left+side/2,r.centerY())
        c.scale(side/24,side/24)
        SignatureArt.symbol(c,code,ink)
        c.restore()
        return RectF(left+side+gap,r.top,left+side+gap+width,r.bottom)
    }

    fun metric(c:Canvas,r:RectF,ink:Int,label:String,face:Typeface=Typeface.DEFAULT):RectF {
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;alpha=Color.alpha(ink)/11}
        val radius=r.height()*.27f
        c.drawRoundRect(r,radius,radius,p)
        p.typeface=face
        p.color=ink
        p.alpha=Color.alpha(ink)*3/4
        p.textSize=min(r.height()*.195f,r.width()*.11f)
        p.textAlign=Paint.Align.CENTER
        p.letterSpacing=.08f
        val name=label.uppercase()
        p.textSize*=min(1f,r.width()*.88f/p.measureText(name).coerceAtLeast(1f))
        c.drawText(name,r.centerX(),r.top+r.height()*.315f,p)
        return RectF(r.left,r.top+r.height()*.37f,r.right,r.bottom-r.height()*.055f)
    }

    fun timeline(c:Canvas,r:RectF,ink:Int,size:Float,rows:List<String>,face:Typeface=Typeface.DEFAULT){
        if(rows.isEmpty())return
        val height=r.height()/rows.size
        val p=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;typeface=face}
        val radius=min(height*.105f,r.width()*.02f)
        val x=r.left+radius*1.5f
        p.strokeWidth=radius*.42f
        p.alpha=Color.alpha(ink)/4
        c.drawLine(x,r.top+height/2,x,r.bottom-height/2,p)
        val start=x+radius*3
        val timed=rows.map{it.split("  ",limit=2)}
        p.textSize=min(size*.84f,height*.40f)
        val longest=timed.filter{it.size==2}.maxOfOrNull{p.measureText(it.first())}?:0f
        val column=min(longest,r.width()*.39f)
        if(longest>0)p.textSize*=column/longest
        val stampSize=p.textSize
        timed.forEachIndexed{i,parts->
            val y=r.top+(i+.5f)*height
            p.color=ink
            p.alpha=Color.alpha(ink)/(if(i==0)1 else 2)
            c.drawCircle(x,y,radius,p)
            var left=start
            if(parts.size==2){
                p.textSize=stampSize
                c.drawText(parts.first(),left,y-(p.ascent()+p.descent())/2,p)
                left+=column+radius*2
            }
            p.color=ink
            p.textSize=min(size,height*.49f)
            val title=TextUtils.ellipsize(parts.last(),p,(r.right-left).coerceAtLeast(1f),TextUtils.TruncateAt.END)
            c.drawText(title.toString(),left,y-(p.ascent()+p.descent())/2,p)
        }
    }
}

package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.min
import kotlin.math.max

object GlassEffects {
    fun decorate(c:Canvas,r:RectF,radius:Float,scale:Float,p:Preset){
        if(p.glassStyle=="Clear"&&p.edgeGlow==0)return
        val clip=Path().apply{addRoundRect(r,radius,radius,Path.Direction.CW)}
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        c.save();c.clipPath(clip)
        if(p.highlight>0&&p.glassStyle!="Clear"){
            val a=p.highlight*110/100
            paint.shader=LinearGradient(r.left,r.top,r.right*.85f,r.top+r.height()*.58f,intArrayOf(Color.argb(a,255,255,255),Color.TRANSPARENT),null,Shader.TileMode.CLAMP)
            c.drawRect(r,paint);paint.shader=null
        }
        if(p.frost>0&&p.glassStyle!="Clear"){
            // Fixed seeded noise, not a wallpaper sample or real blur.
            val random=java.util.Random(81);val step=max(2f,scale*1.5f);val count=min(18000,(r.width()*r.height()/(step*step)).toInt())
            repeat(count){paint.color=if(random.nextBoolean())Color.argb(p.frost*22/100,255,255,255)else Color.argb(p.frost*24/100,0,0,0);c.drawPoint(r.left+random.nextFloat()*r.width(),r.top+random.nextFloat()*r.height(),paint)}
        }
        if(p.innerShade>0){
            val inset=min(r.width(),r.height())*.16f
            paint.style=Paint.Style.STROKE;paint.strokeWidth=inset*2
            paint.color=Color.argb(p.innerShade*180/100,0,0,0)
            paint.maskFilter=BlurMaskFilter(max(1f,inset*.65f),BlurMaskFilter.Blur.NORMAL)
            c.drawRoundRect(r,radius,radius,paint);paint.maskFilter=null;paint.style=Paint.Style.FILL
        }
        if(p.edgeGlow>0){
            val color=Color.parseColor(p.glowColor);paint.style=Paint.Style.STROKE
            for(i in 8 downTo 1){paint.strokeWidth=max(1f,scale*i*1.5f);paint.color=(color and 0xFFFFFF) or ((p.edgeGlow*(if(i==1)180 else 16)/100) shl 24);c.drawRoundRect(r,radius,radius,paint)}
        }
        c.restore()
    }
    fun shape(r:RectF,style:String,radius:Float):Path=Path().apply{
        when(style){
            "Circle"->{val d=min(r.width(),r.height())/2;addCircle(r.centerX(),r.centerY(),d,Path.Direction.CW)}
            "Oval"->addOval(r,Path.Direction.CW)
            "Diamond"->{moveTo(r.centerX(),r.top);lineTo(r.right,r.centerY());lineTo(r.centerX(),r.bottom);lineTo(r.left,r.centerY());close()}
            "Triangle"->{moveTo(r.centerX(),r.top);lineTo(r.right,r.bottom);lineTo(r.left,r.bottom);close()}
            "Rectangle"->addRect(r,Path.Direction.CW)
            else->addRoundRect(r,radius,radius,Path.Direction.CW)
        }
    }
}

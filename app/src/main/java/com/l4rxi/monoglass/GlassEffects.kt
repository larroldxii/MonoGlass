package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.min
import kotlin.math.max

object GlassEffects {
    // A single translucent grain tile avoids thousands of draw calls per preview frame.
    private val grain by lazy {
        val random=java.util.Random(81)
        val colors=IntArray(96*96){
            if(random.nextInt(4)!=0)Color.TRANSPARENT else if(random.nextBoolean())Color.WHITE else Color.BLACK
        }
        Bitmap.createBitmap(colors,96,96,Bitmap.Config.ARGB_8888)
    }
    fun decorate(c:Canvas,r:RectF,radius:Float,scale:Float,p:Preset){
        if(p.glassStyle=="Clear"&&p.edgeGlow==0)return
        val clip=Path().apply{addRoundRect(r,radius,radius,Path.Direction.CW)}
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        c.save();c.clipPath(clip)
        if(p.highlight>0&&p.glassStyle!="Clear"){
            val angle=Math.toRadians(p.gradientAngle.toDouble())
            val x=kotlin.math.cos(angle).toFloat()*r.width()*.5f
            val y=kotlin.math.sin(angle).toFloat()*r.height()*.5f
            val a=(p.highlight*1.55f).toInt()
            val t=Color.argb(0,255,255,255)
            val hot=Color.argb(a,255,255,255)
            val startX=r.centerX()+x;val startY=r.centerY()+y
            paint.shader=RadialGradient(startX,startY,max(1f,max(r.width(),r.height())*.8f),
                intArrayOf(hot,Color.argb(a/3,255,255,255),t),floatArrayOf(0f,.36f,1f),Shader.TileMode.CLAMP)
            c.drawRect(r,paint)
            paint.shader=LinearGradient(startX,startY,r.centerX()-x,r.centerY()-y,
                intArrayOf(hot,t,t,Color.argb(a/2,255,255,255)),floatArrayOf(0f,.25f,.72f,1f),Shader.TileMode.CLAMP)
            paint.style=Paint.Style.STROKE;paint.strokeWidth=max(1f,scale*2.5f)
            c.drawRoundRect(r,radius,radius,paint)
            paint.style=Paint.Style.FILL
            // A broad, low-opacity reflection between the rim and the shaded interior.
            paint.shader=LinearGradient(startX,startY,r.centerX()-x,r.centerY()-y,
                intArrayOf(t,Color.argb(a/5,255,255,255),t),floatArrayOf(.08f,.28f,.42f),Shader.TileMode.CLAMP)
            c.drawRect(r,paint)
            paint.shader=null
        }
        if(p.frost>0&&p.glassStyle!="Clear"){
            paint.shader=BitmapShader(grain,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
            paint.alpha=p.frost*22/100
            c.drawRect(r,paint);paint.shader=null;paint.alpha=255
        }
        if(p.innerShade>0){
            val inset=min(r.width(),r.height())*.12f
            paint.style=Paint.Style.STROKE;paint.strokeWidth=inset*2
            paint.color=Color.argb(p.innerShade*120/100,0,0,0)
            val shadowBounds=RectF(r).apply{offset(0f,-inset*.28f)}
            paint.maskFilter=BlurMaskFilter(max(1f,inset*.92f),BlurMaskFilter.Blur.NORMAL)
            c.drawRoundRect(shadowBounds,radius,radius,paint);paint.maskFilter=null;paint.style=Paint.Style.FILL
        }
        if(p.edgeGlow>0){
            val color=Color.parseColor(p.glowColor);paint.style=Paint.Style.STROKE
            paint.color=color;paint.alpha=p.edgeGlow*145/100
            paint.strokeWidth=max(1f,scale*4f)
            paint.maskFilter=BlurMaskFilter(max(1f,scale*4f),BlurMaskFilter.Blur.NORMAL)
            c.drawRoundRect(r,radius,radius,paint)
            paint.maskFilter=null;paint.strokeWidth=max(1f,scale*1.4f);paint.alpha=p.edgeGlow*2
            c.drawRoundRect(r,radius,radius,paint)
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

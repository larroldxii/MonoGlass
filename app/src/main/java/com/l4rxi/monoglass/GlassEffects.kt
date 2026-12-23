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
        val clip=p.finish.outline(r,radius,scale)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        c.save();c.clipPath(clip)
        BlackMaterials.draw(c,r,clip,p,scale)
        if(p.highlight>0&&p.glassStyle!="Clear"){
            val angle=Math.toRadians(p.gradientAngle.toDouble())
            val x=kotlin.math.cos(angle).toFloat()*r.width()*.5f
            val y=kotlin.math.sin(angle).toFloat()*r.height()*.5f
            val a=(p.highlight*1.30f).toInt()
            // Soft light across the face, with a narrow specular lip following the contour.
            val lift=if(QuickStyles.light(p.glassStyle))a/5 else a/2
            paint.shader=LinearGradient(r.left,r.top,r.left+r.width()*.16f,r.bottom,
                intArrayOf(Color.argb(lift,255,255,255),Color.TRANSPARENT,Color.argb(p.innerShade/3,0,0,0)),
                floatArrayOf(0f,.56f,1f),Shader.TileMode.CLAMP)
            c.drawRect(r,paint)
            val t=Color.argb(0,255,255,255)
            val hot=Color.argb(a,255,255,255)
            val startX=r.centerX()+x;val startY=r.centerY()+y
            paint.shader=RadialGradient(startX,startY,max(1f,max(r.width(),r.height())*.8f),
                intArrayOf(hot,Color.argb(a/3,255,255,255),t),floatArrayOf(0f,.36f,1f),Shader.TileMode.CLAMP)
            c.drawRect(r,paint)
            paint.shader=LinearGradient(startX,startY,r.centerX()-x,r.centerY()-y,
                intArrayOf(hot,t,t,Color.argb(a/2,255,255,255)),floatArrayOf(0f,.25f,.72f,1f),Shader.TileMode.CLAMP)
            paint.style=Paint.Style.STROKE;paint.strokeWidth=max(1f,scale*2.5f)
            c.drawPath(clip,paint)
            paint.style=Paint.Style.FILL
            // A second, inset glint follows the corners opposite the main reflection.
            if(p.highlight>=30 && p.edgeGlow>0){
                val inset=min(scale*2.2f,min(r.width(),r.height())*.08f)
                val inside=RectF(r).apply{inset(inset,inset)}
                paint.shader=LinearGradient(startX,startY,r.centerX()-x,r.centerY()-y,
                    intArrayOf(t,Color.argb(a/3,255,255,255),t,hot,t),
                    floatArrayOf(0f,.16f,.56f,.88f,1f),Shader.TileMode.CLAMP)
                paint.style=Paint.Style.STROKE
                paint.strokeWidth=max(1f,scale*.8f)
                c.drawPath(p.finish.outline(inside,(radius-inset).coerceAtLeast(0f),scale),paint)
                paint.style=Paint.Style.FILL
            }
            // A tapered reflection follows the chosen light angle. Keep the center clear for text.
            c.save()
            c.translate(r.centerX(),r.centerY())
            c.rotate(p.gradientAngle.toFloat())
            val span=kotlin.math.hypot(r.width(),r.height())*.5f
            val depth=(kotlin.math.abs(x)+kotlin.math.abs(y)).coerceAtLeast(1f)
            paint.shader=LinearGradient(depth*.16f,0f,depth,0f,
                intArrayOf(t,Color.argb(a/4,255,255,255),Color.argb(a/14,255,255,255),t),
                floatArrayOf(0f,.38f,.72f,1f),Shader.TileMode.CLAMP)
            val sweep=Path().apply{
                moveTo(depth*.18f,-span)
                cubicTo(depth*.72f,-span*.5f,depth*.64f,span*.35f,depth*.23f,span)
                lineTo(span,span);lineTo(span,-span);close()
            }
            c.drawPath(sweep,paint)
            c.restore()
            paint.shader=null
        }
        if(p.frost>0&&p.glassStyle!="Clear"){
            paint.shader=BitmapShader(grain,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
            paint.shader.setLocalMatrix(Matrix().apply{setScale(scale.coerceIn(.75f,1.6f),scale.coerceIn(.75f,1.6f))})
            paint.alpha=p.frost*18/100
            c.drawRect(r,paint)
            paint.shader=RadialGradient(r.centerX(),r.top,max(1f,r.width()*.85f),
                Color.argb(p.frost/4,255,255,255),Color.TRANSPARENT,Shader.TileMode.CLAMP)
            paint.alpha=255;c.drawRect(r,paint);paint.shader=null
        }
        if(p.innerShade>0){
            val inset=min(16f*scale,min(r.width(),r.height())*.095f)
            paint.style=Paint.Style.STROKE;paint.strokeWidth=inset*2
            paint.color=Color.argb(p.innerShade*120/100,0,0,0)
            val shadowBounds=RectF(r).apply{offset(0f,-inset*.28f)}
            paint.maskFilter=BlurMaskFilter(max(1f,inset*.92f),BlurMaskFilter.Blur.NORMAL)
            c.drawPath(p.finish.outline(shadowBounds,radius,scale),paint);paint.maskFilter=null;paint.style=Paint.Style.FILL
        }
        if(p.edgeGlow>0){
            val color=Color.parseColor(BlackStyle.tone(p.glowColor));paint.style=Paint.Style.STROKE
            paint.color=color;paint.alpha=p.edgeGlow*145/100
            paint.strokeWidth=max(1f,scale*4f)
            paint.maskFilter=BlurMaskFilter(max(1f,scale*4f),BlurMaskFilter.Blur.NORMAL)
            c.drawPath(clip,paint)
            paint.maskFilter=null;paint.strokeWidth=max(1f,scale*1.4f);paint.alpha=p.edgeGlow*2
            c.drawPath(clip,paint)
        }
        if(p.highlight>0 && p.glassStyle!="Clear"){
            val glint=p.highlight*2
            paint.color=Color.WHITE
            paint.style=Paint.Style.STROKE
            paint.strokeWidth=(1.6f*scale).coerceAtLeast(1.5f)
            paint.shader=LinearGradient(r.left,r.top,r.right,r.bottom,
                intArrayOf(Color.argb(glint,255,255,255),Color.TRANSPARENT,
                    Color.TRANSPARENT,Color.argb(glint/2,255,255,255)),
                floatArrayOf(0f,.39f,.72f,1f),Shader.TileMode.CLAMP)
            c.drawPath(clip,paint)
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

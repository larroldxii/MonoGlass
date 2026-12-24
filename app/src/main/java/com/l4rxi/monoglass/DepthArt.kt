package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.*

internal object DepthStyles {
    val names=listOf("Liquid glass","Smoked glass","Frosted glass","Floating layers",
        "Titanium","Silver","Graphite","Borderless")

    fun needsShadow(p:Preset)=p.finish.depth in listOf("Liquid glass","Borderless") ||
        p.finish.depth.isNotEmpty() && p.finish.intensity<55

    fun corner(width:Float,height:Float):Float {
        val short=min(width,height).coerceAtLeast(0f)
        val ratio=short/max(width,height).coerceAtLeast(1f)
        return short*(.30f-.09f*ratio)
    }

    fun apply(p:Preset,name:String):Preset{
        val style=when(name){
            "Liquid glass"->"Crystal"
            "Smoked glass","Floating layers"->"Smoke"
            "Frosted glass"->"Frost"
            "Silver","Titanium"->"Silver"
            "Graphite"->"Graphite"
            "Borderless"->"Invisible"
            else->return p
        }
        val base=QuickStyles.apply(p,style)
        val f=base.finish.copy(depth=name,material="Plain",contrast=false,
            intensity=if(p.finish.depth.isBlank())100 else p.finish.intensity)
        val panel=base.copy(finish=f)
        return when(name){
            "Liquid glass"->panel.copy(opacity=39,border=74,highlight=64,innerShade=34,edgeGlow=21)
            "Smoked glass"->panel.copy(opacity=81,border=27,highlight=18,innerShade=44,frost=4)
            "Frosted glass"->panel.copy(opacity=90,border=70,highlight=44,frost=68,innerShade=14)
            "Floating layers"->panel.copy(opacity=94,highlight=32,border=49,innerShade=32)
            "Graphite"->panel.copy(opacity=98,border=35,borderWidth=1,highlight=23)
            else->panel
        }
    }
}

internal object DepthArt {
    private val clamp=Shader.TileMode.CLAMP
    private fun gray(n:Int)=Color.rgb(n,n,n)
    private val grain by lazy {
        val rng=java.util.Random(69)
        val rows=IntArray(128){rng.nextInt(55)}
        val pixels=IntArray(128*128){i->
            val y=i/128
            val x=i%128
            val v=rows[y]+rng.nextInt(10)+(9*sin((x+rows[y])*PI/64)).toInt()
            if(v<31)Color.argb(31-v,0,0,0) else Color.argb(v-31,255,255,255)
        }
        Bitmap.createBitmap(pixels,128,128,Bitmap.Config.ARGB_8888)
    }

    fun backplate(c:Canvas,b:RectF,r:Float,scale:Float,p:Preset){
        val gap=min(b.width(),b.height())*.085f
        val rear=RectF(b).apply{left+=gap*1.45f;top+=gap*1.6f}
        val path=p.finish.outline(rear,r,scale)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader=LinearGradient(rear.left,rear.top,rear.right,rear.bottom,
            intArrayOf(0x34777777,0x99111111.toInt(),0xaadddddd.toInt()),null,clamp)
        c.drawPath(path,paint)
        paint.shader=null
        paint.style=Paint.Style.STROKE
        paint.strokeWidth=max(1f,scale*.8f)
        paint.color=0x99ffffff.toInt()
        c.drawPath(path,paint)
        b.right-=gap
        b.bottom-=gap
        paint.style=Paint.Style.FILL
        paint.color=Color.argb(p.opacity*187/100,0,0,0)
        paint.setShadowLayer(max(.5f,gap*.66f),gap*.18f,gap*.48f,Color.argb(p.opacity*235/100,0,0,0))
        c.drawPath(p.finish.outline(b,r,scale),paint)
    }

    fun draw(c:Canvas,b:RectF,r:Float,scale:Float,p:Preset){
        val path=p.finish.outline(b,r,scale)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        val w=b.width()
        val h=b.height()
        val d=min(w,h)
        if(d<=0)return
        c.save()
        c.clipPath(path)
        fun glaze(vararg stops:Int){
            paint.shader=LinearGradient(b.left,b.top,b.right,b.bottom,stops,null,clamp)
            c.drawRect(b,paint)
        }
        when(p.finish.depth){
            "Liquid glass"->{
                // A pair of opposing curved glints, clipped to the selected corner geometry.
                repeat(2){side->
                    c.save()
                    if(side==1)c.rotate(180f,b.centerX(),b.centerY())
                    val sweep=Path().apply{
                        moveTo(b.left,b.top)
                        lineTo(b.left+w*.87f,b.top)
                        cubicTo(w*.62f,h*.19f,w*.16f,-h*.1f,b.left,h*.47f)
                        close()
                    }
                    paint.shader=RadialGradient(w*.20f,b.top,w*.57f,0xcaffffff.toInt(),0x00ffffff,clamp)
                    c.drawPath(sweep,paint)
                    c.restore()
                }
                paint.style=Paint.Style.STROKE
                paint.strokeWidth=d*.145f
                glazeEdge(c,path,paint,LinearGradient(b.left,b.top,b.right,b.bottom,
                    intArrayOf(0x9affffff.toInt(),0x44000000,0x08ffffff,0x61000000,0xaeffffff.toInt()),null,clamp))
                paint.strokeWidth=max(1f,d*.039f)
                glazeEdge(c,path,paint,LinearGradient(b.left,b.bottom,b.right,b.top,
                    intArrayOf(0x2affffff,0xdfffffff.toInt(),0x16ffffff,0xd0ffffff.toInt(),0x38ffffff),null,clamp))
            }
            "Smoked glass"->glaze(0x4affffff,0x08000000,0x66000000,0x16ffffff)
            "Floating layers"->glaze(0x46ffffff,0x06ffffff,0x55000000)
            "Frosted glass"->glaze(0x9cffffff.toInt(),0x16777777,0x77ffffff,0x21444444)
            "Titanium","Silver","Graphite"->{
                val tones=when(p.finish.depth){
                    "Titanium"->listOf(135,221,161,211,144)
                    "Silver"->listOf(187,254,204,250,183)
                    else->listOf(25,70,32,58,17)
                }
                val angle=Math.toRadians(p.gradientAngle.toDouble()-210)
                val x=cos(angle).toFloat()*w*.5f
                val y=sin(angle).toFloat()*h*.5f
                paint.shader=LinearGradient(b.centerX()-x,b.centerY()-y,b.centerX()+x,b.centerY()+y,
                    tones.map(::gray).toIntArray(),null,clamp)
                paint.alpha=p.opacity*255/100
                c.drawRect(b,paint)
                paint.shader=BitmapShader(grain,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
                paint.alpha=p.opacity*2
                c.drawRect(b,paint)
                paint.style=Paint.Style.STROKE
                paint.strokeWidth=max(1f,d*.03f)
                glazeEdge(c,path,paint,LinearGradient(0f,0f,0f,h,0xaaffffff.toInt(),0x88000000.toInt(),clamp))
            }
        }
        c.restore()
    }
    private fun glazeEdge(c:Canvas,path:Path,paint:Paint,shader:Shader){
        paint.shader=shader
        c.drawPath(path,paint)
    }
}

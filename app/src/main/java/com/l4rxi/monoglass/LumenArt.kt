package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.min
import kotlin.math.roundToInt

internal object LumenArt {
    private fun paint(ink:Int)=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;strokeCap=Paint.Cap.ROUND}
    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))
    private fun label(c:Canvas,x:Float,y:Float,w:Float,size:Float,s:String,ink:Int,face:Typeface){
        val p=paint(ink).apply{textAlign=Paint.Align.CENTER;textSize=size;typeface=face}
        p.textSize*=min(1f,w/p.measureText(s).coerceAtLeast(1f))
        c.drawText(s,x,y-(p.ascent()+p.descent())/2,p)
    }

    fun dial(c:Canvas,r:RectF,ink:Int,part:Float?,face:Typeface,show:Boolean){
        val d=min(r.width(),r.height())
        val f=part?.coerceIn(0f,1f)
        val p=paint(ink).apply{strokeWidth=d*.024f}
        val steps=if(d<95)30 else 50
        c.save()
        c.translate(r.centerX(),r.centerY())
        repeat(steps){i->
            p.color=if(f!=null && i<(f*steps).roundToInt())ink else fade(ink,.22f)
            c.drawLine(0f,-d*.466f,0f,-d*(if(i%5==0).338f else .37f),p)
            c.rotate(360f/steps)
        }
        c.restore()
        if(show)label(c,r.centerX(),r.centerY(),d*.58f,d*.21f,if(f==null)"—" else "${(f*100).roundToInt()}%",ink,face)
    }

    fun halo(c:Canvas,r:RectF,ink:Int,part:Float?,face:Typeface,show:Boolean){
        val d=min(r.width(),r.height())
        val f=part?.coerceIn(0f,1f)
        val p=paint(fade(ink,.18f)).apply{strokeWidth=d*.047f;style=Paint.Style.STROKE}
        c.save()
        c.translate(r.centerX(),r.centerY())
        val radius=d*.431f
        c.drawCircle(0f,0f,radius,p)
        if(f!=null && f>0f){
            p.color=ink
            c.drawArc(-radius,-radius,radius,radius,-90f,f*360,false,p)
            c.rotate(f*360)
            p.style=Paint.Style.FILL
            c.drawCircle(0f,-radius,d*.042f,p)
        }
        c.restore()
        if(show)label(c,r.centerX(),r.centerY(),d*.69f,d*.255f,if(f==null)"—" else "${(f*100).roundToInt()}%",ink,face)
    }

    fun mount(c:Canvas,r:RectF,l:CanvasLayer,scale:Float):RectF{
        val gap=min(r.width(),r.height())*.073f
        val glass=RectF(r).apply{inset(gap*.5f,gap*.5f)}
        val radius=l.radius*scale+gap*.58f
        val p=paint(Color.BLACK).apply{
            alpha=l.opacity
            setShadowLayer(gap*.45f,0f,gap*.25f,Color.BLACK)
        }
        c.drawRoundRect(glass,radius,radius,p)
        p.clearShadowLayer()
        p.shader=LinearGradient(r.left,r.top,r.right,r.bottom,intArrayOf(Color.WHITE,0xff353535.toInt(),0xff121212.toInt(),0xff999999.toInt()),null,Shader.TileMode.CLAMP)
        p.alpha=l.opacity*2
        c.drawRoundRect(glass,radius,radius,p)
        p.shader=null
        p.color=Color.argb(l.opacity,255,255,255)
        p.style=Paint.Style.STROKE
        p.strokeWidth=scale.coerceAtLeast(.7f)
        c.drawRoundRect(glass,radius,radius,p)
        return glass.apply{inset(gap*.58f,gap*.58f)}
    }

    fun play(c:Canvas,r:RectF,ink:Int,playing:Boolean){
        val d=min(r.width(),r.height())
        c.save()
        c.translate(r.centerX(),r.centerY())
        c.scale(d,d)
        val p=paint(ink)
        c.drawCircle(0f,0f,.48f,p)
        p.color=if(Color.red(ink)>128)Color.BLACK else Color.WHITE
        if(playing)for(x in listOf(-.1f,.1f))c.drawRoundRect(x-.055f,-.18f,x+.055f,.18f,.025f,.025f,p)
        else c.drawPath(Path().apply{moveTo(-.115f,-.2f);lineTo(.205f,0f);lineTo(-.115f,.2f);close()},p)
        c.restore()
    }

    fun sky(code:Int)=when(code){
        0->"Clear";1,2,3->"Cloudy";45,48->"Fog";in 71..77,85,86->"Snow";in 95..99->"Thunderstorm";else->"Rain"
    }

    fun hours(c:Canvas,r:RectF,ink:Int,points:List<ForecastPoint>,face:Typeface){
        val step=r.width()/points.size
        val h=r.height()
        // One size for the row, set by its longest label.
        fun size(width:Float,most:Float,items:List<String>)=paint(ink).run{
            textSize=most
            typeface=face
            most*min(1f,width/items.maxOf{measureText(it)}.coerceAtLeast(1f))
        }
        val times=points.map{if(step<h*.5f)it.short else it.time}
        val timeSize=size(step*.78f,h*.18f,times)
        val heatSize=size(step*.91f,h*.22f,points.map{"${it.degrees}°"})
        points.forEachIndexed{i,a->
            val x=r.left+(i+.5f)*step
            label(c,x,r.top+h*.14f,step*.78f,timeSize,times[i],fade(ink,.74f),face)
            val sky=sky(a.code)
            icon(c,RectF(x-step*.4f,r.top+h*.29f,x+step*.4f,r.top+h*.65f),ink,sky)
            label(c,x,r.top+h*.84f,step*.91f,heatSize,"${a.degrees}°",ink,face)
        }
    }

    fun icon(c:Canvas,r:RectF,ink:Int,sky:String,stroke:Float?=null){
        val d=min(r.width(),r.height())/100f
        val p=paint(ink).apply{style=Paint.Style.STROKE;strokeWidth=stroke?:if(d<.45f)5.5f else 3.2f;strokeJoin=Paint.Join.ROUND}
        c.save()
        c.translate(r.centerX(),r.centerY())
        c.scale(d,d)
        fun sun(x:Float,y:Float,radius:Float){
            c.drawCircle(x,y,radius,p)
            c.save()
            repeat(8){
                c.drawLine(x,y-radius*1.38f,x,y-radius*1.86f,p)
                c.rotate(45f,x,y)
            }
            c.restore()
        }
        when(sky){
            "Clear"->sun(0f,0f,23f)
            "Moon"->c.drawPath(Path().apply{
                moveTo(-8f,-40f);cubicTo(-64f,-24f,-35f,62f,20f,32f)
                lineTo(35f,18f);cubicTo(-3f,25f,-23f,-9f,-8f,-40f);close()
            },p)
            "Fog"->for(i in -2..2)c.drawLine(if(i%2==0)-39f else -24f,i*13f,if(i%2==0)24f else 39f,i*13f,p)
            else->{
                if(sky=="Cloudy")c.translate(0f,9f)
                c.drawPath(Path().apply{
                    moveTo(-24f,12f);cubicTo(-51f,12f,-51f,-21f,-26f,-22f)
                    cubicTo(-18f,-50f,22f,-46f,24f,-17f)
                    cubicTo(48f,-17f,48f,12f,25f,12f);close()
                },p)
                when(sky){
                    "Thunderstorm"->c.drawPath(Path().apply{moveTo(4f,19f);lineTo(-6f,30f);lineTo(6f,30f);lineTo(-4f,43f)},p)
                    "Rain","Drizzle"->for(i in -1..1)c.drawLine(i*18f+3f,23f,i*18f-3f,if(i==0)42f else 35f,p)
                    "Snow"->for(i in -1..1)c.drawCircle(i*18f,if(i==0)36f else 26f,2.5f,p)
                }
            }
        }
        c.restore()
    }
}

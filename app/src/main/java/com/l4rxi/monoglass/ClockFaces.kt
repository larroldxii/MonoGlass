package com.l4rxi.monoglass

import android.graphics.*
import java.time.LocalTime
import kotlin.math.*

/**
 * Dials for the sized analog clock layouts. The app draws the face, and on the home screen Android's own clock
 * adds the hands from the hand_ drawables, which use the same lengths and widths as here.
 */
internal object ClockFaces {
    const val TICKS="Ticks"
    const val FINE="Minute ticks"
    const val RING="Charge ring face"
    const val NUMBERS="Numbers"
    const val ALL="All numbers"
    val faces=setOf(TICKS,FINE,RING,NUMBERS,ALL)
    fun layout(face:String)=if(face==TICKS || face==FINE || face==WorldArt.FACE)R.layout.hands_long else R.layout.hands_short

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))

    fun draw(c:Canvas,r:RectF,face:String,ink:Int,charge:Float?,medium:Typeface,bold:Typeface){
        val u=min(r.width(),r.height())/100
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
        fun at(turn:Float,radius:Float)=PointF(r.centerX()+radius*u*sin(turn*2*PI).toFloat(),r.centerY()-radius*u*cos(turn*2*PI).toFloat())
        fun tick(turn:Float,inner:Float,outer:Float,width:Float,color:Int){
            val a=at(turn,inner);val b=at(turn,outer)
            p.color=color;p.strokeWidth=width*u;c.drawLine(a.x,a.y,b.x,b.y,p)
        }
        val dim=fade(ink,.4f)
        when(face){
            TICKS,FINE->{
                val n=if(face==FINE)60 else 12
                repeat(n){i->if(i%(n/4)==0)tick(i.toFloat()/n,42f,49f,1.3f,ink) else tick(i.toFloat()/n,46f,49f,1.04f,dim)}
            }
            RING->{
                val box=RectF(r.centerX()-46*u,r.centerY()-46*u,r.centerX()+46*u,r.centerY()+46*u)
                p.style=Paint.Style.STROKE;p.strokeWidth=5*u
                p.color=fade(ink,.13f);c.drawOval(box,p)
                p.color=ink;if(charge!=null && charge>0)c.drawArc(box,-90f,360*charge,false,p)
                p.style=Paint.Style.FILL
                repeat(12){i->if(i%3==0)tick(i/12f,35.5f,37f,1.6f,ink) else tick(i/12f,34f,35.5f,1.6f,dim)}
            }
            NUMBERS,ALL->{
                p.textAlign=Paint.Align.CENTER;p.textSize=12.5f*u
                for(i in 1..12){
                    val spot=at(i/12f,41f)
                    val main=i%3==0
                    if(main || face==ALL){
                        p.typeface=if(main)bold else medium;p.color=if(main)ink else fade(ink,.48f)
                        c.drawText(i.toString(),spot.x,spot.y-(p.ascent()+p.descent())/2,p)
                    }else{p.color=dim;c.drawCircle(spot.x,spot.y,1.1f*u,p)}
                }
            }
        }
    }

    fun hands(c:Canvas,r:RectF,face:String,ink:Int,time:LocalTime){
        val u=min(r.width(),r.height())/100
        val long=layout(face)==R.layout.hands_long
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;strokeCap=Paint.Cap.ROUND}
        fun hand(turn:Float,length:Float,width:Float){
            p.strokeWidth=width*u
            c.drawLine(r.centerX(),r.centerY(),r.centerX()+length*u*sin(turn*2*PI).toFloat(),r.centerY()-length*u*cos(turn*2*PI).toFloat(),p)
        }
        hand((time.hour%12+time.minute/60f)/12,if(long)25f else 19f,if(long)4.6f else 4.2f)
        hand(time.minute/60f,if(long)38f else 29f,if(long)3f else 2.8f)
        c.drawCircle(r.centerX(),r.centerY(),(if(long)3.45f else 3.15f)*u,p)
    }
}

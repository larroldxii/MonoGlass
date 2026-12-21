package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.*

internal object BlackMaterials {
    val names=listOf("Plain","Brushed aluminum","Carbon fiber","Frosted obsidian","Smoked glass","Black leather","Liquid steel")
    val reliefs=listOf("Flat","Raised","Recessed")
    private const val n=96
    // Periodic tiles are generated only on first use. No wallpaper or network dependencies.
    private val tiles=names.mapIndexed{index,_->lazy{tile(index)}}
    private fun tile(index:Int):Bitmap{
        val rng=java.util.Random(147L+index)
        val grain=IntArray(n){rng.nextInt(28)}
        val noise=IntArray(n*n){rng.nextInt(256)}
        val cells=List(64){Pair(rng.nextInt(10)+1,rng.nextInt(10)+1)}
        fun wave(x:Int)=sin(x*2.0*PI/n)
        fun leather(x:Int,y:Int):Int{
            var near=Float.MAX_VALUE
            var next=Float.MAX_VALUE
            for(j in y/12-1..y/12+1)for(i in x/12-1..x/12+1){
                val point=cells[((j+8)%8)*8+(i+8)%8]
                val dx=x-i*12-point.first
                val dy=y-j*12-point.second
                val d=sqrt((dx*dx+dy*dy).toFloat())
                if(d<near){next=near;near=d}else if(d<next)next=d
            }
            return when{
                next-near<.8f->2
                next-near<1.8f->36
                else->(27-near*2).toInt()
            }
        }
        val pixels=IntArray(n*n){i->
            val x=i%n
            val y=i/n
            val v=when(index){
                1->grain[y]+noise[i]/22+(7+7*wave(x+grain[y]*6)).toInt()
                2->{
                    val u=(x+y)%24
                    val v=(x-y+n)%24
                    val thread=if((u/12+v/12)%2==0)u%12 else v%12
                    4+(5-abs(thread-5))*6+(thread%2)*6
                }
                3->noise[i]/7+(8+6*wave(x*2+y)+5*wave(x-y*3)).toInt()
                4->(13+11*wave(x+y)+3*wave(3*x+3*y)).toInt()
                5->leather(x,y)+noise[i]/31
                6->(19+14*wave(x+y)+9*wave(2*x+2*y)+noise[i]/40).toInt()
                else->0
            }.coerceIn(0,64)
            Color.argb(v,255,255,255)
        }
        return Bitmap.createBitmap(pixels,n,n,Bitmap.Config.ARGB_8888)
    }
    fun draw(c:Canvas,b:RectF,outline:Path,p:Preset,scale:Float){
        if(p.glassStyle=="Clear" || p.opacity==0)return
        val f=p.finish
        val index=names.indexOf(f.material)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if(index>0 && f.texture>0){
            val shader=BitmapShader(tiles[index].value,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
            val unit=if(index==4)max(b.width(),b.height())/n*1.6f else max(.65f,scale*.72f)
            shader.setLocalMatrix(Matrix().apply{setScale(unit,unit)})
            paint.shader=shader
            paint.alpha=f.texture*p.opacity*255/10000
            c.drawRect(b,paint)
        }
        if (f.material=="Liquid steel" && f.texture>0) {
            val radians=Math.toRadians(p.gradientAngle.toDouble())
            val dx=cos(radians).toFloat()*b.width()/2
            val dy=sin(radians).toFloat()*b.height()/2
            paint.shader=LinearGradient(b.centerX()-dx,b.centerY()-dy,b.centerX()+dx,b.centerY()+dy,
                intArrayOf(Color.BLACK,Color.WHITE,Color.BLACK,Color.LTGRAY,Color.BLACK),
                floatArrayOf(0f,.31f,.39f,.76f,1f),Shader.TileMode.CLAMP)
            paint.alpha=f.texture*p.opacity/110
            c.drawRect(b,paint)
        }
        if(f.relief=="Flat" || f.bevel==0)return
        val angle=Math.toRadians(p.gradientAngle.toDouble())
        val sign=if(f.relief=="Raised")1 else -1
        val dx=cos(angle).toFloat()*b.width()*.5f*sign
        val dy=sin(angle).toFloat()*b.height()*.5f*sign
        val x=b.centerX()
        val y=b.centerY()
        if(abs(dx)+abs(dy)<.01f)return
        paint.shader=LinearGradient(x+dx,y+dy,x-dx,y-dy,
            intArrayOf(Color.WHITE,Color.TRANSPARENT,Color.BLACK),null,Shader.TileMode.CLAMP)
        paint.style=Paint.Style.STROKE
        val strength=f.bevel*p.opacity/100
        for(k in 5 downTo 1){
            paint.strokeWidth=max(1f,scale*k*k*.58f)
            paint.alpha=if(k==1)strength*2 else strength/4
            c.drawPath(outline,paint)
        }
    }
}

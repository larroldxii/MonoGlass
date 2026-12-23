package com.l4rxi.monoglass

import android.graphics.*

/** Proportional details drawn inside the same bounds as their editable layers. */
internal object BlackDetails {
    private class Ink(val c:Canvas,val opacity:Int){
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
        fun shade(v:Int):Paint{
            p.color=Color.argb(255*opacity/100,v,v,v)
            return p
        }
        fun disc(x:Float,y:Float,r:Float,v:Int)=c.drawCircle(x,y,r,shade(v))
        fun line(x:Float,y:Float,u:Float,w:Float,size:Float,v:Int){
            p.strokeWidth=size
            c.drawLine(x,y,u,w,shade(v))
        }
        fun box(x:Float,y:Float,u:Float,w:Float,r:Float,v:Int)=c.drawRoundRect(x,y,u,w,r,r,shade(v))
    }
    private inline fun fit(c:Canvas,r:RectF,l:CanvasLayer,w:Float=100f,h:Float=100f,draw:Ink.()->Unit){
        val s=minOf(r.width()/w,r.height()/h)
        c.save()
        c.translate(r.centerX()-w*s/2,r.centerY()-h*s/2)
        c.scale(s,s)
        Ink(c,l.opacity).draw()
        c.restore()
    }
    fun bezel(c:Canvas,r:RectF,l:CanvasLayer)=fit(c,r,l){
        val steel=l.option=="Steel bezel"
        disc(50f,50f,49f,if(steel)157 else 58)
        disc(50f,50f,48.2f,if(steel)65 else 16)
        disc(50f,50f,41f,5)
        for(i in 0 until 60){
            val major=i%5==0
            line(50f,3.6f,50f,if(major)8.2f else 5.6f,if(major)1.4f else .55f,if(major)244 else 133)
            c.rotate(6f,50f,50f)
        }
    }
    fun transport(c:Canvas,r:RectF,l:CanvasLayer,playing:Boolean,color:Int)=fit(c,r,l){
        val center=l.kind=="Play / pause"
        if(center)disc(50f,50f,43f,38)
        if(l.kind=="Previous")c.rotate(180f,50f,50f)
        // The center disc remains dark on both light and dark glass.
        p.color=if(center && Color.red(color)<150)Color.argb(Color.alpha(color),255,255,255) else color
        if(center && playing){
            for(x in listOf(35f,55f))c.drawRoundRect(x,31f,x+10f,69f,2f,2f,p)
        }else{
            if(!center)c.translate(-6f,0f)
            c.drawPath(Path().apply{moveTo(38f,30f);lineTo(70f,50f);lineTo(38f,70f);close()},p)
            if(!center)c.drawRoundRect(72f,30f,79f,70f,2f,2f,p)
        }
    }
    fun deck(c:Canvas,r:RectF,l:CanvasLayer)=fit(c,r,l){
        disc(50f,50f,4f,195)
        disc(50f,50f,2.5f,9)
        disc(90f,11f,9f,11)
        disc(90f,11f,7f,112)
        disc(90f,11f,5f,31)
        for((size,v) in listOf(5f to 8,2f to 210)){
            line(90f,11f,90f,53f,size,v)
            line(90f,53f,78f,69f,size,v)
        }
        line(81f,65f,76f,72f,5f,185)
    }
    fun tape(c:Canvas,r:RectF,l:CanvasLayer,part:Float,angle:Float=0f)=fit(c,r,l,160f,100f){
        box(1f,1f,159f,99f,9f,74)
        box(2f,2f,158f,98f,8f,24)
        box(10f,10f,150f,76f,5f,48)
        box(10f,19f,150f,21f,0f,160)
        box(17f,26f,143f,68f,21f,5)
        box(58f,36f,102f,58f,3f,43)
        for(i in 0..10){
            val x=61f+i*3.8f
            line(x,44f,x,if(i%5==0)50f else 47f,1f,135)
        }
        line(61f+part*38,39f,61f+part*38,55f,2f,255)
        for(x in listOf(38f,122f)){
            disc(x,47f,12f+7f*(if(x<80)1-part else part),61)
            disc(x,47f,11f,204)
            disc(x,47f,8f,7)
            c.save()
            c.rotate(part*720+angle,x,47f)
            repeat(6){
                line(x,39f,x,42f,2f,204)
                c.rotate(60f,x,47f)
            }
            c.restore()
        }
        for(x in listOf(7f,153f))for(y in listOf(7f,93f)){
            disc(x,y,2.4f,107)
            line(x-1f,y-1f,x+1f,y+1f,1f,5)
        }
        box(32f,81f,128f,98f,5f,40)
        for(x in listOf(43f,56f,104f,117f))disc(x,90f,3f,6)
    }
    fun dots(c:Canvas,r:RectF,l:CanvasLayer,part:Float,color:Int)=fit(c,r,l){
        for(i in 0..24){
            val x=10f+i%5*20f
            val y=90f-i/5*20f
            disc(x,y,7f,44)
            val amount=(part*25-i).coerceIn(0f,1f)
            if(amount>0){
                p.color=color
                c.drawCircle(x,y,7f*kotlin.math.sqrt(amount),p)
            }
        }
    }
    fun ticks(c:Canvas,r:RectF,l:CanvasLayer)=fit(c,r,l){
        repeat(60){
            val major=it%5==0
            line(50f,2f,50f,if(major)7f else 4f,if(major)1.3f else .65f,if(major)200 else 106)
            c.rotate(6f,50f,50f)
        }
    }
    fun flap(c:Canvas,r:RectF,l:CanvasLayer,path:Path){
        c.save()
        c.clipPath(path)
        val k=minOf(r.width(),r.height())*.012f
        val mid=r.centerY()
        with(Ink(c,l.opacity)){
            c.drawRect(r.left,r.top,r.right,mid,shade(39))
            line(r.left,mid,r.right,mid,k*2,0)
            for(x in listOf(r.left+2*k,r.right-2*k)){
                line(x,mid-4*k,x,mid+4*k,k*4,4)
                line(x,mid-3*k,x,mid+3*k,k,114)
            }
        }
        c.restore()
    }
}

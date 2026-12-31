package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.*

/** Plain near-black cards: one bold reading, white line icons and small rounded icon tiles. */
internal object FlatArt {
    const val surface="Flat"
    const val gray=13
    const val radius=10

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt().coerceIn(0,255),Color.red(ink),Color.green(ink),Color.blue(ink))

    fun glyph(c:Canvas,r:RectF,name:String,ink:Int){
        val bitmap=StudioIcons.bitmap(name)?:return
        val d=min(r.width(),r.height())/2
        c.drawBitmap(bitmap,null,RectF(r.centerX()-d,r.centerY()-d,r.centerX()+d,r.centerY()+d),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{colorFilter=PorterDuffColorFilter(ink,PorterDuff.Mode.SRC_IN)})
    }

    /** The rounded tile behind an icon. A device that is on fills its tile. */
    fun tile(c:Canvas,r:RectF,ink:Int,active:Boolean=false,draw:(RectF,Int)->Unit){
        val side=min(r.width(),r.height())
        val box=RectF(r.centerX()-side/2,r.centerY()-side/2,r.centerX()+side/2,r.centerY()+side/2)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG)
        if(active)paint.color=ink
        else paint.shader=LinearGradient(box.left,box.top,box.right,box.bottom,fade(ink,.18f),fade(ink,.08f),Shader.TileMode.CLAMP)
        c.drawRoundRect(box,side*.34f,side*.34f,paint)
        box.inset(side*.24f,side*.24f)
        val contrast=if(Color.red(ink)>127)16 else 255
        draw(box,if(active)Color.argb(Color.alpha(ink),contrast,contrast,contrast) else ink)
    }

    /** Splits a list row into its icon tile and the text beside it. */
    fun row(r:RectF,scale:Float):Pair<RectF,RectF>{
        val side=min(r.height()*.88f,34*scale)
        return RectF(r.left,r.centerY()-side/2,r.left+side,r.centerY()+side/2) to
            RectF(r.left+side+11*scale,r.top,r.right,r.bottom)
    }
}

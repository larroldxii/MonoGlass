package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.min

/** Buttons that open a settings page, drawn for the sized layouts. [SizeForms] names the style in the button's value. */
internal object ControlArt {
    const val TILE="Tile"
    const val TILE_ICON="Tile icon"
    const val ROUND="Round button"
    const val ROUND_ICON="Round icon"
    const val LINE="Line"
    /** A line with a divider under it. */
    const val LINE_RULE="Line rule"
    /** The classic row, which grows with its box. */
    const val BADGE="Badge"
    val styles=setOf(BADGE,TILE,TILE_ICON,ROUND,ROUND_ICON,LINE,LINE_RULE)

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))

    /** [side] is the size of the square the icon is drawn in. */
    fun icon(c:Canvas,x:Float,y:Float,side:Float,name:String,ink:Int){
        val glyph=when(name){"Battery","Settings","Calendar","Alarm"->name;"Storage"->"Folder";else->null}
        if(glyph!=null){FlatArt.glyph(c,RectF(x-side/2,y-side/2,x+side/2,y+side/2),glyph,ink);return}
        val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;style=Paint.Style.STROKE;strokeWidth=StudioIcons.STROKE;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
        c.save();c.translate(x,y);c.scale(side/24,side/24)
        when(name){
            "Wi-Fi"->{
                for(rad in listOf(5f,9f,13f))c.drawArc(-rad,7-rad,rad,7+rad,222f,96f,false,p)
                p.style=Paint.Style.FILL
                c.drawCircle(0f,7f,1.4f,p)
            }
            "Bluetooth"->c.drawPath(Path().apply{
                moveTo(-6f,-5f);lineTo(5f,5f);lineTo(0f,10f);lineTo(0f,-10f);lineTo(5f,-5f);lineTo(-6f,5f)
            },p)
            "Sound"->{
                c.drawPath(Path().apply{moveTo(-9f,-3f);lineTo(-9f,3f);lineTo(-5f,3f);lineTo(0f,7f);lineTo(0f,-7f);lineTo(-5f,-3f);close()},p)
                c.drawArc(-4.5f,-4.5f,4.5f,4.5f,-42f,84f,false,p)
                c.drawArc(-8.5f,-8.5f,8.5f,8.5f,-46f,92f,false,p)
            }
            "Accessibility"->{
                c.drawCircle(0f,-8f,1.8f,p)
                c.drawLine(-7.5f,-3.5f,7.5f,-3.5f,p);c.drawLine(0f,-3.5f,0f,2.5f,p)
                c.drawLine(0f,2.5f,-3.5f,9.5f,p);c.drawLine(0f,2.5f,3.5f,9.5f,p)
            }
            else->{
                c.drawCircle(0f,0f,4.5f,p)
                repeat(8){c.drawLine(0f,-8f,0f,-10f,p);c.rotate(45f)}
            }
        }
        c.restore()
    }

    /** [size] is the type size in pixels. */
    fun draw(c:Canvas,r:RectF,style:String,name:String,ink:Int,size:Float,scale:Float,radius:Float,face:Typeface){
        val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
        fun words(x:Float,middle:Float,room:Float,color:Int,align:Paint.Align){
            p.style=Paint.Style.FILL;p.typeface=face;p.textAlign=align;p.letterSpacing=-.01f;p.textSize=size;p.color=color
            val need=p.measureText(name)
            if(need>room)p.textSize=size*(room/need).coerceAtLeast(.7f)
            var end=name.length
            while(end>1 && p.measureText(name.take(end)+if(end<name.length)"…" else "")>room+1)end--
            c.drawText(name.take(end)+if(end<name.length)"…" else "",x,middle+p.textSize*.35f,p)
        }
        when(style){
            TILE,TILE_ICON->{
                p.color=fade(ink,.085f);c.drawRoundRect(r,radius,radius,p)
                if(style==TILE_ICON)icon(c,r.centerX(),r.centerY(),min(r.width(),r.height())*.54f,name,ink)
                else{
                    val side=min(size*2.5f,min(r.width()*.6f,r.height()*.5f));val gap=size*.75f
                    val top=r.centerY()-(side+gap+size*.7f)/2
                    icon(c,r.centerX(),top+side/2,side,name,ink)
                    words(r.centerX(),top+side+gap+size*.35f,r.width()-8*scale,ink,Paint.Align.CENTER)
                }
            }
            ROUND,ROUND_ICON->{
                val d=min(r.width(),r.height()-if(style==ROUND)size*2 else 0f)
                p.color=fade(ink,.11f);c.drawCircle(r.centerX(),r.top+d/2,d/2,p)
                icon(c,r.centerX(),r.top+d/2,d*.5f,name,ink)
                if(style==ROUND)words(r.centerX(),r.top+d+size*1.15f,r.width(),fade(ink,.64f),Paint.Align.CENTER)
            }
            BADGE->{
                val side=min(r.height()*.8f,r.width()*.3f)
                FlatArt.tile(c,RectF(r.left,r.centerY()-side/2,r.left+side,r.centerY()+side/2),ink){box,tint->icon(c,box.centerX(),box.centerY(),box.width()*1.05f,name,tint)}
                words(r.left+side+size*.75f,r.centerY(),r.width()-side-size*.75f,ink,Paint.Align.LEFT)
            }
            else->{
                val side=size*1.45f
                icon(c,r.left+side/2,r.centerY(),side,name,ink)
                words(r.left+side+size*.65f,r.centerY(),r.width()-side-size*.65f,ink,Paint.Align.LEFT)
                if(style==LINE_RULE){p.color=fade(ink,.13f);c.drawRect(r.left,r.bottom-scale,r.right,r.bottom,p)}
            }
        }
    }
}

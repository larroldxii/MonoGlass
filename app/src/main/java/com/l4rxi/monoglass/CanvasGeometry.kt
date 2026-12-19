package com.l4rxi.monoglass

import kotlin.math.roundToInt

object CanvasGeometry {
    fun resize(l:CanvasLayer,dx:Float,dy:Float,left:Boolean,top:Boolean,snap:Boolean,divisions:Int=50):CanvasLayer{
        fun grid(v:Float)=if(snap)(v*divisions).roundToInt()/divisions.toFloat() else v
        val right=l.x+l.width;val bottom=l.y+l.height
        val x=if(left)grid(l.x+dx).coerceIn(0f,(right-.06f).coerceAtLeast(0f))else l.x
        val y=if(top)grid(l.y+dy).coerceIn(0f,(bottom-.06f).coerceAtLeast(0f))else l.y
        val r=if(left)right else grid(right+dx).coerceIn((l.x+.06f).coerceAtMost(1f),1f)
        val b=if(top)bottom else grid(bottom+dy).coerceIn((l.y+.06f).coerceAtMost(1f),1f)
        return l.copy(x=x,y=y,width=r-x,height=b-y).fitted()
    }
    fun pasteStyle(target:CanvasLayer,source:CanvasLayer)=target.copy(
        color=source.color,opacity=source.opacity,size=source.size,radius=source.radius,align=source.align,font=source.font,
        blur=source.blur,weight=source.weight,fillAngle=source.fillAngle,shadowY=source.shadowY,bold=source.bold,fontFile=source.fontFile,accent=source.accent,stroke=source.stroke,shadow=source.shadow,
        progressStyle=source.progressStyle,shapeStyle=source.shapeStyle,mask=source.mask,fillEnd=source.fillEnd,
        outline=source.outline,outlineColor=source.outlineColor,glow=source.glow,iconTint=source.iconTint,iconBackground=source.iconBackground
    )
}

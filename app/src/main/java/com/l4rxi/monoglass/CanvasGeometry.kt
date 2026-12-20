package com.l4rxi.monoglass

import kotlin.math.roundToInt

object CanvasGeometry {
    fun resize(l:CanvasLayer,dx:Float,dy:Float,left:Boolean,top:Boolean,snap:Boolean,divisions:Int=50,peers:List<CanvasLayer> = emptyList()):CanvasLayer{
        fun grid(v:Float,horizontal:Boolean):Float {
            if(!snap)return v
            val anchors=peers.filter{!it.hidden && it.id!=l.id}.flatMap {
                val start=if(horizontal)it.x else it.y
                val span=if(horizontal)it.width else it.height
                listOf(start,start+span/2,start+span)
            } + .5f
            return anchors.minByOrNull{kotlin.math.abs(it-v)}?.takeIf{kotlin.math.abs(it-v)<.015f}
                ?: ((v*divisions).roundToInt()/divisions.toFloat())
        }
        val right=l.x+l.width;val bottom=l.y+l.height
        val x=if(left)grid(l.x+dx,true).coerceIn(0f,(right-.06f).coerceAtLeast(0f))else l.x
        val y=if(top)grid(l.y+dy,false).coerceIn(0f,(bottom-.06f).coerceAtLeast(0f))else l.y
        val r=if(left)right else grid(right+dx,true).coerceIn((l.x+.06f).coerceAtMost(1f),1f)
        val b=if(top)bottom else grid(bottom+dy,false).coerceIn((l.y+.06f).coerceAtMost(1f),1f)
        return l.copy(x=x,y=y,width=r-x,height=b-y).fitted()
    }
    fun pasteStyle(target:CanvasLayer,source:CanvasLayer)=target.copy(
        color=source.color,opacity=source.opacity,size=source.size,radius=source.radius,align=source.align,font=source.font,
        blur=source.blur,weight=source.weight,fillAngle=source.fillAngle,shadowY=source.shadowY,bold=source.bold,fontFile=source.fontFile,accent=source.accent,stroke=source.stroke,shadow=source.shadow,
        progressStyle=source.progressStyle,shapeStyle=source.shapeStyle,mask=source.mask,fillEnd=source.fillEnd,
        outline=source.outline,outlineColor=source.outlineColor,glow=source.glow,iconTint=source.iconTint,iconBackground=source.iconBackground
    )
}

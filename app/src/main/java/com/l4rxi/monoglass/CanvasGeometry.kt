package com.l4rxi.monoglass

import kotlin.math.roundToInt

object CanvasGeometry {
    // Keep the outside edges fixed. Locked members and negative gaps require a different selection.
    fun distribute(items:List<CanvasLayer>,horizontal:Boolean):Map<String,CanvasLayer>?{
        if(items.size<3 || items.any{it.locked || it.hidden})return null
        fun start(l:CanvasLayer)=if(horizontal)l.x else l.y
        fun span(l:CanvasLayer)=if(horizontal)l.width else l.height
        val ordered=items.sortedBy{start(it)}
        val first=start(ordered.first())
        val end=items.maxOf{start(it)+span(it)}
        val free=end-first-items.sumOf{span(it).toDouble()}.toFloat()
        if(free<-.00001f)return null
        val gap=free.coerceAtLeast(0f)/(items.size-1)
        var pos=first
        return ordered.associate{l->
            val moved=if(horizontal)l.copy(x=pos) else l.copy(y=pos)
            pos+=span(l)+gap
            l.id to moved.fitted()
        }
    }

    fun moveAxis(delta:Float,start:Float,end:Float,divisions:Int,peers:List<CanvasLayer>,horizontal:Boolean,tolerance:Float):Float{
        val center=(start+end)/2
        val stops=mutableListOf(-start,1f-end,.5f-center)
        var before=0f
        var after=1f
        for(l in peers){
            val a=if(horizontal)l.x else l.y
            val b=a+if(horizontal)l.width else l.height
            for(mark in listOf(a,(a+b)/2,b)){
                stops.add(mark-start);stops.add(mark-center);stops.add(mark-end)
            }
            if(b<=start+delta)before=maxOf(before,b)
            if(a>=end+delta)after=minOf(after,a)
        }
        if(after-before>=end-start)stops.add((before+after)/2-center)
        // Extend a row or column with the same gap as its last two members.
        val intervals=peers.filterNot{it.hidden}.map{
            if(horizontal)it.x to it.x+it.width else it.y to it.y+it.height
        }.sortedBy{it.first}
        for((a,b) in intervals.zipWithNext()){
            val gap=b.first-a.second
            if(gap>0f){
                stops.add(b.second+gap-start)
                stops.add(a.first-gap-end)
            }
        }
        val nearest=stops.minByOrNull{kotlin.math.abs(it-delta)}
        val grid=((start+delta)*divisions).roundToInt()/divisions-start
        return when{
            nearest!=null && kotlin.math.abs(nearest-delta)<=tolerance->nearest
            kotlin.math.abs(grid-delta)<=tolerance->grid
            else->delta
        }
    }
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
        value=if(target.kind=="Shape" && source.shapeStyle=="Custom")source.value else target.value,
        lineHeight=source.lineHeight,tracking=source.tracking,color=source.color,opacity=source.opacity,size=source.size,radius=source.radius,align=source.align,font=source.font,
        blur=source.blur,weight=source.weight,fillAngle=source.fillAngle,shadowX=source.shadowX,shadowY=source.shadowY,bold=source.bold,fontFile=source.fontFile,accent=source.accent,stroke=source.stroke,shadow=source.shadow,
        progressStyle=source.progressStyle,shapeStyle=source.shapeStyle,mask=source.mask,fillEnd=source.fillEnd,
        outline=source.outline,outlineColor=source.outlineColor,glow=source.glow,glowInk=source.glowInk,iconTint=source.iconTint,iconBackground=source.iconBackground
    )
}

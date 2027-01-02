package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.*

/** Lines placed as one centered group on a card. Positions are dp on the [SizeForms] sheet and stretch with the card. */
internal open class CardText(val c:Canvas,val w:Float,val h:Float,val size:SizeForms.Size,val plain:Typeface,val medium:Typeface,val bold:Typeface){
    class Line(val text:String,val size:Float,val face:Typeface,val color:Int)

    // Linear metrics keep a shrunken line from measuring wider than it did at full size.
    protected val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
    protected fun sx(v:Float)=v*w/size.width
    protected fun sy(v:Float)=v*h/size.height
    protected fun line(text:String,size:Float,face:Typeface,color:Int)=Line(text,size,face,color)
    protected fun set(l:Line,size:Float){p.style=Paint.Style.FILL;p.typeface=l.face;p.textSize=size;p.color=l.color;p.letterSpacing=if(l.face===bold)-.02f else -.01f}
    /** The size a line needs to fit, never under two thirds for names, which shorten instead. */
    protected fun sized(l:Line,room:Float):Float{
        set(l,l.size)
        val need=p.measureText(l.text)
        val least=if(l.face===bold)0f else .67f
        return if(need<=room)l.size else l.size*max(least,.98f*room/need)
    }
    protected fun shorten(text:String,room:Float):String{
        if(p.measureText(text)<=room)return text
        var end=text.length
        while(end>1 && p.measureText(text.substring(0,end).trimEnd()+"…")>room)end--
        return text.substring(0,end).trimEnd()+"…"
    }
    /** Breaks a title that is too long for a narrow column into two even lines. */
    protected fun wrapped(lines:List<Line>,room:Float)=lines.flatMap{l->
        set(l,l.size)
        val cuts=l.text.indices.filter{l.text[it]==' '}
        if(l.face!==medium || cuts.isEmpty() || p.measureText(l.text)*.85f<=room)listOf(l)
        else{
            val cut=cuts.minBy{max(p.measureText(l.text.substring(0,it)),p.measureText(l.text.substring(it+1)))}
            listOf(l.text.substring(0,cut),l.text.substring(cut+1)).map{Line(it,l.size*.9f,l.face,l.color)}
        }
    }
    protected fun put(l:Line,x:Float,middle:Float,room:Float,align:Paint.Align){
        val fit=sized(l,room)
        set(l,fit);p.textAlign=align
        val text=shorten(l.text,room+1)
        // Capitals and digits are .7 of the type size, so this centers what is visible.
        c.drawText(text,x,middle+fit*.35f,p)
    }
    protected fun stack(x:Float,top:Float,height:Float,room:Float,gap:Float,align:Paint.Align,lines:List<Line>){
        val shown=lines.filter{it.text.isNotBlank()}
        val tall=shown.map{sized(it,room)*.7f}
        var y=top+(height-tall.sum()-gap*(shown.size-1))/2
        shown.forEachIndexed{i,l->put(l,x,y+tall[i]/2,room,align);y+=tall[i]+gap}
    }
    /** A lead of a known width with lines beside it, centered together. Returns where the lead starts. */
    protected fun beside(lead:Float,space:Float,top:Float,height:Float,gap:Float,lines:List<Line>):Float{
        val edge=sx(16f)
        val room=w-2*edge-lead-space
        val names=wrapped(lines.filter{it.text.isNotBlank()},room)
        val wide=names.maxOfOrNull{l->val s=sized(l,room);set(l,s);min(room,p.measureText(l.text))}?:0f
        val total=lead+if(names.isEmpty())0f else space+wide
        val left=(w-total)/2
        stack(left+lead+space,top,height,room,gap,Paint.Align.LEFT,names)
        return left
    }
    protected fun center(top:Float,height:Float,gap:Float,vararg lines:Line)=stack(w/2,top,height,w-sx(28f),gap,Paint.Align.CENTER,lines.toList())
}

package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.max
import kotlin.math.min

/** The Text widget drawn as one card, so its large words and small line stay together at every size. */
internal object TextArt {
    /** The classic look: both lines on the left. */
    const val PLAIN="Plain"
    const val CENTERED="Centered"
    const val BAR="Bar"
    const val CARD="Card"
    fun option(look:String,size:SizeForms.Size)="Words $look ${size.name}"
    private val options=listOf(PLAIN,CENTERED,BAR,CARD).flatMap{look->SizeForms.Size.entries.map{option(look,it)}}.toSet()
    fun supports(option:String)=option in options

    /** The small line travels hidden beside the words. */
    fun under(p:Preset,l:CanvasLayer)=p.layers.firstOrNull{it.kind=="Text" && it.id!=l.id && it.value.isNotBlank()}

    class Style(val face:Typeface,val ink:Int,val grow:Float)
    private class Block(val lines:List<String>,val size:Float,val width:Float,val style:Style){
        val step=size*1.14f
        /** From the top of the capitals to the last baseline. */
        val height=step*(lines.size-1)+size*.7f
        val empty get()=lines.isEmpty()
    }
    private val none by lazy{Style(Typeface.DEFAULT,0,1f)}

    private fun paint(style:Style,size:Float)=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG).apply{
        typeface=style.face;textSize=size;letterSpacing=-.01f;color=style.ink
    }
    private fun wrap(text:String,p:Paint,width:Float):List<String>{
        val lines=ArrayList<String>()
        for(part in text.trim().lines()){
            var line=""
            for(word in part.split(' ').filter{it.isNotEmpty()}){
                val next=if(line.isEmpty())word else "$line $word"
                if(line.isEmpty() || p.measureText(next)<=width)line=next else{lines+=line;line=word}
            }
            if(line.isNotEmpty())lines+=line
        }
        return lines
    }
    /** The largest type, up to [most], that fits the area without breaking a word. */
    private fun fit(text:String,style:Style,most:Float,least:Float,width:Float,height:Float,rows:Int=99):Block{
        if(text.isBlank())return Block(emptyList(),0f,0f,style)
        var size=max(least,most*style.grow)
        while(true){
            val p=paint(style,size);var lines=wrap(text,p,width)
            val fits=lines.size<=rows && size*1.14f*(lines.size-1)+size<=height && lines.all{p.measureText(it)<=width}
            if(fits || size<=least){
                if(fits && lines.size>1 && '\n' !in text.trim()){
                    // Even lines read better than a full one over a single word.
                    var low=width*.4f;var high=width
                    repeat(8){val middle=(low+high)/2;val tried=wrap(text,p,middle)
                        if(tried.size<=lines.size && tried.all{p.measureText(it)<=middle})high=middle else low=middle}
                    lines=wrap(text,p,high)
                }else if(!fits){
                    val room=min(rows,((height-size)/(size*1.14f)).toInt()+1).coerceAtLeast(1)
                    val cut=lines.size>room
                    lines=lines.take(room).mapIndexed{i,line->
                        val more=cut && i==room-1
                        var end=line.length
                        while(end>1 && p.measureText(line.take(end)+if(more || end<line.length)"…" else "")>width)end--
                        line.take(end).trimEnd()+if(more || end<line.length)"…" else ""
                    }
                }
                return Block(lines,size,lines.maxOf{p.measureText(it)},style)
            }
            size=max(least,size-max(.5f,size*.02f))
        }
    }

    fun draw(c:Canvas,r:RectF,option:String,title:String,line:String,main:Style,small:Style?){
        val size=SizeForms.Size.valueOf(option.substringAfterLast(' '))
        val look=option.removePrefix("Words ").substringBeforeLast(' ')
        val unit=min(r.width()/size.width,r.height()/size.height)
        if(unit<=0)return
        c.save();c.translate(r.left,r.top);c.scale(unit,unit)
        val w=r.width()/unit;val h=r.height()/unit
        val quiet=small?:none
        fun put(b:Block,x:Float,top:Float,align:Paint.Align,ink:Int=b.style.ink){
            val p=paint(b.style,b.size).apply{textAlign=align;color=ink}
            b.lines.forEachIndexed{i,text->c.drawText(text,x,top+b.size*.7f+b.step*i,p)}
        }
        // Sizes in the order of Size: 2x1, 2x2, 4x1, 4x2, 4x4.
        fun pick(vararg f:Float)=f[size.ordinal]
        val minor=pick(14f,15f,17f,20f,26f)
        fun gap(a:Block,b:Block)=if(a.empty || b.empty)0f else b.size*.75f+a.size*.2f
        /** Both texts, sized together for an area. */
        fun pair(width:Float,height:Float,most:Float):Pair<Block,Block>{
            val b=fit(line,quiet,minor,minor*.72f,width,height*.45f,2)
            val room=height-if(b.empty)0f else b.height+b.size*.75f
            return fit(title,main,most,11f,width,room) to b
        }
        when(look){
            CARD->{
                val side=5f;val paper=if(Color.red(main.ink)>127)Color.rgb(13,13,13) else Color.WHITE
                val beside=size==SizeForms.Size.Row && line.isNotBlank() && title.isNotBlank()
                val foot=if(line.isBlank() || title.isBlank() || beside)0f else pick(34f,46f,0f,58f,92f)
                val card=RectF(side,side,if(beside)w*.62f else w-side,h-side-foot)
                val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=main.ink}
                c.drawRoundRect(card,8f,8f,p)
                val words=fit(title.ifBlank{line},main,pick(26f,44f,34f,58f,112f),11f,card.width()-pick(18f,20f,24f,24f,32f),card.height()-pick(16f,20f,20f,28f,36f))
                put(words,card.centerX(),card.centerY()-words.height/2,Paint.Align.CENTER,paper)
                if(beside){
                    val b=fit(line,quiet,17f,12f,w-side-card.right-22,h-28)
                    put(b,(card.right+w)/2,h/2-b.height/2,Paint.Align.CENTER)
                }else if(foot>0){
                    val b=fit(line,quiet,minor,11f,w-28,foot-6,2)
                    put(b,w/2,h-side/2-foot/2-b.height/2,Paint.Align.CENTER)
                }
            }
            PLAIN->{
                val x=pick(17f,21f,22f,26f,28f)
                val (a,b)=pair(w-x*2+pick(6f,8f,4f,0f,0f),h-pick(26f,34f,26f,40f,60f),pick(25f,24f,46f,54f,94f))
                val between=gap(a,b);val top=h/2-(a.height+between+b.height)/2
                put(a,x,top,Paint.Align.LEFT);put(b,x,top+a.height+between,Paint.Align.LEFT)
            }
            BAR->{
                val edge=pick(15f,17f,24f,28f,30f);val thick=if(w>260)5f else 4f;val x=edge+thick+pick(11f,11f,16f,17f,17f)
                val (a,b)=pair(w-x-pick(7f,11f,20f,22f,22f),h-pick(32f,40f,32f,44f,70f),pick(23f,38f,46f,64f,98f))
                val between=gap(a,b);val tall=a.height+between+b.height;val top=h/2-tall/2;val over=pick(6f,8f,6f,9f,12f)
                val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=main.ink}
                c.drawRoundRect(RectF(edge,top-over,edge+thick,top+tall+over),thick/2,thick/2,p)
                put(a,x,top,Paint.Align.LEFT);put(b,x,top+a.height+between,Paint.Align.LEFT)
            }
            else->{
                val (a,b)=pair(w-pick(20f,24f,32f,24f,34f),h-pick(22f,28f,24f,36f,50f),pick(27f,44f,50f,60f,112f))
                val between=gap(a,b);val top=h/2-(a.height+between+b.height)/2
                put(a,w/2,top,Paint.Align.CENTER);put(b,w/2,top+a.height+between,Paint.Align.CENTER)
            }
        }
        c.restore()
    }
}

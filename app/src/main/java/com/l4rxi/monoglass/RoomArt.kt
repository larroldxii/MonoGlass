package com.l4rxi.monoglass

import android.graphics.*
import kotlin.math.max
import kotlin.math.min

/** Home Assistant controls drawn for the sized layouts. [SizeForms] names the style in the control's shape. */
internal object RoomArt {
    /** Icon, reading and name on a tile that fills with light while it is on. */
    const val CARD="Room card"
    /** Only the reading, very large. */
    const val LEAD="Room lead"
    /** The same with its name above. */
    const val LEAD_NAME="Room lead name"
    /** Name and reading as one quiet line. */
    const val NOTE="Room note"
    const val NOTE_VALUE="Room note value"
    /** Icon and name on a tile. */
    const val BUTTON="Room button"
    const val BUTTON_ICON="Room button icon"
    /** A tile filled from the bottom up to the brightness. */
    const val FILL="Room fill"
    /** Reading over name, without a tile. */
    const val STAT="Room stat"
    const val LINE="Room line"
    const val LINE_RULE="Room line rule"
    /** The classic row, which grows with its box. */
    const val BADGE="Room badge"
    /** An icon tile beside the reading alone. */
    const val BADGE_VALUE="Room badge value"
    val styles=setOf(BADGE_VALUE,CARD,LEAD,LEAD_NAME,NOTE,NOTE_VALUE,BUTTON,BUTTON_ICON,FILL,STAT,LINE,LINE_RULE,BADGE)

    /** What a control says. [lead] is the large part, and [under] the words with it. */
    class Say(val lead:String,val under:String,val active:Boolean,val percent:Int?,val reading:Boolean)
    private val messages=setOf("Set entity","Connect","Check entity","Refresh","Unavailable")
    private const val stale="Stale · "
    private val degrees=Regex(" ?°[CF]$")

    fun say(name:String,option:String,status:String):Say{
        // Scenes and scripts have nothing to read.
        if(status==option && option in listOf("Activate scene","Run script"))return Say(name,"Tap to start",false,null,false)
        if(status in messages)return Say(name,status,false,null,false)
        val old=status.startsWith(stale)
        val now=status.removePrefix(stale)
        if(now in messages)return Say(name,now,false,null,false)
        val active=EditionArt.active(now)
        val percent=if(active)now.substringAfter("· ","").removeSuffix("%").toIntOrNull()?.coerceIn(0,100) else null
        val lead=if(percent!=null)"$percent%" else now.replace(degrees,"°").replace(" %","%")
        return Say(lead,if(old)"Not updated" else name,active,percent,true)
    }

    private fun fade(ink:Int,f:Float)=Color.argb((Color.alpha(ink)*f).toInt(),Color.red(ink),Color.green(ink),Color.blue(ink))
    private fun contrast(ink:Int)=(if(Color.red(ink)>127)13 else 255).let{Color.argb(Color.alpha(ink),it,it,it)}

    /** [size] is the type size in pixels. */
    fun draw(c:Canvas,r:RectF,style:String,name:String,option:String,status:String,ink:Int,size:Float,scale:Float,plain:Typeface,medium:Typeface,bold:Typeface){
        val say=say(name,option,status)
        val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG or Paint.LINEAR_TEXT_FLAG)
        val small=size*.32f+5.5f*scale
        val radius=8*scale
        fun fit(s:String,z:Float,face:Typeface,room:Float,least:Float):Float{
            p.typeface=face;p.textSize=z;p.letterSpacing=if(face===bold)-.02f else -.01f
            return z*(room/p.measureText(s).coerceAtLeast(1f)).coerceIn(least,1f)
        }
        fun words(s:String,x:Float,middle:Float,room:Float,z:Float,color:Int,face:Typeface,align:Paint.Align=Paint.Align.CENTER,least:Float=.7f):Float{
            p.textSize=fit(s,z,face,room,least)
            p.style=Paint.Style.FILL;p.color=color;p.textAlign=align
            var end=s.length
            while(end>1 && p.measureText(s.take(end)+if(end<s.length)"…" else "")>room+1)end--
            val shown=s.take(end)+if(end<s.length)"…" else ""
            c.drawText(shown,x,middle+p.textSize*.35f,p)
            return p.measureText(shown)
        }
        fun glyph(x:Float,y:Float,side:Float,color:Int)=FlatArt.glyph(c,RectF(x-side/2,y-side/2,x+side/2,y+side/2),EditionArt.roomIcon(option),color)
        // Names are longer than readings, so they start smaller.
        fun top(z:Float)=if(say.reading)z else z*.76f
        fun tile(on:Boolean){p.style=Paint.Style.FILL;p.color=if(on)ink else fade(ink,.085f);c.drawRoundRect(r,radius,radius,p)}
        fun pair(x:Float,middle:Float,room:Float,gap:Float,main:Int,soft:Int){
            val high=size*.7f;val low=small*.7f;val start=middle-(high+gap+low)/2
            words(say.lead,x,start+high/2,room,top(size),main,bold,least=if(say.reading).3f else .6f)
            words(say.under,x,start+high+gap+low/2,room,small,soft,plain)
        }
        when(style){
            CARD->{
                tile(say.active)
                val main=if(say.active)contrast(ink) else ink
                val side=min(size*1.25f,r.height()*.27f);val high=size*.7f;val low=small*.7f
                val gap=max(5*scale,(r.height()-side-high-low)/4)
                val start=r.centerY()-(side+high+low+gap*2)/2
                glyph(r.centerX(),start+side/2,side,main)
                words(say.lead,r.centerX(),start+side+gap+high/2,r.width()-10*scale,top(size),main,bold,least=if(say.reading).3f else .6f)
                words(say.under,r.centerX(),start+side+gap*2+high+low/2,r.width()-8*scale,small,fade(main,.64f),plain)
            }
            LEAD,LEAD_NAME->{
                if(!say.reading){
                    // Setup words would be unreadable at this size.
                    val z=min(size*.42f,26*scale)
                    words(say.lead,r.centerX(),r.centerY()-z*.62f,r.width(),z,ink,medium)
                    words(say.under,r.centerX(),r.centerY()+z*.62f,r.width(),z*.72f,fade(ink,.64f),plain)
                }else if(style==LEAD)words(say.lead,r.centerX(),r.centerY(),r.width(),size,ink,bold,least=.3f)
                else{
                    val z=size*.147f;val gap=z;val start=r.centerY()-(z*.7f+gap+size*.7f)/2
                    words(say.under,r.centerX(),start+z*.35f,r.width(),z,ink,medium)
                    words(say.lead,r.centerX(),start+z*.7f+gap+size*.35f,r.width(),size,ink,bold,least=.3f)
                }
            }
            NOTE,NOTE_VALUE->words(if(!say.reading)say.lead+": "+say.under else if(style==NOTE_VALUE)say.lead else name+" "+say.lead,
                r.centerX(),r.centerY(),r.width(),size,fade(ink,.64f),plain)
            BUTTON,BUTTON_ICON->{
                tile(say.active)
                val main=if(say.active)contrast(ink) else ink
                if(style==BUTTON_ICON)glyph(r.centerX(),r.centerY(),min(size*1.9f,min(r.width(),r.height())*.6f),main)
                else{
                    val side=size*1.5f;val space=size*.45f;val room=r.width()-side-space-16*scale
                    val z=fit(name,size,medium,room,.7f);p.textSize=z
                    val left=r.centerX()-(side+space+min(room,p.measureText(name)))/2
                    glyph(left+side/2,r.centerY(),side,main)
                    words(name,left+side+space,r.centerY(),room,size,main,medium,Paint.Align.LEFT)
                }
            }
            FILL->{
                tile(false)
                val share=if(!say.active)0f else (say.percent?:100)/100f
                val edge=r.bottom-r.height()*share
                val outline=Path().apply{addRoundRect(r,radius,radius,Path.Direction.CW)}
                if(share>0){
                    c.save();c.clipPath(outline)
                    p.style=Paint.Style.FILL;p.color=ink
                    c.drawRoundRect(r.left,edge,r.right,r.bottom+radius,radius,radius,p)
                    c.restore()
                }
                // The same words twice, so they stay readable wherever the light ends.
                val tall=size*.7f+size*.3f+small*.7f;val pad=4*scale
                val rest=r.top+r.height()*.655f
                val middle=when{
                    edge<=rest-tall/2-pad || edge>=rest+tall/2+pad->rest
                    // Keep the edge of the light from crossing the words.
                    edge+pad+tall<=r.bottom-pad->edge+pad+tall/2
                    else->edge-pad-tall/2
                }
                fun inside(color:Int){
                    glyph(r.centerX(),r.top+r.height()*.18f,min(size*.8f,r.height()*.22f),color)
                    pair(r.centerX(),middle,r.width()-10*scale,size*.3f,color,fade(color,.66f))
                }
                c.save();c.clipRect(r.left,r.top,r.right,edge);inside(ink);c.restore()
                c.save();c.clipRect(r.left,edge,r.right,r.bottom);inside(contrast(ink));c.restore()
            }
            STAT->pair(r.centerX(),r.centerY(),r.width()-4*scale,size*.32f,ink,fade(ink,.64f))
            LINE,LINE_RULE->{
                val side=size*1.4f;val left=r.left+side+size*.6f
                glyph(r.left+side/2,r.centerY(),side,ink)
                val value=if(say.reading)say.lead else say.under
                val used=if(say.reading)words(value,r.right,r.centerY(),r.width()*.5f,size*1.2f,ink,medium,Paint.Align.RIGHT)
                    else words(value,r.right,r.centerY(),r.width()*.5f,size*.85f,fade(ink,.64f),plain,Paint.Align.RIGHT)
                words(name,left,r.centerY(),r.right-left-used-8*scale,size,ink,medium,Paint.Align.LEFT)
                if(style==LINE_RULE){p.color=fade(ink,.13f);c.drawRect(r.left,r.bottom-scale,r.right,r.bottom,p)}
            }
            BADGE_VALUE->{
                val side=min(r.height()*.8f,r.width()*.45f);val left=r.left+side+size*.6f
                FlatArt.tile(c,RectF(r.left,r.centerY()-side/2,r.left+side,r.centerY()+side/2),ink,say.active){box,tint->FlatArt.glyph(c,box,EditionArt.roomIcon(option),tint)}
                words(say.lead,left,r.centerY(),r.right-left,top(size),ink,medium,Paint.Align.LEFT,.6f)
            }
            BADGE->{
                val side=min(r.height()*.8f,r.width()*.3f);val left=r.left+side+size*.75f
                FlatArt.tile(c,RectF(r.left,r.centerY()-side/2,r.left+side,r.centerY()+side/2),ink,say.active){box,tint->FlatArt.glyph(c,box,EditionArt.roomIcon(option),tint)}
                val low=size*.74f;val gap=size*.5f;val start=r.centerY()-(size*.7f+gap+low*.7f)/2
                words(name,left,start+size*.35f,r.right-left,size,ink,medium,Paint.Align.LEFT)
                words(if(status==option)say.under else status,left,start+size*.7f+gap+low*.35f,r.right-left,low,fade(ink,.64f),plain,Paint.Align.LEFT)
            }
        }
    }
}

package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import android.media.MediaMetadata
import android.media.session.PlaybackState
import android.text.TextPaint
import android.widget.RemoteViews
import kotlin.math.*

/** Artwork, record and waveform for the sized music layouts, and the home screen loop that moves them. */
internal object PlayerParts {
    /** Album art forms. An edge record runs off the left side of the card. */
    const val ART="Cover art"
    const val DISC="Record"
    const val EDGE="Record edge"
    val records=setOf(DISC,EDGE)
    const val WAVE="Song wave"
    const val SCRIM="Scrim"
    const val BUTTON="Filled"
    /** A title that may take a second line. */
    const val WRAP="Two lines"

    /** One turn of the record, and one repeat of the wave. */
    const val period=3000L
    private const val frames=24
    private const val label=.36f

    private fun sleeve(r:RectF,kind:String):RectF {
        val d=if(kind==EDGE)r.width()*1.1f else min(r.width(),r.height())
        val x=if(kind==EDGE)r.right-d/2 else r.centerX()
        return RectF(x-d/2,r.centerY()-d/2,x+d/2,r.centerY()+d/2)
    }
    private fun center(r:RectF,kind:String):RectF {
        val box=sleeve(r,kind)
        val half=box.width()*label/2
        return RectF(box.centerX()-half,box.centerY()-half,box.centerX()+half,box.centerY()+half)
    }

    /** The turning middle: the album art, or a plain label with a note when there is none. */
    private fun spindle(c:Canvas,r:RectF,art:Bitmap?,angle:Float,alpha:Int){
        val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        c.save();c.rotate(angle,r.centerX(),r.centerY())
        if(art!=null){
            val side=min(art.width,art.height).toFloat()
            p.shader=BitmapShader(art,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP).apply{
                setLocalMatrix(Matrix().apply{
                    setTranslate(-(art.width-side)/2,-(art.height-side)/2)
                    postScale(r.width()/side,r.height()/side);postTranslate(r.left,r.top)
                })
            }
        }else p.color=0xff3a3a3a.toInt()
        p.alpha=alpha
        c.drawOval(r,p)
        if(art==null)FlatArt.glyph(c,RectF(r).apply{inset(r.width()*.26f,r.height()*.26f)},"Music",Color.argb(alpha,230,230,230))
        c.restore()
        if(art==null)return
        p.shader=null;p.color=0xff0d0d0d.toInt()
        c.drawCircle(r.centerX(),r.centerY(),r.width()*.07f,p)
    }

    fun record(c:Canvas,r:RectF,kind:String,corner:Float,opacity:Int,art:Bitmap?,angle:Float){
        val box=sleeve(r,kind)
        val radius=box.width()/2;val x=box.centerX();val y=box.centerY()
        val alpha=opacity*255/100
        c.save()
        // The record follows the rounded corners of the card it runs off.
        if(kind==EDGE)c.clipPath(Path().apply{addRoundRect(RectF(r.left,r.top,r.right+corner*2,r.bottom),corner,corner,Path.Direction.CW)})
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        p.color=Color.argb(alpha,27,27,27);c.drawCircle(x,y,radius,p)
        p.color=Color.argb(alpha*18/255,255,255,255)
        for(start in listOf(-63f,117f))c.drawArc(box,start,29f,true,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=radius*.008f;p.color=Color.argb(alpha,46,46,46)
        var groove=radius*.95f
        while(groove>radius*label*1.15f){c.drawCircle(x,y,groove,p);groove-=radius*.055f}
        p.strokeWidth=radius*.012f;p.color=Color.argb(alpha,56,56,56);c.drawCircle(x,y,radius-p.strokeWidth/2,p)
        spindle(c,center(r,kind),art,angle,alpha)
        c.restore()
    }

    /** A quiet tile where the cover will be. */
    fun empty(c:Canvas,r:RectF,corner:Float,ink:Int){
        c.drawRoundRect(r,corner,corner,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=Color.argb(Color.alpha(ink)*9/100,Color.red(ink),Color.green(ink),Color.blue(ink))})
        val half=min(min(r.width(),r.height())*.2f,r.height()/2)
        FlatArt.glyph(c,RectF(r.centerX()-half,r.centerY()-half,r.centerX()+half,r.centerY()+half),"Music",Color.argb(Color.alpha(ink)*60/100,Color.red(ink),Color.green(ink),Color.blue(ink)))
    }

    /** Bars with a shape of their own for each song. Without a length, such as for radio, they are all lit. */
    fun wave(c:Canvas,r:RectF,ink:Int,scale:Float,song:String,fraction:Float?,phase:Float?,spectrum:FloatArray?){
        val n=(r.width()/(7*scale)).roundToInt().coerceIn(8,60)
        val step=r.width()/n
        val random=java.util.Random(song.hashCode().toLong())
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        repeat(n){i->
            val shape=(.24f+.76f*(abs(sin(i*.55f+random.nextFloat())*.5f+sin(i*1.37f+1)*.3f)+random.nextFloat()*.25f)).coerceAtMost(1f)
            val offset=random.nextFloat()*2*PI.toFloat()
            val speed=1+random.nextInt(3)
            val level=spectrum?.getOrNull(i*(spectrum.size-1)/n)?.coerceIn(.08f,1f)
                ?:if(phase==null)shape else shape*(.64f+.36f*sin(2*PI.toFloat()*phase*speed+offset))
            val half=max(r.height()*level/2,step*.28f)
            val x=r.left+(i+.5f)*step
            p.color=if(fraction==null || (i+.5f)/n<=fraction)ink else Color.argb(Color.alpha(ink)*27/100,Color.red(ink),Color.green(ink),Color.blue(ink))
            c.drawRoundRect(x-step*.28f,r.centerY()-half,x+step*.28f,r.centerY()+half,step*.28f,step*.28f,p)
        }
    }

    /** Darkens the lower part of a full-size cover so the title stays readable on any art. */
    fun scrim(c:Canvas,r:RectF,corner:Float,opacity:Int){
        val p=Paint(Paint.ANTI_ALIAS_FLAG)
        val dark=Color.argb(opacity*242/100,13,13,13)
        p.shader=LinearGradient(0f,r.top,0f,r.bottom,intArrayOf(Color.argb(0,13,13,13),dark,dark),floatArrayOf(0f,.62f,1f),Shader.TileMode.CLAMP)
        c.drawPath(Path().apply{addRoundRect(r,floatArrayOf(0f,0f,0f,0f,corner,corner,corner,corner),Path.Direction.CW)},p)
    }

    fun button(c:Canvas,r:RectF,ink:Int,playing:Boolean){
        val d=min(r.width(),r.height())/2
        c.drawCircle(r.centerX(),r.centerY(),d,Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink})
        val light=(Color.red(ink)*299+Color.green(ink)*587+Color.blue(ink)*114)/1000>128
        FlatArt.glyph(c,RectF(r.centerX()-d*.5f,r.centerY()-d*.5f,r.centerX()+d*.5f,r.centerY()+d*.5f),
            if(playing)"Pause" else "Play",if(light)0xff0d0d0d.toInt() else Color.WHITE)
    }

    /** Breaks a long title at a space. What does not fit on the second line is cut there. */
    fun wrap(s:String,face:Typeface,size:Float,room:Float):String {
        val p=TextPaint().apply{typeface=face;textSize=size}
        if(p.measureText(s)<=room)return s
        val spaces=s.indices.filter{s[it]==' '}
        val at=spaces.lastOrNull{p.measureText(s,0,it)<=room}?:return s
        return s.take(at)+"\n"+s.drop(at+1)
    }

    /** Pictures for one part of the card, so they can be sharper and change more often than a loop over all of it. */
    class Loop(val box:RectF,val frames:List<Bitmap>,val tint:Int?)

    fun moving(l:CanvasLayer)=!l.hidden && l.rotation==0 && (l.kind=="Album art" && l.option in records || l.kind=="Music bars" && l.option==WAVE)

    fun loop(ctx:Context,p:Preset,w:Float,h:Float,scale:Float,now:Long=android.os.SystemClock.elapsedRealtime()):Loop?{
        if(!p.kit.home.live || p.layout.alpha==0)return null
        val l=p.layers.firstOrNull(::moving)?:return null
        if(LiveMotion.reduced(ctx) || savingPower(ctx))return null
        val ctrl=Music.controller(ctx,p.kit.player)
        val state=ctrl?.playbackState
        if(state?.state!=PlaybackState.STATE_PLAYING)return null
        val meta=ctrl.metadata
        val length=meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L
        val art=if(l.kind=="Album art")Music.art(ctrl) else null
        return frames(p,l,w,h,scale,art,song(meta),if(length>0)(Music.positionAt(state,length).toFloat()/length).coerceIn(0f,1f) else null,now)
    }
    fun song(meta:MediaMetadata?)=meta?.getString(MediaMetadata.METADATA_KEY_TITLE)?:meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).orEmpty()

    /**
     * At most 24 pictures of 64 KB for each size. They start where the last set would be by now.
     * Bars are one color at different strengths, so they only store that and get four times the detail.
     */
    fun frames(p:Preset,l:CanvasLayer,w:Float,h:Float,scale:Float,art:Bitmap?,song:String,fraction:Float?,now:Long):Loop {
        val r=p.layout.box(l,w,h)
        val box=if(l.kind=="Album art")center(r,l.option) else r
        val bars=l.kind=="Music bars"
        val factor=min(1f,sqrt((if(bars)65536f else 16384f)/(box.width()*box.height())))
        val width=(box.width()*factor).toInt().coerceAtLeast(1);val height=(box.height()*factor).toInt().coerceAtLeast(1)
        val ink=Color.parseColor(l.color)
        val alpha=l.opacity*p.layout.alpha*255/10000
        val start=(now%period).toFloat()/period
        // A large cover is reduced once instead of for every picture.
        val small=art?.let{Bitmap.createScaledBitmap(it,max(1,width*it.width/min(it.width,it.height)),max(1,height*it.height/min(it.width,it.height)),true)}
        return Loop(box,List(frames){i->
            val phase=(start+i.toFloat()/frames)%1f
            Bitmap.createBitmap(width,height,if(bars)Bitmap.Config.ALPHA_8 else Bitmap.Config.ARGB_8888).also{b->
                val c=Canvas(b)
                val all=RectF(0f,0f,width.toFloat(),height.toFloat())
                if(!bars)spindle(c,all,small,phase*360,alpha)
                else wave(c,all,Color.argb(alpha,Color.red(ink),Color.green(ink),Color.blue(ink)),scale*factor,song,fraction,phase,null)
            }
        },if(bars)ink else null)
    }

    /** Puts the loop in its place on the card, in pixels. */
    fun show(ctx:Context,v:RemoteViews,loop:Loop,w:Float,h:Float){
        val b=loop.box
        v.removeAllViews(R.id.live_loop)
        v.setViewPadding(R.id.live_loop,b.left.roundToInt(),b.top.roundToInt(),(w-b.right).roundToInt().coerceAtLeast(0),(h-b.bottom).roundToInt().coerceAtLeast(0))
        loop.frames.forEach{frame->
            v.addView(R.id.live_loop,RemoteViews(ctx.packageName,R.layout.live_frame).apply{
                setImageViewBitmap(R.id.live_frame,frame)
                loop.tint?.let{setInt(R.id.live_frame,"setColorFilter",it)}
            })
        }
    }
}

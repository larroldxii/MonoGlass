package com.l4rxi.monoglass

import android.content.Context
import android.graphics.*
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.widget.RemoteViews
import kotlin.math.*

internal object LiveMotion {
    const val frames=12
    const val period=2880L
    fun supports(l:CanvasLayer)=!l.hidden && l.rotation==0 && (l.kind in listOf("Clock","Weather","Music bars") ||
        l.kind=="Ring" && l.option=="Battery" || l.kind=="Album art" && l.spin && l.mask=="Circle")

    fun low(level:Int?,charging:Boolean)=level!=null && level<=20 && !charging
    fun reduced(c:Context)=c.getSharedPreferences("studio_appearance",0).getBoolean("reduced",false)
    fun refresh(c:Context){
        val store=Store(c)
        GlassWidget.ids(c).forEach{id->
            val p=store.widget(id)?:return@forEach
            if(p.kit.home.live || p.kit.pages.isNotEmpty())runCatching{GlassWidget.render(c,id)}
                .onFailure{StudioDiagnostics.record(c,"Motion refresh failed",it)}
        }
    }

    // Host-local overlays keep native clocks, text and hit targets at full resolution.
    // 12 frames × 9,216 pixels × 4 bytes maximum per responsive size.
    fun loop(c:Context,p:Preset,w:Int,h:Int,scale:Float):List<RemoteViews>{
        if(!p.kit.home.live || p.layout.alpha==0 || reduced(c) || savingPower(c))return emptyList()
        val layers=p.layers.filter{supports(it) && it.option!=PlayerParts.WAVE}
        if(layers.isEmpty())return emptyList()
        val charging=c.getSystemService(BatteryManager::class.java)?.isCharging==true
        val sky=if(layers.any{it.kind=="Weather"})Weather.conditionFor(c,p) else null
        val ctrl=if(layers.any{it.kind=="Album art" || it.kind=="Music bars"})Music.controller(c,p.kit.player) else null
        val playing=ctrl?.playbackState?.state==PlaybackState.STATE_PLAYING
        if(layers.none{it.kind=="Clock" || it.kind=="Ring" && charging ||
                it.kind=="Weather" && sky in Atmosphere.conditions ||
                playing && it.kind in listOf("Album art","Music bars")})return emptyList()
        val art=if(playing && layers.any{it.kind=="Album art"})Music.art(ctrl) else null
        val factor=min(1f,sqrt(9216f/(w*h)))
        val width=(w*factor).toInt().coerceAtLeast(1)
        val height=(h*factor).toInt().coerceAtLeast(1)
        return List(frames){i->
            val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
            val canvas=Canvas(bitmap)
            val phase=i.toFloat()/frames
            if(sky!=null)Atmosphere.draw(canvas,p,width,height,scale*factor,sky,i*240L,loop=true)
            draw(canvas,p,width,height,phase,charging,playing,art,true)
            RemoteViews(c.packageName,R.layout.live_frame).apply{setImageViewBitmap(R.id.live_frame,bitmap)}
        }
    }

    fun draw(c:Canvas,p:Preset,w:Int,h:Int,phase:Float,charging:Boolean,playing:Boolean,art:Bitmap?,host:Boolean){
        val angle=phase*360f
        val pulse=.5f-.5f*cos(phase*2f*PI.toFloat())
        val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply{strokeCap=Paint.Cap.ROUND}
        p.layers.filter(::supports).forEach{l->
            val r=p.layout.box(l,w.toFloat(),h.toFloat())
            val d=min(r.width(),r.height())
            val alpha=l.opacity/100f*(if(host)p.layout.alpha/100f else 1f)
            paint.color=Color.parseColor(l.color)
            paint.alpha=(255*alpha).toInt()
            paint.style=Paint.Style.FILL
            c.save()
            c.clipRect(r)
            when(l.kind){
                "Clock"->{
                    val y=r.bottom-d*.035f
                    val span=r.width()*.48f
                    val x=r.centerX()+span*(pulse-.5f)
                    paint.strokeWidth=max(1f,d*.014f)
                    paint.alpha=(55*alpha).toInt()
                    c.drawLine(r.centerX()-span/2,y,r.centerX()+span/2,y,paint)
                    paint.alpha=((150+105*pulse)*alpha).toInt()
                    c.drawCircle(x,y,max(.8f,d*.022f),paint)
                }
                "Ring"->if(charging){
                    c.rotate(angle,r.centerX(),r.centerY())
                    paint.style=Paint.Style.STROKE
                    paint.strokeWidth=max(1f,d*.025f)
                    val radius=d*.48f
                    for(i in 0..6){
                        paint.alpha=((35+35*i)*alpha).toInt()
                        c.drawArc(r.centerX()-radius,r.centerY()-radius,r.centerX()+radius,r.centerY()+radius,i*12f,10f,false,paint)
                    }
                }
                "Music bars"->if(host && playing && l.option!=PlayerParts.WAVE){
                    PlaybackStyle.waveform(c,r,paint,"Mirror",phase*2f*PI.toFloat(),null)
                }
                "Album art"->if(host && playing){
                    val radius=d/2
                    c.translate(r.centerX(),r.centerY())
                    c.rotate(angle)
                    val label=radius*if(l.option in listOf("Groove","Tonearm")) .345f else .6f
                    paint.style=Paint.Style.STROKE
                    paint.alpha=(110*alpha).toInt()
                    paint.strokeWidth=max(1f,d*.012f)
                    c.drawArc(-radius*.83f,-radius*.83f,radius*.83f,radius*.83f,10f,44f,false,paint)
                    if(art!=null){
                        c.clipPath(Path().apply{addCircle(0f,0f,label,Path.Direction.CW)})
                        val side=min(art.width,art.height)
                        val x=(art.width-side)/2
                        val y=(art.height-side)/2
                        paint.alpha=(255*alpha).toInt()
                        c.drawBitmap(art,Rect(x,y,x+side,y+side),RectF(-label,-label,label,label),paint)
                    }
                }
            }
            c.restore()
        }
    }
}

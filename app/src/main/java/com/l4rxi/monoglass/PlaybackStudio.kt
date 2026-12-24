package com.l4rxi.monoglass

import android.graphics.*
import android.media.MediaMetadata
import android.media.session.PlaybackState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.*

internal object PlaybackStyle {
    val modes=listOf("Bars","Wave","Dots","Steps","Ribbon","Mirror")
    fun eligible(l:CanvasLayer)=l.kind=="Album art" && l.action in listOf("None","Toggle details") &&
        !l.hidden && !l.locked && l.blur==0 && l.rotation==0 && l.showWhen=="Always" &&
        l.width*l.height<.85f
    fun canFlip(p:Preset)=p.layers.any(::eligible) && p.layers.none{
        it.showWhen!="Always" || it.action=="Toggle details" && (!p.kit.flipCover || !eligible(it))
    }
    fun flip(p:Preset,enabled:Boolean):Preset{
        if(enabled && !canFlip(p) || !enabled && !p.kit.flipCover)return p
        return p.copy(kit=p.kit.copy(flipCover=enabled),layers=p.layers.map{
            when{
                enabled && eligible(it)->it.copy(action="Toggle details")
                !enabled && it.kind=="Album art" && it.action=="Toggle details"->it.copy(action="None")
                else->it
            }
        })
    }
    // Suppress only a small, centered vinyl hub while the record is turned over.
    fun spindle(art:CanvasLayer,l:CanvasLayer)=l.kind=="Shape" && l.shapeStyle=="Circle" && l.action=="None" &&
        l.width<=art.width*.2f && l.height<=art.height*.2f &&
        abs(l.x+l.width/2-art.x-art.width/2)<=.012f && abs(l.y+l.height/2-art.y-art.height/2)<=.012f

    fun supports(kind:String,actions:Long):Boolean{
        if(actions==0L)return true
        val mask=when(kind){
            "Previous"->PlaybackState.ACTION_SKIP_TO_PREVIOUS
            "Next"->PlaybackState.ACTION_SKIP_TO_NEXT
            else->return true
        }
        return actions and mask!=0L
    }

    private val palette=java.util.WeakHashMap<Bitmap,Pair<Int,Int>>()
    @Synchronized fun tint(image:Bitmap):Int{
        palette[image]?.takeIf{it.first==image.generationId}?.let{return it.second}
        val color=runCatching{
            var total=0;var r=0;var g=0;var b=0
            for(y in 0..6)for(x in 0..6){
                val c=image.getPixel((2*x+1)*image.width/14,(2*y+1)*image.height/14)
                val red=Color.red(c);val green=Color.green(c);val blue=Color.blue(c)
                val weight=(maxOf(red,green,blue)-minOf(red,green,blue)+8)*Color.alpha(c)/255
                total+=weight;r+=red*weight;g+=green*weight;b+=blue*weight
            }
            Color.rgb(r/total.coerceAtLeast(1),g/total.coerceAtLeast(1),b/total.coerceAtLeast(1))
        }.getOrDefault(Color.GRAY)
        palette[image]=image.generationId to color
        return color
    }

    fun glow(c:Canvas,art:Bitmap){
        val color=tint(art) and 0xffffff
        val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            shader=LinearGradient(0f,0f,c.width.toFloat(),c.height.toFloat(),
                intArrayOf(color or 0x57000000,color or 0x19000000,color or 0x35000000),null,Shader.TileMode.CLAMP)
            xfermode=PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP)
        }
        c.drawPaint(brush)
    }

    fun waveform(c:Canvas,r:RectF,paint:Paint,mode:String,phase:Float,spectrum:FloatArray?){
        val path=Path()
        val step=r.width()/48
        for(i in 0..48){
            val x=r.left+i*step
            val envelope=sin(i*PI/48).toFloat()
            val level=spectrum?.getOrNull(i*31/48)?.coerceIn(0f,1f)
            val y=envelope*r.height()*.43f*(level?:abs(sin(i*.29f+phase)*.65f+sin(i*.72f-phase)*.35f))
            if(mode=="Mirror") {
                val h=max(y,r.height()*.04f)
                c.drawRoundRect(x-step*.3f,r.centerY()-h,x+step*.3f,r.centerY()+h,step*.3f,step*.3f,paint)
            }else{
                val py=r.centerY()+y*sin(i*.63f+phase)
                if(i==0)path.moveTo(x,py)else path.lineTo(x,py)
            }
        }
        if(mode=="Ribbon")c.drawPath(path,Paint(paint).apply{
            style=Paint.Style.STROKE;strokeJoin=Paint.Join.ROUND;strokeWidth=max(1f,r.height()*.07f)
        })
    }
}

// Keep media queries independent of the preview's animation rate.
data class PlaybackFrame(val state:PlaybackState?,val metadata:MediaMetadata?,val art:Bitmap?)
@Composable internal fun rememberPlayback(p:Preset,active:Boolean):PlaybackFrame?{
    val context=LocalContext.current
    val player=p.kit.player
    val media=WidgetHealth.media(p)
    var frame by remember(player,p.id,media){mutableStateOf<PlaybackFrame?>(null)}
    LaunchedEffect(active,player,p.id,media){
        if(!active || !media)return@LaunchedEffect
        while(true){
            val ctrl=Music.controller(context,player)
            val next=runCatching{PlaybackFrame(ctrl?.playbackState,ctrl?.metadata,Music.art(ctrl))}
                .getOrElse{PlaybackFrame(null,null,null)}
            val old=frame?.art
            val art=next.art
            if(old!=null && art!=null && old!==art && !LiveMotion.reduced(context) && !savingPower(context) && !old.sameAs(art)){
                for(i in 1..4){
                    val mix=Bitmap.createBitmap(art.width,art.height,Bitmap.Config.ARGB_8888)
                    val target=Rect(0,0,mix.width,mix.height)
                    Canvas(mix).apply{
                        drawBitmap(old,null,target,Paint(Paint.FILTER_BITMAP_FLAG))
                        drawBitmap(art,0f,0f,Paint().apply{alpha=i*51})
                    }
                    frame=next.copy(art=mix)
                    delay(60)
                }
            }
            frame=next
            delay(if(savingPower(context))4000L else 1200L)
        }
    }
    return frame
}

internal fun Preset.animatedNow(frame:PlaybackFrame?)=motionLayers() &&
    (frame?.state?.state==PlaybackState.STATE_PLAYING || layers.any{!it.hidden && (it.kind=="GIF" || it.option=="Charging bar" || kit.home.live && it.kind in listOf("Clock","Ring"))})

@Composable internal fun PlayerAppearance(p:Preset,change:(Preset)->Unit){
    Text("Music player",style=MaterialTheme.typography.titleMedium)
    Options(Kit.players,p.kit.player){change(p.copy(kit=p.kit.copy(player=it)))}
    FilterChip(p.kit.albumGlow,{change(p.copy(kit=p.kit.copy(albumGlow=!p.kit.albumGlow)))},
        {Text("Album glow")},modifier=Modifier.testTag("album_glow"))
    if(p.kit.albumGlow)Text("A tint from the current cover follows the glass. Clear backgrounds stay clear.",fontSize=12.sp)
    if(!p.kit.home.record && (p.kit.flipCover || PlaybackStyle.canFlip(p))){
        val flip=p.kit.flipCover
        FilterChip(flip,{change(PlaybackStyle.flip(p,!flip))},{Text("Tap artwork for details")},
            modifier=Modifier.testTag("flip_artwork"))
        if(flip)Text("Tap the cover to show track time and progress. Tap again to return.",fontSize=12.sp)
    }
    if(p.layers.any{it.kind=="Music bars"&&!it.locked}){
        Text("Visualizer")
        Options(PlaybackStyle.modes,p.layers.first{it.kind=="Music bars"&&!it.locked}.option.ifBlank{"Bars"}){mode->
            change(p.copy(layers=p.layers.map{if(it.kind=="Music bars"&&!it.locked)it.copy(option=mode) else it}))
        }
    }
    Text("Studio animates during playback. Home screen artwork stays still.",fontSize=12.sp)
}

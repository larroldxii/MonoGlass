package com.l4rxi.monoglass

import android.graphics.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.sin

// Each particle's position is a function of elapsed time so a paused
// preview never has to catch up or keep a simulation running in the background.
internal object Atmosphere {
    val conditions=setOf("Clear","Cloudy","Fog","Rain","Drizzle","Snow","Thunderstorm")
    fun draw(c:Canvas,p:Preset,w:Int,h:Int,scale:Float,sky:String,ms:Long,loop:Boolean=false){
        if(sky !in conditions)return
        val ink=if(QuickStyles.light(p.glassStyle))Color.BLACK else Color.WHITE
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;strokeCap=Paint.Cap.ROUND}
        val unit=minOf(w,h).toFloat()
        c.save()
        c.clipPath(p.finish.outline(RectF(0f,0f,w.toFloat(),h.toFloat()),p.radius*scale,scale))
        when(sky){
            "Clear"->{
                val phase=sin(if(loop)ms*2*Math.PI/LiveMotion.period else ms/3800.0).toFloat()
                paint.shader=RadialGradient(w*(.68f+.14f*phase),h*.08f,unit*.82f,ink,ink and 0xffffff,Shader.TileMode.CLAMP)
                paint.alpha=36+(phase*12).toInt()
                c.drawPaint(paint)
            }
            "Cloudy","Fog"->repeat(4){i->
                val period=23000L+i*4000L
                val x=if(loop).2f+i*.19f+.06f*sin(ms*2*Math.PI/LiveMotion.period+i).toFloat() else ((ms%period).toFloat()/period+i*.31f)%1f
                val y=h*(.14f+i*.19f)
                c.save()
                c.translate(x*w*2-w*.5f,y)
                c.scale(w*.55f,unit*.22f)
                paint.shader=RadialGradient(0f,0f,1f,ink,ink and 0xffffff,Shader.TileMode.CLAMP)
                paint.alpha=41
                c.drawCircle(0f,0f,1f,paint)
                c.restore()
            }
            else->{
                val snow=sky=="Snow"
                repeat(if(sky=="Drizzle")16 else 34){i->
                    val period=if(loop)LiveMotion.period else (if(snow)6100L else 1700L)+i*193L%1200L
                    val t=((ms%period).toFloat()/period+i*.618f)%1f
                    val x=w*((i*.437f+.12f)%1f)+unit*(if(snow).036f*sin(if(loop)t*2*Math.PI+i else ms/940.0+i).toFloat() else .10f*(.5f-t))
                    val y=h*(t*1.14f-.07f)
                    paint.alpha=45+i*31%64
                    paint.strokeWidth=maxOf(1f,unit*.005f)
                    if(snow)c.drawCircle(x,y,unit*(.005f+i%3*.002f),paint)
                    else c.drawLine(x,y,x-unit*.009f,y+unit*.058f,paint)
                }
            }
        }
        c.restore()
    }
}

@Composable internal fun MotionSample(p:Preset,size:String){
    val weather=p.layers.any{it.kind=="Weather" && !it.hidden}
    if(!weather && !p.layers.any{!it.hidden && (it.kind=="Album art" || it.kind=="Music bars" || it.kind=="Track title")})return
    var open by rememberSaveable(p.id){mutableStateOf(false)}
    OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth().testTag("motion_sample")){
        Text(if(weather)"Preview weather effects" else "Preview playback")
    }
    if(!open)return
    val context=LocalContext.current
    var sky by rememberSaveable(p.id){mutableStateOf("Clear")}
    val allowed=motionAllowed()
    var paused by rememberSaveable(p.id){mutableStateOf(false)}
    val running=foregroundPreview() && allowed && !paused
    var ms by rememberSaveable(p.id){mutableLongStateOf(0L)}
    LaunchedEffect(running){
        if(running)while(true){
            kotlinx.coroutines.delay(100)
            ms+=100L
        }
    }
    AlertDialog(onDismissRequest={open=false},title={Text(if(weather)"Weather preview" else "Playback preview")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            val placed=LocalHomeSize.current
            val (model,w,h,scale)=remember(p,size,placed){previewFrame(p,size,placed)}
            val image=remember(model,ms,sky,allowed){
                CanvasArt.render(context,model,w,h,scale,sample=true,
                    animationMs=if(allowed)ms else 0L,sky=if(weather)sky else null)
            }
            PreviewScene(Modifier.fillMaxWidth().height(180.dp)){
                Image(image.asImageBitmap(),"Sample widget",Modifier.fillMaxSize().padding(8.dp))
            }
            if(weather)Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                listOf("Clear","Cloudy","Rain","Snow").forEach{name->
                    FilterChip(sky==name,{sky=name},{Text(name)})
                }
            }
            Text("Sample data. Motion is limited to previews. Home screen widgets update in steps.")
            if(!allowed)Text("Motion is off while saving power or reducing motion.")
        }
    },confirmButton={TextButton(onClick={open=false}){Text("Done")}},
        dismissButton={if(allowed)TextButton(onClick={paused=!paused}){Text(if(paused)"Resume" else "Pause")}})
}

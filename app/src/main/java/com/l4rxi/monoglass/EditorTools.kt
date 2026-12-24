package com.l4rxi.monoglass

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

internal fun wallpaperGray(c:Context):Int=wallpaperTone(c)?:36
internal fun wallpaperTone(c:Context):Int? {
    if(android.os.Build.VERSION.SDK_INT<27)return null
    val color=runCatching{WallpaperManager.getInstance(c)
        .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor}.getOrNull()?:return null
    return ((color.red()*.30f+color.green()*.59f+color.blue()*.11f)*255).roundToInt().coerceIn(0,255)
}

// Android draws its own wallpaper behind this window. Only the widget frame crosses screens.
class WallpaperPreviewActivity:ComponentActivity(){
    companion object {
        private val pending=java.util.concurrent.atomic.AtomicReference<Bitmap>()
        internal fun show(c:Context,image:Bitmap){
            pending.set(image)
            c.startActivity(Intent(c,WallpaperPreviewActivity::class.java))
        }
    }
    class Frame:androidx.lifecycle.ViewModel(){var image:Bitmap?=null}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val frame=androidx.lifecycle.ViewModelProvider(this)[Frame::class.java]
        val bitmap=pending.getAndSet(null)?:frame.image
        if(bitmap==null){finish();return}
        frame.image=bitmap
        setContent{
            MaterialTheme(colorScheme=darkColorScheme()){
                Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
                    horizontalAlignment=Alignment.CenterHorizontally){
                    var position by rememberSaveable{mutableIntStateOf(1)}
                    Box(Modifier.weight(1f).fillMaxWidth()){
                        Image(bitmap.asImageBitmap(),"Wallpaper widget preview",Modifier
                            .align(listOf(Alignment.TopCenter,Alignment.Center,Alignment.BottomCenter)[position])
                            .fillMaxWidth().aspectRatio(bitmap.width.toFloat()/bitmap.height))
                    }
                    Surface(shape=RoundedCornerShape(28.dp),tonalElevation=8.dp){
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=10.dp)){
                            TextButton(onClick={position=(position+1)%3}){Text("Move widget")}
                            TextButton(onClick={finish()}){Text("Done")}
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun FinishTuning(p:Preset,change:(Preset)->Unit){
    val live by rememberUpdatedState(p)
    if(p.glassStyle!="Clear"){
        Text("Style intensity · ${p.finish.intensity}%")
        Slider(p.finish.intensity.toFloat(),{change(live.copy(finish=live.finish.copy(intensity=it.roundToInt())))},
            modifier=Modifier.testTag("style_intensity"),valueRange=0f..100f)
    }
    if(android.os.Build.VERSION.SDK_INT>=27){
        FilterChip(selected=p.finish.contrast,onClick={change(p.copy(finish=p.finish.copy(contrast=!p.finish.contrast)))},
            label={Text("Adaptive contrast")},modifier=Modifier.testTag("adaptive_contrast"))
        if(p.finish.contrast)Text("Text follows the finish and primary wallpaper color when the widget refreshes.",fontSize=12.sp)
    }
}

@Composable internal fun TypeSample(layer:CanvasLayer){
    val context=LocalContext.current
    val face=remember(layer.font,layer.fontFile,layer.weight,layer.bold,layer.option){CanvasArt.face(context,layer)}
    val text=if(layer.kind=="Text")layer.value.lineSequence().first().take(32).ifBlank{"MonoGlass 08:45"} else "MonoGlass 08:45"
    Canvas(Modifier.fillMaxWidth().height(72.dp).testTag("type_sample")
        .background(Color(0xff252525),RoundedCornerShape(14.dp))){
        val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{
            typeface=face
            color=android.graphics.Color.WHITE
            textSize=30.sp.toPx()
            letterSpacing=layer.tracking/100f
            textAlign=Paint.Align.CENTER
        }
        pen.textSize*=minOf(1f,size.width*.9f/pen.measureText(text).coerceAtLeast(1f))
        drawContext.canvas.nativeCanvas.drawText(text,size.width/2,(size.height-pen.ascent()-pen.descent())/2,pen)
    }
}

@Composable internal fun CornerMap(values:List<Int>,select:(Int)->Unit){
    Box(Modifier.fillMaxWidth().height(114.dp).background(Color(0xff404040),
        RoundedCornerShape(values[0].dp,values[1].dp,values[2].dp,values[3].dp))){
        listOf(Alignment.TopStart,Alignment.TopEnd,Alignment.BottomEnd,Alignment.BottomStart).forEachIndexed{i,place->
            TextButton(modifier=Modifier.align(place).testTag("corner_"+i),onClick={select(i)}){
                Text("${values[i]} dp",color=Color.White)
            }
        }
    }
}

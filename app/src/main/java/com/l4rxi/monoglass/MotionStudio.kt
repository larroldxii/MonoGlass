package com.l4rxi.monoglass

import android.content.Context
import android.media.audiofx.Visualizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlin.math.hypot

internal fun Preset.habitProgress():Float {
    val tasks=layers.filter{it.daily()&&!it.hidden}.flatMap{UtilityElements.tasks(it.today().value)}
    return tasks.count(UtilityElements::checked).toFloat()/tasks.size.coerceAtLeast(1)
}
internal fun Preset.motionLayers()=layers.any { !it.hidden &&
    (it.kind=="GIF" || it.kind=="Music bars" || it.kind=="Album art" && (it.spin || it.option=="Track details") || it.kind=="Progress" && it.option=="Tape" || it.option=="Charging bar") }

internal fun savingPower(c:Context)=c.getSharedPreferences("studio_power",0).getBoolean("save",false)

internal class Spectrum {
    private var effect:Visualizer?=null
    fun start():Boolean=runCatching {
        val v=Visualizer(0)
        effect=v
        v.captureSize=Visualizer.getCaptureSizeRange().last()
        check(v.setEnabled(true)==Visualizer.SUCCESS)
        true
    }.getOrElse { stop();false }
    fun stop(){runCatching{effect?.release()};effect=null}
    fun read():FloatArray?=runCatching {
        val v=effect ?: return null
        val data=ByteArray(v.captureSize)
        if(v.getFft(data)!=Visualizer.SUCCESS)return null
        FloatArray(32){i->
            val start=1+i*i*(data.size/2-1)/1024
            val end=1+(i+1)*(i+1)*(data.size/2-1)/1024
            (start until maxOf(start+1,end)).maxOf{index->
                hypot(data[index*2].toFloat(),data[index*2+1].toFloat())/72f
            }.coerceIn(0f,1f)
        }
    }.getOrNull()
}

@Composable internal fun SpectrumControl(active:Boolean,spectrum:Spectrum){
    val c=LocalContext.current
    var requested by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){
        requested=it
        message=if(it)"" else "Audio access denied"
    }
    DisposableEffect(active,requested){
        if(active && requested && !spectrum.start()){
            requested=false
            message="Audio visualization unavailable"
        }
        onDispose{spectrum.stop()}
    }
    FilterChip(requested,{
        message=""
        val audio=android.Manifest.permission.RECORD_AUDIO
        if(requested)requested=false
        else if(c.checkSelfPermission(audio)==0)requested=true
        else permission.launch(audio)
    },{Text(message.ifEmpty{if(requested)"Stop spectrum" else "Live spectrum · audio access"})})
}

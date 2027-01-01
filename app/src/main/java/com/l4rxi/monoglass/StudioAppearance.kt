package com.l4rxi.monoglass

import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin
import kotlin.random.Random

internal val LocalAppearance = staticCompositionLocalOf { StudioAppearance(null) }

internal class StudioAppearance(private val prefs: SharedPreferences?) {
    val wallpapers = listOf("Moonrise", "Dusk", "Highlands", "Plain")
    val densities = listOf("Comfortable", "Compact", "Immersive")
    val displays = listOf("Auto", "Cover", "Unfolded", "Both")
    val styles = listOf("Original") + QuickStyles.presets

    private fun read(key:String, options:List<String>) =
        prefs?.getString(key,null)?.takeIf { it in options } ?: options.first()
    var wallpaper by mutableStateOf(read("wallpaper",wallpapers))
        private set
    var density by mutableStateOf(read("density",densities))
        private set
    var display by mutableStateOf(read("display",displays))
        private set
    var style by mutableStateOf(read("style",styles))
        private set
    var contrast by mutableStateOf(prefs?.getBoolean("contrast",false) == true)
        private set
    var reduced by mutableStateOf(prefs?.getBoolean("reduced",false) == true)
        private set

    fun choose(key:String, value:String) {
        when(key) {
            "wallpaper" -> wallpaper=value
            "density" -> density=value
            "style" -> style=value
            "display" -> display=value
            else -> return
        }
        prefs?.edit()?.putString(key,value)?.apply()
    }
    fun toggleContrast(value:Boolean) {
        contrast=value
        prefs?.edit()?.putBoolean("contrast",value)?.apply()
    }
    fun toggleMotion(value:Boolean) {
        reduced=value
        prefs?.edit()?.putBoolean("reduced",value)?.apply()
    }
    fun template(p:Preset):Preset {
        val base=if(style=="Original")p else QuickStyles.apply(p,style)
        return if(contrast)base.copy(finish=base.finish.copy(contrast=true)) else base
    }
}

// Share one deterministic backdrop across all cards and the live editor.
internal fun landscape(index:Int,moon:Boolean=true): Bitmap {
    val result=Bitmap.createBitmap(840,560,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(result)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    val random=Random(13111+index*511)
    fun gray(n:Int)=android.graphics.Color.rgb(n,n,n+2)
    fun gradient(y:Float,a:Int,b:Int) {
        paint.shader=LinearGradient(0f,y-80,0f,y+160,gray(a),gray(b),Shader.TileMode.CLAMP)
    }
    gradient(110f,96-index*21,232-index*20)
    canvas.drawPaint(paint)
    paint.shader=null
    paint.color=gray(249)
    if(moon)canvas.drawCircle(if(index==1)178f else 653f,86f,39f,paint)
    repeat(7) { j ->
        val level=193f+j*53
        val phase=random.nextFloat()*6
        val noise=FloatArray(7){random.nextFloat()*6}
        val path=Path()
        path.moveTo(0f,560f)
        for(x in 0..840) {
            var y=level+70*sin(x/186f+phase)+24*sin(x/61f+phase)
            var height=17f
            noise.forEachIndexed { k,offset ->
                y+=height*sin(offset+x*(1 shl k)/61f)
                height*=.7f
            }
            path.lineTo(x.toFloat(),y+random.nextFloat()*4)
        }
        path.lineTo(840f,560f)
        gradient(level,151-j*24,217-j*32)
        canvas.drawPath(path,paint)
    }
    return result
}

@Composable internal fun rememberBackdrop(name:String) = remember(name) {
    if(name=="Plain")null else landscape(when(name){"Dusk"->1;"Highlands"->2;else->0}).asImageBitmap()
}
internal val LocalBackdrop = staticCompositionLocalOf<androidx.compose.ui.graphics.ImageBitmap?> { null }

@Composable internal fun PreviewScene(modifier:Modifier=Modifier, content:@Composable BoxScope.()->Unit) {
    Box(modifier.clip(RoundedCornerShape(22.dp)).background(androidx.compose.ui.graphics.Color(0xff343537)),
        contentAlignment=Alignment.Center) {
        LocalBackdrop.current?.let { Image(it,null,Modifier.matchParentSize(),contentScale=ContentScale.Crop) }
        content()
    }
}

@Composable internal fun StudioIcon(name:String, description:String?=null) {
    remember(name){StudioIcons.bitmap(name)}?.let {
        Icon(it.asImageBitmap(),description,Modifier.size(21.dp))
    }
}

@Composable private fun Preference(title:String,icon:String,value:String="",modifier:Modifier=Modifier,action:()->Unit) {
    Row(modifier.fillMaxWidth().clickable(onClick=action).heightIn(min=54.dp).padding(horizontal=15.dp),
        horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
        if(icon=="wallpaper") PreviewScene(Modifier.padding(vertical=10.dp).size(64.dp,49.dp)){}
        else StudioIcon(icon)
        Text(title,Modifier.weight(1f),fontSize=15.sp)
        if(value.isNotEmpty())Text(value,color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
        Text("›",fontSize=22.sp)
    }
}

@Composable internal fun AppearancePanel() {
    val c=androidx.compose.ui.platform.LocalContext.current
    val a=LocalAppearance.current
    var key by rememberSaveable { mutableStateOf("") }
    val entries=mapOf(
        "wallpaper" to ("Preview wallpaper" to a.wallpapers),
        "style" to ("Default style" to a.styles),
        "density" to ("Gallery density" to a.densities)
    )
    entries[key]?.let { (label,choices) ->
        AlertDialog(onDismissRequest={key=""},title={Text(label)},text={
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if(key=="style")Text("Applies to new gallery widgets. Original keeps each design’s own finish.")
                choices.forEach { value ->
                    TextButton(onClick={a.choose(key,value);key=""},modifier=Modifier.fillMaxWidth().testTag("choice_"+value)) { Text(value) }
                }
            }
        },confirmButton={TextButton(onClick={key=""}){Text("Cancel")}})
    }
    Surface(shape=RoundedCornerShape(22.dp)) {
        Column {
            Preference("Preview wallpaper","wallpaper",a.wallpaper){key="wallpaper"}
            Preference("Default style","Moon",a.style){key="style"}
            Preference("Gallery density","Folder",a.density){key="density"}
            if(android.os.Build.VERSION.SDK_INT>=27) ListItem(headlineContent={Text("Adaptive contrast")},
                leadingContent={StudioIcon("Sun")},trailingContent={Switch(a.contrast,a::toggleContrast)})
            ListItem(headlineContent={Text("Reduce motion")},leadingContent={StudioIcon("Play")},
                trailingContent={Switch(a.reduced,{a.toggleMotion(it);LiveMotion.refresh(c)})})
        }
    }
}

@Composable internal fun DisplayChoice(){
    val a=LocalAppearance.current
    var open by rememberSaveable{mutableStateOf(false)}
    Surface(shape=RoundedCornerShape(22.dp)){Preference("Fold display","Phone",a.display){open=true}}
    if(open)AlertDialog(onDismissRequest={open=false},title={Text("Fold display")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            a.displays.forEach{value->
                TextButton(onClick={a.choose("display",value);open=false},modifier=Modifier.fillMaxWidth().testTag("choice_"+value)){Text(value)}
            }
        }
    },confirmButton={TextButton(onClick={open=false}){Text("Cancel")}})
}

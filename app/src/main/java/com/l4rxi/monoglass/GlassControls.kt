package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.*
import kotlin.math.roundToInt

@Composable internal fun GlassControls(p:Preset,change:(Preset)->Unit){
    var open by rememberSaveable(p.id){mutableStateOf(false)}
    OutlinedButton(onClick={open=!open},modifier=Modifier.fillMaxWidth().testTag("glass_lab")){Text(if(open)"Close glass preview" else "Glass preview")}
    if(!open)return
    val live by rememberUpdatedState(p)
    val edit by rememberUpdatedState(change)
    val image=remember(p){WidgetImages.background(440,176,1.4f,p)}
    Image(image.asImageBitmap(),"Glass reflection",contentScale=ContentScale.FillBounds,
        modifier=Modifier.fillMaxWidth().height(120.dp).testTag("glass_surface")
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(
                androidx.compose.ui.graphics.Color(0xFF555555),androidx.compose.ui.graphics.Color(0xFF111111),
                androidx.compose.ui.graphics.Color(0xFF888888)))).padding(10.dp).pointerInput(p.id){
                detectDragGestures{event,_->
                    event.consume()
                    val angle=Math.toDegrees(kotlin.math.atan2((event.position.y-size.height/2).toDouble(),
                        (event.position.x-size.width/2).toDouble()))
                    edit(live.copy(gradientAngle=((angle+360).roundToInt()%360),highlight=live.highlight.coerceAtLeast(20)))
                }
            })
    Text("Angle · "+p.gradientAngle+"°",modifier=Modifier.testTag("light_angle"))
    Text("Drag the reflection to change the lighting angle. The background colors are a preview.",fontSize=12.sp)
    Row(Modifier.fillMaxWidth()){
        listOf("Liquid","Smoke","Ice","Clear").forEach{look->
            TextButton(contentPadding=PaddingValues(horizontal=1.dp),modifier=Modifier.weight(1f).testTag("look_"+look),onClick={change(when(look){
                "Clear"->QuickStyles.apply(p,"Transparent").copy(borderWidth=0)
                "Smoke"->p.copy(finish=p.finish.copy(depth=""),glassStyle="Glass",opacity=86,highlight=18,innerShade=58,edgeGlow=9,frost=20)
                "Ice"->p.copy(finish=p.finish.copy(depth=""),glassStyle="Glass",opacity=47,highlight=70,innerShade=14,edgeGlow=48,frost=31,glowColor="#CCCCCC")
                else->p.copy(finish=p.finish.copy(depth=""),glassStyle="Glass",opacity=63,highlight=58,innerShade=31,edgeGlow=34,frost=6,gradientAngle=230,glowColor="#FFFFFF")
            })}){Text(look)}
        }
    }
    @Composable fun adjust(title:String,value:Int,apply:(Int)->Preset){
        Text(title+" · "+value+"%",fontSize=13.sp)
        Slider(value.toFloat(),{edit(apply(it.roundToInt()))},valueRange=0f..100f)
    }
    Row(Modifier.fillMaxWidth()){
        listOf("Matte","OLED","Frost","Rim").forEach{look->
            TextButton(onClick={change(BlackSeries.finish(live,look))},
                modifier=Modifier.weight(1f).testTag("look_"+look),contentPadding=PaddingValues(1.dp)){Text(look)}
        }
    }
    Text("Black material")
    Options(BlackMaterials.names,p.finish.material){name->
        val base=if(name!="Plain" && (live.glassStyle=="Clear" || live.opacity==0))live.copy(glassStyle="Glass",opacity=90) else live
        edit(base.copy(finish=base.finish.copy(material=name)))
    }
    if(p.finish.material!="Plain")adjust("Texture",p.finish.texture){live.copy(finish=live.finish.copy(texture=it))}
    Text("Surface depth")
    Options(BlackMaterials.reliefs,p.finish.relief){mode->
        val base=if(mode!="Flat" && (live.glassStyle=="Clear" || live.opacity==0))live.copy(glassStyle="Glass",opacity=90) else live
        edit(base.copy(finish=base.finish.copy(relief=mode)))
    }
    if(p.finish.relief!="Flat")adjust("Bevel",p.finish.bevel){live.copy(finish=live.finish.copy(bevel=it))}
    adjust("Opacity",if(p.glassStyle=="Clear")0 else p.opacity){
        live.copy(opacity=it,glassStyle=if(live.glassStyle=="Clear")"Glass" else live.glassStyle)
    }
    if(p.finish.corners.isEmpty()){
        Text("Corner radius · "+p.radius+" dp",fontSize=13.sp)
        Slider(p.radius.toFloat(),{edit(live.copy(radius=it.roundToInt(),finish=live.finish.copy(adaptiveCorners=false,pill=false)))},valueRange=0f..40f)
    }
    FilterChip(selected=p.finish.corners.isNotEmpty(),onClick={
        change(p.copy(finish=p.finish.copy(adaptiveCorners=false,pill=false,corners=if(p.finish.corners.isEmpty())List(4){p.radius}else emptyList())))
    },label={Text("Individual corners")},modifier=Modifier.testTag("corners"))
    if(p.finish.corners.size==4){
        var corner by rememberSaveable(p.id){mutableIntStateOf(0)}
        CornerMap(p.finish.corners){corner=it}
        listOf("Top left","Top right","Bottom right","Bottom left").forEachIndexed{i,title->
            if(i!=corner)return@forEachIndexed
            Text(title+" · "+p.finish.corners[i]+" dp")
            Slider(p.finish.corners[i].toFloat(),{v->
                val next=live.finish.corners.toMutableList()
                if(next.size==4){next[i]=v.roundToInt();edit(live.copy(finish=live.finish.copy(corners=next)))}
            },valueRange=0f..40f)
        }
    }
    FilterChip(selected=p.glassStyle=="Gradient",onClick={change(p.copy(glassStyle=if(p.glassStyle=="Gradient")"Glass" else "Gradient"))},label={Text("Gradient fade")})
    if(p.glassStyle=="Gradient"){
        adjust("Start opacity",p.finish.start){live.copy(finish=live.finish.copy(start=it))}
        adjust("End opacity",p.finish.end){live.copy(finish=live.finish.copy(end=it))}
    }
    if(p.type=="Photo"){
        Text("Photo zoom · "+p.finish.zoom+"%")
        Slider(p.finish.zoom.toFloat(),{edit(live.copy(finish=live.finish.copy(zoom=it.roundToInt())))},valueRange=100f..250f)
        Text("Horizontal position")
        Slider(p.finish.x.toFloat(),{edit(live.copy(finish=live.finish.copy(x=it.roundToInt())))},valueRange=-100f..100f)
        Text("Vertical position")
        Slider(p.finish.y.toFloat(),{edit(live.copy(finish=live.finish.copy(y=it.roundToInt())))},valueRange=-100f..100f)
    }
    if(p.glassStyle!="Clear"){
        adjust("Reflection",p.highlight){live.copy(highlight=it)}
        adjust("Depth",p.innerShade){live.copy(innerShade=it)}
        adjust("Frost grain",p.frost){live.copy(frost=it)}
    }
    adjust("Edge light",p.edgeGlow){live.copy(edgeGlow=it)}
    Options(BlackStyle.ink,p.glowColor){change(p.copy(glowColor=it))}
}

@Composable internal fun HomeFields(layer:CanvasLayer,update:(CanvasLayer)->Unit){
    val c=LocalContext.current
    var message by remember(layer.value,layer.option){mutableStateOf("")}
    var watching by remember(layer.id,layer.value){mutableStateOf(false)}
    val foreground=foregroundPreview()
    val canRead=HomeAssistant.readable(layer)&&HomeAssistant.configured(c)
    LaunchedEffect(watching,layer.value,layer.option,foreground,canRead){
        if(watching && foreground && canRead)while(true){
            val ok=withContext(Dispatchers.IO){HomeAssistant.refresh(c,layer,true)}
            message=if(ok)HomeAssistant.status(c,layer) else "Read failed. Check connection and entity."
            if(!ok){watching=false;break}
            delay(15000)
        }
    }
    RoomPicker(layer,update)
    Options(AdvancedElements.haActions,layer.option){update(layer.copy(option=it,action="Home Assistant"))}
    OutlinedTextField(layer.label,{update(layer.copy(label=it.take(50)))},label={Text("Tile label")},singleLine=true,modifier=Modifier.fillMaxWidth())
    OutlinedTextField(layer.value,{update(layer.copy(value=it.trim().take(160)))},label={Text("Entity ID")},singleLine=true,modifier=Modifier.fillMaxWidth())
    val domain=if(HomeAssistant.sensor(layer))"sensor" else HomeAssistant.service(layer)?.first?:"light"
    Text("Use "+domain+".your_entity · "+if(HomeAssistant.sensor(layer))"Tap to refresh." else "Confirm each command on your phone.",fontSize=12.sp)
    if(canRead)TextButton(onClick={watching=!watching}){Text(if(watching)"Stop live readings" else "Read live · every 15 seconds")}
    if(message.isNotBlank())Text(message)
    OutlinedButton(onClick={c.startActivity(android.content.Intent(c,HomeAssistantActivity::class.java).putExtra("settings",true))}){Text("Home Assistant connection")}
}

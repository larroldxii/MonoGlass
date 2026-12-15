package com.l4rxi.monoglass

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

object QuickStyles {
    val names=listOf("Black glass","Frosted","Solid black","Transparent","Soft glow")
    fun apply(p:Preset,style:String):Preset=when(style){
        "Frosted"->p.copy(glassStyle="Glass",opacity=75,highlight=24,frost=35,innerShade=16,edgeGlow=0,border=25)
        "Solid black"->p.copy(glassStyle="Solid",opacity=100,highlight=0,frost=0,innerShade=0,edgeGlow=0,border=12)
        "Transparent"->p.copy(glassStyle="Clear",opacity=0,highlight=0,frost=0,innerShade=0,edgeGlow=0,border=0)
        "Soft glow"->p.copy(glassStyle="Glass",opacity=85,highlight=20,frost=0,innerShade=25,edgeGlow=40,border=18)
        else->p.copy(glassStyle="Glass",opacity=85,highlight=15,frost=0,innerShade=15,edgeGlow=0,border=12)
    }
    fun color(p:Preset,hex:String)=p.copy(color=hex,layers=p.layers.map{l->if(l.kind in listOf("Shape","Photo","Album art","Slideshow","GIF","App shortcut","Icon"))l else l.copy(color=hex,accent=false)})
    fun needsSetup(l:CanvasLayer)=l.kind in listOf("Text","Photo","Countdown","Weather","Slideshow","GIF","App shortcut","HA control")
}

@Composable
fun QuickEditor(p:Preset,previewSize:String,onChange:(Preset)->Unit,onBack:()->Unit,onAdvanced:()->Unit,onSize:(String)->Unit,onSave:()->Unit,onApply:()->Unit,onManual:()->Unit,installed:Boolean,notice:String){
    val context=LocalContext.current
    val store=remember{Store(context)}
    val current by rememberUpdatedState(p)
    val changed by rememberUpdatedState(onChange)
    var tab by rememberSaveable(p.id){mutableStateOf("Style")}
    var more by rememberSaveable(p.id){mutableStateOf(false)}
    var target by rememberSaveable{mutableStateOf<String?>(null)}
    var message by remember{mutableStateOf("")}
    var tick by remember{mutableIntStateOf(0)}
    fun update(l:CanvasLayer){changed(current.copy(layers=current.layers.map{if(it.id==l.id)l else it}))}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){current.layers.find{it.id==target}?.let{l->runCatching{store.copyPhoto(uri)}.onSuccess{update(l.copy(photo=it));message="Photo updated"}.onFailure{message="Could not open photo"}}}}
    LaunchedEffect(Unit){while(true){delay(3000);tick++}}
    val image=remember(p,tick,previewSize){val ratio=when(previewSize){"Small","Large"->1f;"Wide"->2.2f;"Custom"->p.canvasWidth.toFloat()/p.canvasHeight;else->1.5f};val w=360;val h=(w/ratio).toInt().coerceIn(80,600);CanvasArt.render(context,p,w,h,1f)}
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick=onBack){Text("‹ Back")}
            Column(Modifier.weight(1f)){Text("Customize",fontSize=21.sp,fontWeight=FontWeight.SemiBold);Text(p.name,maxLines=1,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)}
            TextButton(onClick=onAdvanced){Text("Advanced")}
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF29292E))){Box(Modifier.fillMaxWidth().heightIn(max=240.dp).height(190.dp).padding(16.dp),contentAlignment=Alignment.Center){Image(image.asImageBitmap(),"Live widget preview",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Fit)}}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Preview size",fontSize=13.sp,color=MaterialTheme.colorScheme.secondary);Text("Resize on home screen",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)}
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Small","Medium","Wide","Large").forEach{s->FilterChip(selected=previewSize==s,onClick={onSize(s)},label={Text(s)})}}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("Style","Content").forEach{t->if(tab==t)Button(onClick={tab=t},modifier=Modifier.weight(1f)){Text(t)}else OutlinedButton(onClick={tab=t},modifier=Modifier.weight(1f)){Text(t)}}
            }
            if(tab=="Style"){
                Text("Choose a look",fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                QuickStyles.names.chunked(2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){row.forEach{style->
                    val sample=remember(style){GlassArt.background(180,75,1f,QuickStyles.apply(Preset(),style))}
                    Card(onClick={changed(QuickStyles.apply(current,style))},modifier=Modifier.weight(1f)){Column(Modifier.padding(9.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Image(sample.asImageBitmap(),style,modifier=Modifier.fillMaxWidth().height(42.dp),contentScale=ContentScale.FillBounds);Text(style,fontSize=13.sp)}}
                };repeat(2-row.size){Spacer(Modifier.weight(1f))}}}
                Text("Text and accent color",fontSize=14.sp,fontWeight=FontWeight.Medium)
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){listOf("#FFFFFF","#BFC5CD","#A9C7F3","#E6C8AB","#C6E4CB").forEach{hex->Box(Modifier.size(42.dp).background(Color(android.graphics.Color.parseColor(hex)),RoundedCornerShape(12.dp)).border(if(p.color==hex)3.dp else 1.dp,if(p.color==hex)Color(0xFF80ADFF)else Color.Gray,RoundedCornerShape(12.dp)).clickable{changed(QuickStyles.color(current,hex))})}}
                QuickSlider("Transparency",100-p.opacity,0..100){changed(current.copy(opacity=100-it,glassStyle=if(current.glassStyle=="Clear"&&it<100)"Glass" else current.glassStyle))}
                QuickSlider("Rounded corners",p.radius,0..40){changed(current.copy(radius=it))}
                TextButton(onClick=onAdvanced){Text("More styling options ›")}
            }else{
                OutlinedTextField(p.name,{changed(current.copy(name=it.take(80)))},label={Text("Widget name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                if(p.layers.any{it.kind in listOf("Track title","Artist","Album art","Progress","Play / pause","Music bars")}){
                    OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},modifier=Modifier.fillMaxWidth()){Text("Connect music player")}
                    Text("Allow notification access for album art and playback controls.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                }
                p.layers.filter{QuickStyles.needsSetup(it)}.forEach{l->
                    Text(l.label,fontWeight=FontWeight.Medium)
                    when(l.kind){
                        "Text","Countdown"->OutlinedTextField(l.value,{update(l.copy(value=it.take(if(l.kind=="Countdown")10 else 250)))},label={Text(if(l.kind=="Countdown")"Date (YYYY-MM-DD)" else "Text")},modifier=Modifier.fillMaxWidth())
                        "Photo"->OutlinedButton(onClick={target=l.id;picker.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text(if(l.photo.isEmpty())"Choose photo" else "Change photo")}
                        "Weather"->{OutlinedTextField(l.latitude,{update(l.copy(latitude=it.take(24)))},label={Text("Latitude")},singleLine=true,modifier=Modifier.fillMaxWidth());OutlinedTextField(l.longitude,{update(l.copy(longitude=it.take(24)))},label={Text("Longitude")},singleLine=true,modifier=Modifier.fillMaxWidth());OutlinedButton(onClick={message="Fetching weather…";Weather.request(context,l){ok->message=if(ok)"Weather updated" else "Check coordinates and connection"}},modifier=Modifier.fillMaxWidth()){Text("Update weather")}}
                        else->OutlinedButton(onClick=onAdvanced,modifier=Modifier.fillMaxWidth()){Text("Configure "+l.kind)}
                    }
                }
                Text("Visible elements",fontWeight=FontWeight.Medium)
                p.layers.forEach{l->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(l.label,Modifier.weight(1f));Switch(checked=!l.hidden,onCheckedChange={update(l.copy(hidden=!it))})}}
                OutlinedButton(onClick=onAdvanced,modifier=Modifier.fillMaxWidth()){Text("Edit layout or add elements")}
            }
            if(message.isNotBlank())Text(message,fontSize=13.sp)
            if(more){OutlinedTextField(p.name,{changed(current.copy(name=it.take(80)))},label={Text("Widget name")},modifier=Modifier.fillMaxWidth());if(!installed)OutlinedButton(onClick=onManual,modifier=Modifier.fillMaxWidth()){Text("Add using home-screen widget picker")}}
            TextButton(onClick={more=!more}){Text(if(more)"Less options" else "More options")}
        }
        if(notice.isNotBlank())Text(notice,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary,maxLines=4)
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(bottom=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(!installed)OutlinedButton(onClick=onSave){Text("Save")}
            Button(onClick=onApply,modifier=Modifier.weight(1f)){Text(if(installed)"Apply changes" else "Add to home screen")}
        }
    }
}
@Composable private fun QuickSlider(label:String,value:Int,range:IntRange,onChange:(Int)->Unit){
    Column{Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f));Text(value.toString(),color=MaterialTheme.colorScheme.secondary)};Slider(value=value.toFloat().coerceIn(range.first.toFloat(),range.last.toFloat()),onValueChange={onChange(it.toInt())},valueRange=range.first.toFloat()..range.last.toFloat())}
}

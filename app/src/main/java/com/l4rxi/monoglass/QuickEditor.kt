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
import androidx.compose.ui.platform.testTag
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
    fun needsSetup(l:CanvasLayer)=l.kind in listOf("Text","Photo","Countdown","Weather","Slideshow","GIF","App shortcut","HA control","World clock","Agenda","Checklist","Screen time","Settings shortcut","Photo collage")
}

@Composable
fun QuickEditor(p:Preset,previewSize:String,onSettings:()->Unit,onChange:(Preset)->Unit,onBack:()->Unit,onAdvanced:()->Unit,onSize:(String)->Unit,onSave:()->Unit,onApply:()->Unit,onManual:()->Unit,installed:Boolean,notice:String,editTools:@Composable ()->Unit={}){
    val context=LocalContext.current
    val store=remember{Store(context)};val haptic=androidx.compose.ui.platform.LocalHapticFeedback.current
    val current by rememberUpdatedState(p)
    val changed by rememberUpdatedState(onChange)
    var tab by rememberSaveable(p.id){mutableStateOf(if(p.layers.any{it.kind=="Photo"&&it.photo.isEmpty()||it.kind=="Weather"&&it.latitude.isEmpty()||it.kind=="GIF"&&it.gifFile.isEmpty()||it.kind=="App shortcut"&&it.app.isEmpty()||it.kind in listOf("Agenda","Checklist","Screen time","Photo collage","Settings shortcut","World clock")})"Content" else "Style")}
    var more by rememberSaveable(p.id){mutableStateOf(false)};var visibilityOpen by rememberSaveable(p.id){mutableStateOf(false)};var appTarget by rememberSaveable{mutableStateOf<String?>(null)};var appSearch by rememberSaveable{mutableStateOf("")}
    var target by rememberSaveable{mutableStateOf<String?>(null)}
    var message by remember{mutableStateOf("")}
    val original=remember(p.id){p}
    var tick by remember{mutableIntStateOf(0)}
    fun update(l:CanvasLayer){changed(current.copy(layers=current.layers.map{if(it.id==l.id)l else it}))}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){current.layers.find{it.id==target}?.let{l->runCatching{store.copyPhoto(uri)}.onSuccess{update(l.copy(photo=it));message="Photo updated"}.onFailure{message="Could not open photo"}}}}
    val gif=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){current.layers.find{it.id==target}?.let{l->runCatching{AnimatedAssets.importGif(context,uri)}.onSuccess{update(l.copy(gifFile=it));message="GIF imported"}.onFailure{message="Choose an animated GIF up to 512×512 and 8 MB"}}}}
    val calendarPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->message=if(granted)"Calendar connected" else "Calendar access not granted";tick++;Weather.refreshAll(context)}
    val slides=rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()){uris->current.layers.find{it.id==target}?.let{l->val files=uris.take(if(l.kind=="Photo collage")6 else 20).mapNotNull{runCatching{store.copyPhoto(it)}.getOrNull()};if(files.isNotEmpty())update(l.copy(photos=files))}}
    val foreground=foregroundPreview();val live=p.layers.any{!it.hidden&&(it.accent||it.kind in listOf("Clock","Date","Analog clock","Calendar","Countdown","Battery","Ring","Track title","Artist","Album art","Progress","Play / pause","System info","Weather","Slideshow","World clock","Agenda","Screen time","Network"))}
    LaunchedEffect(foreground,live){if(foreground&&live)while(true){delay(3000);tick++}}
    val image=remember(p,tick,previewSize){val ratio=when(previewSize){"Small","Large"->1f;"Wide"->2.2f;"Custom"->p.canvasWidth.toFloat()/p.canvasHeight;else->1.5f};val w=480;val h=(w/ratio).toInt().coerceIn(80,700);CanvasArt.render(context,p,w,h,1.3f)}
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            TextButton(onClick=onBack){Text("‹ Studio")}
            Spacer(Modifier.weight(1f))
            OutlinedButton(onClick=onSettings,modifier=Modifier.testTag("header_settings")){Text("Settings")}
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){Text("Customize",fontSize=21.sp,fontWeight=FontWeight.SemiBold);Text(p.name,maxLines=1,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)}
            TextButton(onClick=onAdvanced){Text("Advanced")}
        }
        AdaptiveEditorBody(Modifier.weight(1f).fillMaxWidth(),preview={
            Card(colors=CardDefaults.cardColors(containerColor=Color(0xFF29292E))){BoxWithConstraints(Modifier.fillMaxWidth().padding(16.dp),contentAlignment=Alignment.Center){Image(image.asImageBitmap(),"Live widget preview",modifier=Modifier.fillMaxWidth().height((maxWidth*.72f).coerceIn(160.dp,340.dp)),contentScale=ContentScale.Fit)}}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text("Preview size",fontSize=13.sp,color=MaterialTheme.colorScheme.secondary);Text("Resize on home screen",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)}
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Small","Medium","Wide","Large").forEach{s->FilterChip(selected=previewSize==s,onClick={haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove);onSize(s)},label={Text(when(s){"Small"->"2×2";"Medium"->"3×2";"Wide"->"4×2";else->"4×4"})})}}
        },controls={
            editTools()
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf("Style","Content").forEach{t->if(tab==t)Button(onClick={tab=t},modifier=Modifier.weight(1f)){Text(t)}else OutlinedButton(onClick={tab=t},modifier=Modifier.weight(1f)){Text(t)}}
            }
            if(tab=="Style"){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Choose a look",fontSize=18.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f));TextButton(onClick={changed(QuickStyles.apply(current,QuickStyles.names.random()));haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)}){Text("Shuffle")}}
                QuickStyles.names.chunked(2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){row.forEach{style->
                    val sample=remember(style){GlassArt.background(180,75,1f,QuickStyles.apply(Preset(),style))}
                    Card(onClick={changed(QuickStyles.apply(current,style));haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)},modifier=Modifier.weight(1f)){Column(Modifier.padding(9.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Image(sample.asImageBitmap(),style,modifier=Modifier.fillMaxWidth().height(42.dp),contentScale=ContentScale.FillBounds);Text(style,fontSize=13.sp)}}
                };repeat(2-row.size){Spacer(Modifier.weight(1f))}}}
                Text("Text and accent color",fontSize=14.sp,fontWeight=FontWeight.Medium)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(12.dp)){listOf("#FFFFFF","#BFC5CD","#A9C7F3","#E6C8AB","#C6E4CB").forEach{hex->Box(Modifier.size(42.dp).background(Color(android.graphics.Color.parseColor(hex)),RoundedCornerShape(12.dp)).border(if(p.color==hex)3.dp else 1.dp,if(p.color==hex)Color(0xFF80ADFF)else Color.Gray,RoundedCornerShape(12.dp)).clickable{changed(QuickStyles.color(current,hex))})}}
                QuickSlider("Transparency",100-p.opacity,0..100){changed(current.copy(opacity=100-it,glassStyle=if(current.glassStyle=="Clear"&&it<100)"Glass" else current.glassStyle))}
                QuickSlider("Rounded corners",p.radius,0..40){changed(current.copy(radius=it))}
                Row{TextButton(onClick={changed(current.copy(glassStyle=original.glassStyle,opacity=original.opacity,radius=original.radius,border=original.border,highlight=original.highlight,frost=original.frost,innerShade=original.innerShade,edgeGlow=original.edgeGlow,glowColor=original.glowColor))}){Text("Reset background")};TextButton(onClick=onAdvanced){Text("More styling ›")}}
            }else{
                OutlinedTextField(p.name,{changed(current.copy(name=it.take(80)))},label={Text("Widget name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                if(p.layers.any{it.kind in listOf("Track title","Artist","Album art","Progress","Play / pause","Music bars")}){
                    OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},modifier=Modifier.fillMaxWidth()){Text("Connect music player")}
                    Text("Allow notification access for album art and playback controls.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                }
                if(p.layers.isEmpty())Text("Start adding clocks, text or images in Advanced.",color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
                p.layers.filter{QuickStyles.needsSetup(it)&&it.kind!="Weather"}.forEach{l->
                    Text(l.label,fontWeight=FontWeight.Medium)
                    when(l.kind){
                        "Text","Countdown"->OutlinedTextField(l.value,{update(l.copy(value=it.take(if(l.kind=="Countdown")10 else 250)))},label={Text(if(l.kind=="Countdown")"Date (YYYY-MM-DD)" else "Text")},modifier=Modifier.fillMaxWidth())
                        "Photo"->OutlinedButton(onClick={target=l.id;picker.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text(if(l.photo.isEmpty())"Choose photo" else "Change photo")}
                        "GIF"->OutlinedButton(onClick={target=l.id;gif.launch(arrayOf("image/gif","application/octet-stream"))},modifier=Modifier.fillMaxWidth()){Text(if(l.gifFile.isEmpty())"Choose GIF" else "Change GIF")}
                        "Slideshow","Photo collage"->OutlinedButton(onClick={target=l.id;slides.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text("Choose photos ("+l.photos.size+")")}
                        "App shortcut"->OutlinedButton(onClick={appTarget=l.id;appSearch=""},modifier=Modifier.fillMaxWidth()){Text(if(l.app.isBlank())"Choose app" else runCatching{context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(l.app,0)).toString()}.getOrDefault("Change app"))}
                        "World clock"->{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){UtilityElements.zones.forEach{zone->FilterChip(selected=l.option==zone,onClick={update(l.copy(option=zone))},label={Text(zone.substringAfterLast('/').replace('_',' '))})}}}
                        "Agenda"->{OutlinedButton(onClick={calendarPermission.launch(android.Manifest.permission.READ_CALENDAR)}){Text("Connect calendar")};Text("Upcoming events stay on this device.",fontSize=12.sp)}
                        "Checklist"->{OutlinedTextField(l.value,{update(l.copy(value=it.take(250)))},label={Text("Tasks · one per line")},modifier=Modifier.fillMaxWidth());Text("Tap a task on the home screen to mark it done.",fontSize=12.sp)}
                        "Screen time"->{OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}){Text("Allow usage access")};Text("Approximate app foreground time today.",fontSize=12.sp)}
                        "Settings shortcut"->{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){UtilityElements.shortcuts.forEach{o->FilterChip(selected=l.option==o,onClick={update(l.copy(option=o))},label={Text(o)})}}}
                        "HA control"->{OutlinedTextField(l.value,{update(l.copy(value=it.take(250)))},label={Text("Entity ID")},singleLine=true,modifier=Modifier.fillMaxWidth());OutlinedButton(onClick={context.startActivity(Intent(context,HomeAssistantActivity::class.java).putExtra("settings",true))}){Text("Connect Home Assistant")};TextButton(onClick=onAdvanced){Text("Change smart-home action")}}
                        else->OutlinedButton(onClick=onAdvanced,modifier=Modifier.fillMaxWidth()){Text("Configure "+l.kind)}
                    }
                }
                val weather=p.layers.filter{it.kind=="Weather"}
                if(weather.isNotEmpty()){val first=weather.first();Text("Weather location",fontWeight=FontWeight.Medium);OutlinedTextField(first.latitude,{v->changed(current.copy(layers=current.layers.map{if(it.kind=="Weather")it.copy(latitude=v.take(24))else it}))},label={Text("Latitude")},singleLine=true,modifier=Modifier.fillMaxWidth());OutlinedTextField(first.longitude,{v->changed(current.copy(layers=current.layers.map{if(it.kind=="Weather")it.copy(longitude=v.take(24))else it}))},label={Text("Longitude")},singleLine=true,modifier=Modifier.fillMaxWidth());OutlinedButton(onClick={message="Fetching weather…";Weather.request(context,first){ok->message=if(ok)"Weather updated" else "Check coordinates and connection"}},modifier=Modifier.fillMaxWidth()){Text("Update weather")}}
                TextButton(onClick={visibilityOpen=!visibilityOpen}){Text(if(visibilityOpen)"Hide element list" else "Show or hide elements")}
                if(visibilityOpen)p.layers.forEach{l->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(l.label,Modifier.weight(1f));Switch(checked=!l.hidden,onCheckedChange={update(l.copy(hidden=!it))})}}
                OutlinedButton(onClick=onAdvanced,modifier=Modifier.fillMaxWidth()){Text("Edit layout or add elements")}
            }
            SmartRulePanel(p,onChange)
            if(message.isNotBlank())Text(message,fontSize=13.sp)
            if(more){OutlinedTextField(p.name,{changed(current.copy(name=it.take(80)))},label={Text("Widget name")},modifier=Modifier.fillMaxWidth());if(!installed)OutlinedButton(onClick=onManual,modifier=Modifier.fillMaxWidth()){Text("Add using home-screen widget picker")}}
            TextButton(onClick={more=!more}){Text(if(more)"Less options" else "More options")}
        })
        if(notice.isNotBlank())Text(notice,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary,maxLines=4)
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(bottom=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(!installed)OutlinedButton(onClick=onSave){Text("Save")}
            Button(onClick=onApply,modifier=Modifier.weight(1f)){Text(if(installed)"Apply changes" else "Add to home screen")}
        }
    }
    if(appTarget!=null){val apps=remember{context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0).distinctBy{it.activityInfo.packageName}.sortedBy{it.loadLabel(context.packageManager).toString().lowercase()}};AlertDialog(onDismissRequest={appTarget=null},title={Text("Choose an app")},text={Column{OutlinedTextField(appSearch,{appSearch=it},label={Text("Search apps")},singleLine=true);Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState())){apps.filter{it.loadLabel(context.packageManager).toString().contains(appSearch,true)}.forEach{a->TextButton(onClick={current.layers.find{it.id==appTarget}?.let{update(it.copy(app=a.activityInfo.packageName,action="Open app"))};appTarget=null},modifier=Modifier.fillMaxWidth()){Text(a.loadLabel(context.packageManager).toString())}}}}},confirmButton={TextButton(onClick={appTarget=null}){Text("Cancel")}})}
}
@Composable private fun QuickSlider(label:String,value:Int,range:IntRange,onChange:(Int)->Unit){
    Column{Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f));Text(value.toString(),color=MaterialTheme.colorScheme.secondary)};Slider(value=value.toFloat().coerceIn(range.first.toFloat(),range.last.toFloat()),onValueChange={onChange(it.toInt())},valueRange=range.first.toFloat()..range.last.toFloat())}
}

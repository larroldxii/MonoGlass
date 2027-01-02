package com.l4rxi.monoglass

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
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
    val presets=listOf("Flat","Nocturne","Crystal","Frost","Smoke","Obsidian","Pure OLED","Graphite","Silver","Invisible")
    val classic=listOf("Black glass","Frosted","Solid black","Transparent","Soft glow")
    val names=classic+presets
    fun light(style:String)=style=="Frost" || style=="Silver"

    private fun surface(p:Preset,style:String):Preset{
        val base=p.copy(glassStyle=style,opacity=100,border=0,borderWidth=0,
            highlight=0,frost=0,innerShade=0,edgeGlow=0,gradientAngle=225,glowColor="#FFFFFF",
            finish=p.finish.copy(material="Plain",texture=48,relief="Flat",bevel=40,intensity=100))
        return when(style){
            NocturneArt.surface->base.copy(opacity=94,border=50,borderWidth=1,highlight=55)
            "Crystal"->base.copy(opacity=24,border=65,borderWidth=1,highlight=54,edgeGlow=13)
            "Frost"->base.copy(opacity=87,border=48,borderWidth=1,highlight=34,frost=56)
            "Smoke"->base.copy(opacity=70,border=14,borderWidth=1,innerShade=18)
            "Obsidian"->base.copy(opacity=98,border=19,borderWidth=1,highlight=62,innerShade=38,edgeGlow=12)
            "Silver"->base.copy(border=60,borderWidth=1,highlight=33,
                finish=base.finish.copy(material="Brushed aluminum",texture=13))
            "Invisible"->base.copy(glassStyle="Clear",opacity=0)
            else->base
        }
    }
    fun resetSurface(p:Preset,original:Preset)=p.copy(glassStyle=original.glassStyle,opacity=original.opacity,
        radius=original.radius,border=original.border,borderWidth=original.borderWidth,highlight=original.highlight,
        frost=original.frost,innerShade=original.innerShade,edgeGlow=original.edgeGlow,glowColor=original.glowColor,
        gradientAngle=original.gradientAngle,finish=p.finish.copy(material=original.finish.material,
            texture=original.finish.texture,relief=original.finish.relief,bevel=original.finish.bevel,
            intensity=original.finish.intensity,contrast=original.finish.contrast,pill=original.finish.pill,corners=original.finish.corners))
    fun apply(p:Preset,style:String):Preset=when(style){
        in presets->surface(p,style)
        in classic->classicLook(p.copy(finish=p.finish.copy(intensity=100,
            material=if(p.glassStyle=="Silver")"Plain" else p.finish.material)),style)
        else->p
    }
    private fun classicLook(p:Preset,style:String):Preset=when(style){
        "Frosted"->p.copy(glassStyle="Glass",opacity=75,highlight=24,frost=35,innerShade=16,edgeGlow=0,border=25)
        "Solid black"->p.copy(glassStyle="Solid",opacity=100,highlight=0,frost=0,innerShade=0,edgeGlow=0,border=12)
        "Transparent"->p.copy(glassStyle="Clear",opacity=0,highlight=0,frost=0,innerShade=0,edgeGlow=0,border=0)
        "Soft glow"->p.copy(glassStyle="Glass",opacity=85,highlight=20,frost=0,innerShade=25,edgeGlow=40,border=18)
        else->p.copy(glassStyle="Glass",opacity=85,highlight=15,frost=0,innerShade=15,edgeGlow=0,border=12)
    }
    fun color(p:Preset,hex:String)=p.copy(color=hex,layers=p.layers.map{l->if(l.kind in listOf("Shape","Photo","Album art","Slideshow","GIF","App shortcut","Icon"))l else l.copy(color=hex,accent=false)})
    fun needsSetup(l:CanvasLayer)=l.kind in listOf("Text","Photo","Countdown","Weather","Slideshow","GIF","App shortcut","HA control","World clock","Agenda","Checklist","Switch","Button","Screen time","Settings shortcut","Photo collage")
}

@Composable
internal fun PresetPanel(p:Preset,change:(Preset)->Unit){
    var open by rememberSaveable(p.id){mutableStateOf(false)}
    OutlinedButton(onClick={open=!open},modifier=Modifier.fillMaxWidth()){
        Text(if(open)"Hide style presets" else "Style presets")
    }
    if(open){SurfacePicker(p,change);FinishTuning(p,change)}
}

@Composable
internal fun SurfacePicker(p:Preset,change:(Preset)->Unit){
    val haptic=androidx.compose.ui.platform.LocalHapticFeedback.current
    val count=if(androidx.compose.ui.platform.LocalDensity.current.fontScale>1.25f)2 else 3
    QuickStyles.presets.chunked(count).forEach{row->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            row.forEach{style->
                val selected=if(style=="Invisible")p.glassStyle=="Clear" && p.borderWidth==0 else p.glassStyle==style
                val sample=remember(style){GlassArt.background(180,108,1.25f,QuickStyles.apply(Preset(),style)).asImageBitmap()}
                val shape=RoundedCornerShape(13.dp)
                Column(Modifier.weight(1f).testTag("preset_"+style).selectable(selected=selected){
                    change(QuickStyles.apply(p,style))
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                },horizontalAlignment=Alignment.CenterHorizontally){
                    Box(Modifier.fillMaxWidth().height(52.dp)
                        .border(if(selected)2.dp else 1.dp,if(selected)Color.White else Color(0x44ffffff),shape)
                        .padding(4.dp).background(if(style=="Invisible")Color.Transparent else Color(0xff55565a),shape),
                        contentAlignment=Alignment.Center){
                        Image(sample,null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
                        Text("Aa",fontWeight=FontWeight.SemiBold,fontSize=19.sp,color=if(QuickStyles.light(style))Color(0xff181818)else Color.White)
                    }
                    Text(style,fontSize=12.sp,color=if(selected)Color.White else MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

@Composable
fun QuickEditor(p:Preset,previewSize:String,onSettings:()->Unit,onChange:(Preset)->Unit,onBack:()->Unit,onAdvanced:()->Unit,onSize:(String)->Unit,onSave:()->Unit,onApply:()->Unit,onManual:()->Unit,installed:Boolean,notice:String,editTools:@Composable ()->Unit={}){
    val context=LocalContext.current
    val store=remember{Store(context)};val haptic=androidx.compose.ui.platform.LocalHapticFeedback.current
    val current by rememberUpdatedState(p)
    val changed by rememberUpdatedState(onChange)
    var tab by rememberSaveable(p.id){mutableStateOf(if(p.layers.filterNot(SizeForms::waiting).any{it.kind=="Photo"&&it.photo.isEmpty()||it.kind=="Weather"&&it.latitude.isEmpty()||it.kind=="GIF"&&it.gifFile.isEmpty()||it.kind=="App shortcut"&&it.app.isEmpty()||it.kind in listOf("Agenda","Checklist","Switch","Button","Screen time","Photo collage","Settings shortcut","World clock","Countdown")})"Content" else "Style")}
    var tuning by rememberSaveable(p.id){mutableStateOf(false)};var visibilityOpen by rememberSaveable(p.id){mutableStateOf(false)};var appTarget by rememberSaveable{mutableStateOf<String?>(null)};var appSearch by rememberSaveable{mutableStateOf("")}
    var target by rememberSaveable{mutableStateOf<String?>(null)}
    var message by remember{mutableStateOf("")}
    val original=remember(p.id){p}
    var studio by rememberSaveable(p.id){mutableStateOf(false)}
    if(studio)StyleStudio(p,previewSize,{studio=false}){changed(it);studio=false}
    var tick by remember{mutableIntStateOf(0)}
    fun update(l:CanvasLayer){changed(current.copy(layers=current.layers.map{if(it.id==l.id)l else it}))}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){current.layers.find{it.id==target}?.let{l->runCatching{store.copyPhoto(uri)}.onSuccess{update(l.copy(photo=it,value=if(l.option=="Print")java.time.LocalDate.now().toString() else l.value));message="Photo updated"}.onFailure{message="Could not open photo"}}}}
    val gif=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){current.layers.find{it.id==target}?.let{l->runCatching{AnimatedAssets.importGif(context,uri)}.onSuccess{update(l.copy(gifFile=it));message="GIF imported"}.onFailure{message="Choose an animated GIF up to 512×512 and 8 MB"}}}}
    val calendarPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->message=if(granted)"Calendar connected" else "Calendar access not granted";tick++;Weather.refreshAll(context)}
    val slides=rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()){uris->current.layers.find{it.id==target}?.let{l->val files=uris.take(if(l.kind=="Photo collage")6 else 20).mapNotNull{runCatching{store.copyPhoto(it)}.getOrNull()};if(files.isNotEmpty())update(l.copy(photos=files))}}
    var inspect by rememberSaveable(p.id){mutableStateOf(false)}
    val placed=LocalHomeSize.current
    val sizes=listOfNotNull(HomeSize.PLACED.takeIf{placed!=null})+listOf("Short","Small","Row","Medium","Wide","Large")
    if(inspect)InteractivePreview(p,previewSize,HomeSize.wide(p,previewSize,placed),tick){inspect=false}
    val spectrum=remember(p.id){Spectrum()}
    val image=liveCanvasImage(p,previewSize,tick,spectrum)
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick=onBack){Text("‹",fontSize=30.sp)}
            Text(p.name,Modifier.weight(1f),maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis,fontWeight=FontWeight.SemiBold,fontSize=18.sp)
            TextButton(onClick=onAdvanced){Text("Advanced")}
            IconButton(onClick=onSettings,modifier=Modifier.testTag("header_settings")){StudioIcon("Settings","Settings")}
        }
        AdaptiveEditorBody(Modifier.weight(1f).fillMaxWidth(),preview={
            PreviewScene(Modifier.fillMaxWidth().height(if(HomeSize.ratio(p,previewSize,placed)>1.5f)200.dp else 230.dp)){
                Image(image.asImageBitmap(),"Live widget preview",Modifier.fillMaxSize().padding(18.dp),contentScale=ContentScale.Fit)
                FilledTonalIconButton(onClick={inspect=true},modifier=Modifier.align(Alignment.BottomEnd).testTag("quick_preview")){
                    StudioIcon("Search","Preview")
                }
            }
            editTools()
        },controls={
            Row(Modifier.fillMaxWidth()){
                listOf("Style","Content","Layout","More").forEach{t->
                    Tab(selected=tab==t,onClick={tab=t},modifier=Modifier.weight(1f)){
                        Text(t,Modifier.padding(vertical=12.dp),color=if(tab==t)Color.White else MaterialTheme.colorScheme.secondary)
                        HorizontalDivider(thickness=2.dp,color=if(tab==t)Color.White else MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            when(tab){
            "Layout"->{
                Text("Preview size")
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){sizes.forEach{s->FilterChip(selected=previewSize==s,onClick={haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove);onSize(s)},label={Text(HomeSize.label(s))})}}
                if(p.wideAt>0)FoldPreviewButton(p,false,onChange)
                TextButton(onClick={visibilityOpen=!visibilityOpen}){Text(if(visibilityOpen)"Hide element list" else "Show or hide elements")}
                if(visibilityOpen)p.layers.forEach{l->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(l.label,Modifier.weight(1f));Switch(checked=!l.hidden,onCheckedChange={update(l.copy(hidden=!it))})}}
                OutlinedButton(onClick=onAdvanced,modifier=Modifier.fillMaxWidth()){Text("Edit layout or add elements")}
            }
            "More"->{
                Text("Stacks and automatic changes for this widget.",fontSize=13.sp,color=MaterialTheme.colorScheme.secondary)
                KitPanel(p,onChange)
                SmartRulePanel(p,onChange)
                if(!installed)OutlinedButton(onClick=onManual,modifier=Modifier.fillMaxWidth()){Text("Add using home-screen widget picker")}
            }
            "Style"->{
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text("Background",Modifier.weight(1f),fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                    TextButton(onClick={changed(randomLook(current));haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)}){Text("Shuffle")}
                    TextButton(onClick={changed(QuickStyles.resetSurface(current,original))}){Text("Reset")}
                }
                SurfacePicker(p){changed(it)}
                QuickSlider("Corner radius",p.radius,0..40){changed(current.copy(radius=it,finish=current.finish.copy(pill=false)))}
                QuickSlider("Transparency",100-p.opacity,0..100){changed(current.copy(opacity=100-it,glassStyle=if(current.glassStyle=="Clear"&&it<100)"Glass" else current.glassStyle))}
                Text("Text brightness",fontSize=14.sp,fontWeight=FontWeight.Medium)
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(12.dp)){BlackStyle.ink.forEach{hex->Box(Modifier.size(42.dp).background(Color(android.graphics.Color.parseColor(hex)),RoundedCornerShape(12.dp)).border(if(p.color==hex)3.dp else 1.dp,if(p.color==hex)Color(0xFFa9a9a9)else Color.Gray,RoundedCornerShape(12.dp)).clickable{changed(QuickStyles.color(current,hex))})}}
                FilledTonalButton(onClick={studio=true},modifier=Modifier.fillMaxWidth().testTag("style_studio")){
                    Text("Style studio")
                }
                StylePanel(p,HomeSize.wide(p,previewSize,placed),{onSize(if(it)"Wide" else "Large")}){changed(it)}
                TextButton(onClick={tuning=!tuning},modifier=Modifier.testTag("fine_tuning")){Text(if(tuning)"Hide fine tuning" else "Fine tuning")}
                if(tuning){
                    FinishTuning(p){changed(it)}
                    GlassControls(p){changed(it)}
                    OutlinedButton(onClick={WallpaperPreviewActivity.show(context,image)},modifier=Modifier.fillMaxWidth().testTag("wallpaper_preview")){Text("Preview on wallpaper")}
                    var classics by rememberSaveable(p.id){mutableStateOf(false)}
                    TextButton(onClick={classics=!classics}){Text(if(classics)"Hide classic looks" else "Classic looks")}
                    if(classics)QuickStyles.classic.chunked(2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){row.forEach{style->
                        val sample=remember(style){GlassArt.background(180,75,1f,QuickStyles.apply(Preset(),style))}
                        Card(onClick={changed(QuickStyles.apply(current,style));haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)},modifier=Modifier.weight(1f)){Column(Modifier.padding(9.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Image(sample.asImageBitmap(),style,modifier=Modifier.fillMaxWidth().height(42.dp),contentScale=ContentScale.FillBounds);Text(style,fontSize=13.sp)}}
                    };repeat(2-row.size){Spacer(Modifier.weight(1f))}}}
                    TextButton(onClick=onAdvanced){Text("More styling ›")}
                }
            }
            else->{
                OutlinedTextField(p.name,{changed(current.copy(name=it.take(80)))},label={Text("Widget name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                SizeForms.looks(p)?.let{(title,looks)->
                    Text(title,fontWeight=FontWeight.Medium)
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        looks.forEach{name->
                            FilterChip(selected=p.kit.home.sizes==name,modifier=Modifier.testTag("look_$name"),
                                onClick={changed(SizeForms.choose(current,name))},label={Text(SizeForms.title(name))})
                        }
                    }
                    SizeForms.note(p.kit.home.sizes)?.let{Text(it,fontSize=13.sp,color=MaterialTheme.colorScheme.secondary)}
                }
                if(p.layers.isEmpty())Text("Start adding clocks, text or images in Advanced.",color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
                // The composed photo designs bring their own frame.
                val framed=(p.kit.home.sizes in SizeForms.photos && p.kit.home.sizes!=SizeForms.FRAME || p.kit.home.sizes in SizeForms.mosaics && p.kit.home.sizes!=SizeForms.ALBUM) && SizeForms.follows(p)
                p.layers.filter{it.kind=="Calendar" || it.kind in listOf("Photo","Photo collage") && !framed}.forEach { l->
                    val choices=when(l.kind){
                        "Photo"->listOf("Print" to "Instant print","" to "Frameless","Floating" to "Floating glass")
                        "Photo collage"->listOf("Filmstrip" to "Filmstrip","" to "Grid")
                        else->listOf("Sunday grid" to "Month","Week agenda" to "Week + agenda","Agenda switch" to "Tap to switch")
                    }
                    if(l.option.isBlank() || choices.any{it.first==l.option}){
                        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            choices.forEach{(key,label)->
                                FilterChip(selected=l.option==key || l.kind=="Calendar" && l.option.isBlank() && key=="Sunday grid",
                                    onClick={update(l.copy(option=key,action=when{
                                        key=="Agenda switch"->"Toggle details"
                                        l.option=="Agenda switch" && l.action=="Toggle details"->"None"
                                        else->l.action
                                    }))},label={Text(label)})
                            }
                        }
                        if(l.kind=="Calendar" && l.option in listOf("Week agenda","Agenda switch")){
                            if(l.option=="Agenda switch")Text("Tap the pinned calendar to switch between the month and this week. This replaces the calendar tap action and shares the widget’s details state.")
                            Text("Event titles can appear on your home screen.",fontSize=13.sp)
                            OutlinedButton(onClick={calendarPermission.launch(android.Manifest.permission.READ_CALENDAR)}){Text("Connect calendar")}
                        }
                        if(l.kind=="Calendar")CalendarFields(l,tick)
                    }
                }
                val picks=AppPicks.grouped(p)
                if(picks)AppPicker(p){changed(it)}
                p.layers.filter{QuickStyles.needsSetup(it)&&!SizeForms.waiting(it)&&it.kind!="Weather"&&!(picks && it.kind=="App shortcut")&&!(it.displayOn==SizeForms.EXTRA && "{" in it.value)}.forEach{l->
                    Text(l.label,fontWeight=FontWeight.Medium)
                    when(l.kind){
                        "Text"->OutlinedTextField(l.value,{update(l.copy(value=it.take(250)))},label={Text("Text")},modifier=Modifier.fillMaxWidth())
                        "Countdown"->CountdownDate(l.value){update(l.withTarget(it))}
                        "Photo"->OutlinedButton(onClick={target=l.id;picker.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text(if(l.photo.isEmpty())"Choose photo" else "Change photo")}
                        "GIF"->OutlinedButton(onClick={target=l.id;gif.launch(arrayOf("image/gif","application/octet-stream"))},modifier=Modifier.fillMaxWidth()){Text(if(l.gifFile.isEmpty())"Choose GIF" else "Change GIF")}
                        "Slideshow","Photo collage"->OutlinedButton(onClick={target=l.id;slides.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text("Choose photos ("+l.photos.size+")")}
                        "App shortcut"->OutlinedButton(onClick={appTarget=l.id;appSearch=""},modifier=Modifier.fillMaxWidth()){Text(if(l.app.isBlank())"Choose app" else runCatching{context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(l.app,0)).toString()}.getOrDefault("Change app"))}
                        "World clock"->CityPicker(l){zone,city->changed(WorldCities.set(current,l.id,zone,city))}
                        "Agenda"->{OutlinedButton(onClick={calendarPermission.launch(android.Manifest.permission.READ_CALENDAR)}){Text("Connect calendar")};Text("Upcoming events stay on this device.",fontSize=12.sp);CalendarFields(l,tick)}
                        "Checklist"->TaskFields(l){update(it)}
                        "Switch","Button"->InteractiveFields(l){update(it)}
                        "Screen time"->{OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}){Text("Allow usage access")};Text("Approximate app foreground time today.",fontSize=12.sp)}
                        "Settings shortcut"->{Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){UtilityElements.shortcuts.forEach{o->FilterChip(selected=l.option==o,onClick={update(l.copy(option=o))},label={Text(o)})}}}
                        "HA control"->HomeFields(l){update(it)}
                        else->OutlinedButton(onClick=onAdvanced,modifier=Modifier.fillMaxWidth()){Text("Configure "+l.kind)}
                    }
                }
                val weather=p.layers.filter{it.kind=="Weather" && !SizeForms.waiting(it)}
                if(weather.isNotEmpty()){
                    val first=weather.first()
                    Text("Weather location",fontWeight=FontWeight.Medium)
                    WeatherPlaceFields(first.latitude,first.longitude){lat,lon->
                        changed(current.copy(layers=current.layers.map{if(it.kind=="Weather")it.copy(latitude=lat,longitude=lon) else it}))
                    }
                }
                if(p.kit.home.sizes in SizeForms.batteries && SizeForms.follows(p)){
                    Text("Headphones",fontWeight=FontWeight.Medium)
                    AccessoryPicker()
                }
                LiveControls(p){changed(it)}
                TapPanels(p){changed(it)}
                if(p.kit.home.agenda && p.layers.none{it.kind=="Agenda"}){
                    OutlinedButton(onClick={calendarPermission.launch(android.Manifest.permission.READ_CALENDAR)}){Text("Connect calendar")}
                    CalendarChoices(tick)
                }
                if(p.layers.any{it.kind=="Music bars" && !it.hidden})SpectrumControl(foregroundPreview() && motionAllowed() && !inspect,spectrum)
                if(p.layers.any{it.kind in listOf("Track title","Artist","Album art","Progress","Play / pause","Music bars")}){
                    PlayerAppearance(p){changed(it)}
                    OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},modifier=Modifier.fillMaxWidth()){Text("Connect music player")}
                    Text("Allow notification access for album art and playback controls.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                }
                MotionSample(p,previewSize)
            }
            }
            if(message.isNotBlank())Text(message,fontSize=13.sp)
        })
        if(notice.isNotBlank())Text(notice,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary,maxLines=4)
        HorizontalDivider()
        Row(Modifier.fillMaxWidth().padding(bottom=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            if(!installed)OutlinedButton(onClick=onSave,modifier=Modifier.heightIn(min=50.dp)){Text("Save")}
            Button(onClick=onApply,modifier=Modifier.weight(1f).heightIn(min=50.dp)){Text(if(installed)"Apply changes" else "Add to home screen")}
        }
    }
    if(appTarget!=null){val apps=remember{context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0).distinctBy{it.activityInfo.packageName}.sortedBy{it.loadLabel(context.packageManager).toString().lowercase()}};AlertDialog(onDismissRequest={appTarget=null},title={Text("Choose an app")},text={Column{OutlinedTextField(appSearch,{appSearch=it},label={Text("Search apps")},singleLine=true);Column(Modifier.heightIn(max=320.dp).verticalScroll(rememberScrollState())){apps.filter{it.loadLabel(context.packageManager).toString().contains(appSearch,true)}.forEach{a->TextButton(onClick={current.layers.find{it.id==appTarget}?.let{update(it.copy(app=a.activityInfo.packageName,action="Open app"))};appTarget=null},modifier=Modifier.fillMaxWidth()){Text(a.loadLabel(context.packageManager).toString())}}}}},confirmButton={TextButton(onClick={appTarget=null}){Text("Cancel")}})}
}
@Composable internal fun QuickSlider(label:String,value:Int,range:IntRange,onChange:(Int)->Unit){
    Column{Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f));Text(value.toString(),color=MaterialTheme.colorScheme.secondary)};Slider(value=value.toFloat().coerceIn(range.first.toFloat(),range.last.toFloat()),onValueChange={onChange(it.toInt())},valueRange=range.first.toFloat()..range.last.toFloat())}
}

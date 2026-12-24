package com.l4rxi.monoglass

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.roundToInt

@Composable private fun EditorGroup(label:String,content:@Composable ()->Unit){
    var open by rememberSaveable(label){mutableStateOf(true)}
    TextButton(onClick={open=!open},modifier=Modifier.fillMaxWidth().testTag("section_"+label)){
        Text(label,Modifier.weight(1f))
        Text(if(open)"Hide" else "Show")
    }
    if(open)content()
}

@Composable private fun InspectorSection(content:@Composable ()->Unit){content()}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun CanvasEditor(p:Preset, previewSize:String, onSettings:()->Unit, onSimple:()->Unit, onChange:(Preset)->Unit, onBack:()->Unit, onSave:()->Unit, onApply:()->Unit, onExport:()->Unit, onShare:()->Unit, onManual:()->Unit, onSize:(String)->Unit, installed:Boolean, notice:String, onCompare:()->Unit={},timeline:CanvasTimeline=remember(p.id){CanvasTimeline()},onFocusChanged:(Boolean)->Unit={}) {
    val source=p
    var follow by rememberSaveable(p.id){mutableStateOf(false)}
    val screenWidth=androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    LaunchedEffect(follow,screenWidth,source.wideAt){
        if(follow && source.wideAt>0)onSize(if(screenWidth>=source.wideAt)"Wide" else "Large")
    }
    val wide=source.wideAt>0 && (previewSize=="Wide" || (previewSize=="Custom" && source.canvasWidth>=source.wideAt))
    val base=if(source.wideAt>0)StudioParts.freezePositions(source) else source
    val p=if(wide)StudioParts.swap(base) else base
    var details by rememberSaveable(source.id){mutableStateOf(false)}
    val shown=StudioParts.visible(p,wide,details)
    val visibleLayers by rememberUpdatedState(shown.layers.filterNot{it.hidden})
    val context=LocalContext.current;val store=remember{Store(context)};val haptic=LocalHapticFeedback.current
    var fullPreview by rememberSaveable(source.id){mutableStateOf(false)};var copiedStyle by remember{mutableStateOf<CanvasLayer?>(null)};var gestureTransform by remember{mutableStateOf(false)}
    var selected by rememberSaveable(p.id){mutableStateOf<String?>(null)}
    var selection by rememberSaveable(p.id,stateSaver=androidx.compose.runtime.saveable.Saver<Set<String>,ArrayList<String>>(save={ArrayList(it)},restore={it.toSet()})){mutableStateOf<Set<String>>(selected?.let{setOf(it)}?:emptySet())}
    var focus by rememberSaveable(source.id){mutableStateOf(false)}
    var tray by rememberSaveable(source.id){mutableStateOf(false)}
    var actions by remember{mutableStateOf<String?>(null)}
    DisposableEffect(focus){onFocusChanged(focus);onDispose{onFocusChanged(false)}}
    LaunchedEffect(focus){if(!focus)tray=false}
    androidx.activity.compose.BackHandler(focus){if(tray)tray=false else focus=false}
    var dockTop by rememberSaveable(source.id){mutableStateOf(false)}
    var canvasPriority by rememberSaveable(source.id){mutableStateOf(false)}
    var compactTools by rememberSaveable{mutableStateOf(false)}
    var componentsOpen by rememberSaveable{mutableStateOf(false)}
    var multi by rememberSaveable{mutableStateOf(false)}
    var tab by rememberSaveable{mutableStateOf("Layers")}
    var zoom by rememberSaveable{mutableStateOf(1f)}
    var panX by rememberSaveable{mutableStateOf(0f)}
    var panY by rememberSaveable{mutableStateOf(0f)}
    var panMode by rememberSaveable{mutableStateOf(false)}
    var guides by rememberSaveable{mutableStateOf(false)}
    var assetNotice by remember{mutableStateOf("")}
    var geometryOpen by rememberSaveable{mutableStateOf(false)};var toolbarMore by rememberSaveable{mutableStateOf(false)};var layerMore by rememberSaveable{mutableStateOf(false)};var effectsMore by rememberSaveable{mutableStateOf(false)}
    var styleOpen by rememberSaveable{mutableStateOf(false)};var animate by rememberSaveable{mutableStateOf(!savingPower(context))};var iconLibrary by remember{mutableStateOf(false)};var glyphSearch by remember{mutableStateOf("")};var importedIcons by remember{mutableStateOf(ImportedAssets.library(context))}
    var actionOpen by rememberSaveable{mutableStateOf(false)}
    var assetTarget by rememberSaveable{mutableStateOf<String?>(null)}
    var adding by rememberSaveable{mutableStateOf(false)};var elementSearch by rememberSaveable{mutableStateOf("")};var recent by remember{mutableStateOf<List<String>>(emptyList())}
    var choosingApp by rememberSaveable{mutableStateOf(false)}
    var search by rememberSaveable{mutableStateOf("")}
    var divisions by rememberSaveable{mutableIntStateOf(50)}
    var snap by rememberSaveable{mutableStateOf(true)}
    val history=timeline.past
    val redo=timeline.future
    var photoTarget by rememberSaveable{mutableStateOf<String?>(null)}
    val current by rememberUpdatedState(p)
    val changed by rememberUpdatedState<(Preset)->Unit>({next->onChange(if(wide)StudioParts.swap(next) else next)})
    fun replace(layer:CanvasLayer){changed(current.copy(layers=current.layers.map{if(it.id==layer.id)layer.fitted()else it}))}
    val snapshot by rememberUpdatedState(source to wide)
    fun checkpoint(){timeline.mark(snapshot)}
    fun restoreEditor(entry:Pair<Preset,Boolean>){
        if(entry.first.wideAt>0 && wide!=entry.second)onSize(if(entry.second)"Wide" else "Large")
        onChange(entry.first)
    }
    fun undoEdit(){
        val usable=history.dropLastWhile{it.first==snapshot.first}
        if(usable.isNotEmpty()){
            timeline.future=(redo+snapshot).takeLast(40)
            restoreEditor(usable.last())
        }
        timeline.past=usable.dropLast(1)
    }
    fun redoEdit(){if(redo.isNotEmpty()){timeline.past=(history+snapshot).takeLast(40);restoreEditor(redo.last());timeline.future=redo.dropLast(1)}}
    fun edit(layer:CanvasLayer){checkpoint();replace(layer)}
    val calendarPermission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted->assetNotice=if(granted)"Calendar connected" else "Calendar access denied";Weather.refreshAll(context)}
    val clipboard=remember{context.getSharedPreferences("layer_clipboard",0)}
    var copied by remember { mutableStateOf(runCatching {
        Preset.parse(org.json.JSONObject(clipboard.getString("layers","").orEmpty())).layers
    }.getOrDefault(emptyList())) }
    val separate=source.wideAt>0 && source.layers.isNotEmpty() && source.layers.none{it.displayOn=="Both"}
    val target=if(!separate)"Both" else if(wide)"Unfolded" else "Cover"
    var wallpaper by rememberSaveable{mutableStateOf(false)}
    var texture by rememberSaveable{mutableStateOf(false)}
    val backgroundPicker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null && source.layers.size<24)runCatching{store.copyPhoto(uri)}.onSuccess{
            val layer=CanvasLayer.create("Photo").copy(photo=it,x=0f,y=0f,width=1f,height=1f,
                label=if(wallpaper)"Wallpaper" else if(texture)"Texture" else "Background",blur=if(wallpaper)15 else 0,mask="Rectangle",radius=0,
                opacity=if(wallpaper)66 else if(texture)25 else 100,option=if(texture)"Texture" else "",displayOn=target)
            checkpoint()
            onChange(source.copy(layers=listOf(layer)+source.layers))
            selected=layer.id
            selection=setOf(layer.id)
        }.onFailure{assetNotice="Could not import image"}
    }
    val photo=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){val layer=current.layers.find{it.id==photoTarget};if(layer!=null)runCatching{store.copyPhoto(uri)}.onSuccess{edit(layer.copy(photo=it))}}}
    fun choose(l:CanvasLayer){
        val live=current.layers.find{it.id==l.id}?:return;haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);val ids=if(live.group.isBlank())setOf(live.id)else current.layers.filter{it.group==live.group}.map{it.id}.toSet()
        selection=if(multi){if(selection.containsAll(ids))selection-ids else selection+ids}else ids
        selected=if(l.id in selection)l.id else selection.firstOrNull()
    }
    fun updateSelection(transform:(CanvasLayer)->CanvasLayer){
        checkpoint();changed(current.copy(layers=current.layers.map{if(it.id in selection&&!it.locked)transform(it).fitted()else it}))
    }
    val fontPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){val layer=current.layers.find{it.id==assetTarget};if(layer!=null)runCatching{ImportedAssets.font(context,uri)}.onSuccess{rememberFont(context,uri,it);edit(layer.copy(fontFile=it));assetNotice="Font imported"}.onFailure{assetNotice="Could not import font. Select a valid TTF or OTF file."}}}
    val iconPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){val layer=current.layers.find{it.id==assetTarget};if(layer!=null)runCatching{ImportedAssets.icon(context,uri)}.onSuccess{edit(layer.copy(iconFile=it,glyph=""));assetNotice="Icon imported"}.onFailure{assetNotice="Could not import image."}}}
    val slidePicker=rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()){uris->
        val layer=current.layers.find{it.id==assetTarget}
        if(layer!=null&&uris.isNotEmpty()){
            val copied=uris.take(((if(layer.kind=="Photo collage")6 else 20)-layer.photos.size).coerceAtLeast(0)).mapNotNull{uri->runCatching{store.copyPhoto(uri)}.getOrNull()}
            if(copied.isNotEmpty()){edit(layer.copy(photos=(layer.photos+copied).take(20)));assetNotice="Added "+copied.size+" photos"}else assetNotice="No photos added"
        }
    }
    val iconPackPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->
        var count=0
        uris.take(32).forEach{uri->runCatching{ImportedAssets.addToLibrary(context,uri)}.onSuccess{count++}}
        importedIcons=ImportedAssets.library(context);assetNotice="Imported "+count+" icons"
    }
    val gifPicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null){val layer=current.layers.find{it.id==assetTarget};if(layer!=null)runCatching{AnimatedAssets.importGif(context,uri)}.onSuccess{edit(layer.copy(gifFile=it));assetNotice="GIF imported"}.onFailure{assetNotice="Use an animated GIF up to 512×512, 8 MB and 120 seconds."}}}
    val active=p.layers.find{it.id==selected}
    LaunchedEffect(p.layers){selection=selection.intersect(p.layers.map{it.id}.toSet());if(selected==null||!selection.contains(selected.orEmpty()))selected=selection.firstOrNull()}
    var clock by remember{mutableIntStateOf(0)}
    val live=shown.layers.any{!it.hidden&&(it.kind=="HA control"||Expressions.active(it)||it.accent||it.kind in listOf("Clock","Date","Analog clock","Calendar","Countdown","Battery","Ring","Track title","Artist","Album art","Progress","Play / pause","System info","Weather","Slideshow","World clock","Agenda","Screen time","Network"))}
    val animated=shown.motionLayers()
    val spectrum=remember{Spectrum()}
    val foreground=foregroundPreview()
    val playback=rememberPlayback(shown,foreground && !fullPreview)
    val motion=motionAllowed() && animate && shown.animatedNow(playback)
    val rendered=remember(shown,playback,clock/120){
        if(shown.smart.mode in listOf("Album artwork","Weather finish","Daily light","Dawn / dusk","Wallpaper","Saved styles"))SmartRules.effective(context,shown)else shown
    }
    val previewDelay=when{
        motion->125L
        live && (WidgetHealth.media(shown)||WidgetHealth.musicExpression(shown))->2000L
        live->15000L
        else->0L
    }
    LaunchedEffect(foreground,previewDelay,fullPreview){
        if(foreground && previewDelay>0L){
            clock++
            while(true){delay(previewDelay);clock++}
        }
    }
    val height=when(previewSize){"Small"->140;"Wide"->150;"Large"->300;else->220}
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    if(!focus)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        TextButton(onClick=onBack){Text("‹ Studio")}
        Column(Modifier.weight(1f).padding(horizontal=6.dp)){
            Text("Advanced editor",fontSize=15.sp,fontWeight=FontWeight.SemiBold,maxLines=1)
            Text(p.name,fontSize=11.sp,color=MaterialTheme.colorScheme.secondary,maxLines=1)
        }
        OutlinedButton(onClick=onSettings,modifier=Modifier.testTag("header_settings")){Text("Settings")}
    }
    if(!compactTools && !focus)Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(4.dp)){
        FilledTonalButton(enabled=p.layers.size<24,onClick={elementSearch="";adding=true}){Text("+ Add element")}
        TextButton(onClick={fullPreview=true}){Text("Preview")}
        TextButton(onClick=onSimple){Text("Simple")}
        TextButton(onClick=onCompare,modifier=Modifier.testTag("edit_compare")){Text("Compare")}
        TextButton(enabled=history.isNotEmpty(),onClick={undoEdit()}){Text("↶ Undo")}
        TextButton(enabled=redo.isNotEmpty(),onClick={redoEdit()}){Text("↷ Redo")}
        TextButton(onClick={toolbarMore=!toolbarMore}){Text(if(toolbarMore)"Less" else "Tools")}
        if(toolbarMore){FilterChip(selected=multi,onClick={multi=!multi;if(!multi){val activeLayer=current.layers.find{it.id==selected};selection=if(activeLayer==null)emptySet() else if(activeLayer.group.isBlank())setOf(activeLayer.id)else current.layers.filter{it.group==activeLayer.group}.map{it.id}.toSet()}},label={Text("Multi")})
        FilterChip(selected=panMode,onClick={panMode=!panMode},label={Text("Pan")})
        FilterChip(selected=snap,onClick={snap=!snap},label={Text("Snap")})
        TextButton(onClick={divisions=when(divisions){50->20;20->10;else->50};guides=true;snap=true}){Text("Grid "+(100/divisions)+"%")}
        FilterChip(selected=guides,onClick={guides=!guides},label={Text("Guides")})}
    }
    if(!focus)Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){
        FilledTonalButton(onClick={focus=true},modifier=Modifier.testTag("toggle_inspector")){
            Text("Focus")
        }
        if(toolbarMore){TextButton(onClick={zoom=(zoom-.25f).coerceAtLeast(.5f)}){Text("−")}
        TextButton(onClick={zoom=1f;panX=0f;panY=0f}){Text("${(zoom*100).roundToInt()}%")}
        TextButton(onClick={zoom=(zoom+.25f).coerceAtMost(3f)}){Text("+")}}
        if(shown.layers.any{it.kind=="Music bars"&&!it.hidden})SpectrumControl(motion && foreground && !fullPreview,spectrum)
        if(animated)FilterChip(selected=animate,onClick={animate=!animate},label={Text(if(animate)"Preview playing" else "Preview paused")})
        if(source.wideAt>0){
            FoldPreviewButton(source, details){checkpoint();onChange(it)}
            FilterChip(modifier=Modifier.testTag("layout_cover"),selected=!wide,onClick={onSize("Large")},label={Text("Cover")})
            FilterChip(modifier=Modifier.testTag("layout_unfolded"),selected=wide,onClick={onSize("Wide")},label={Text("Unfolded")})
        }
        if(p.layers.any{it.showWhen!="Always"||it.action=="Toggle details"}){
            FilterChip(selected=details,onClick={details=!details},modifier=Modifier.testTag("details_preview"),label={Text(if(details)"Expanded" else "Collapsed")})
        }
        listOf("Small","Medium","Wide","Large","Custom").forEach{sz->FilterChip(selected=previewSize==sz,onClick={onSize(sz)},label={Text(when(sz){"Small"->"2×2";"Medium"->"3×2";"Wide"->"4×2";"Large"->"4×4";else->sz})})}
    }
    val inspectorScroll=rememberScrollState()
    LaunchedEffect(tab,selected){inspectorScroll.scrollTo(0)}
    val transition=remember{androidx.compose.animation.core.Animatable(1f)}
    LaunchedEffect(wide,details,previewSize){
        transition.snapTo(if(savingPower(context))1f else .84f)
        transition.animateTo(1f,androidx.compose.animation.core.tween(180))
    }
    val previewFrame=remember(source.id){java.util.concurrent.atomic.AtomicReference<android.graphics.Bitmap>()}
    val canvasContent: @Composable (Modifier)->Unit = { modifier ->
    BoxWithConstraints(modifier.clipToBounds().background(Color(0xFF242424),RoundedCornerShape(12.dp)).pointerInput(panMode){awaitEachGesture{
        awaitFirstDown(requireUnconsumed=false,pass=PointerEventPass.Initial)
        try{do{val event=awaitPointerEvent(PointerEventPass.Initial);val pressed=event.changes.count{it.pressed};if(pressed>=2||gestureTransform){
            gestureTransform=true
            if(pressed>=2){zoom=(zoom*event.calculateZoom()).coerceIn(.5f,3f);val delta=event.calculatePan();panX=(panX+delta.x).coerceIn(-1000f,1000f);panY=(panY+delta.y).coerceIn(-1000f,1000f)}
            event.changes.forEach{it.consume()}
        }else if(panMode&&pressed==1){val delta=event.calculatePan();panX=(panX+delta.x).coerceIn(-1000f,1000f);panY=(panY+delta.y).coerceIn(-1000f,1000f);event.changes.forEach{it.consume()}}
        }while(event.changes.any{it.pressed})}finally{gestureTransform=false}
    }}) {
        val viewportWidth=maxWidth
        val viewportHeight=maxHeight
        LaunchedEffect(viewportWidth,viewportHeight,previewSize,zoom) {
            val maxX=viewportWidth.value*context.resources.displayMetrics.density*.4f
            val maxY=viewportHeight.value*context.resources.displayMetrics.density*.4f
            panX=panX.coerceIn(-maxX,maxX)
            panY=panY.coerceIn(-maxY,maxY)
        }
        val aspect=when(previewSize){"Small"->1f;"Wide"->2.2f;"Large"->1f;"Custom"->p.canvasWidth.toFloat()/p.canvasHeight;else->1.5f}
        val fittedWidth=minOf(viewportWidth,viewportHeight*aspect)
        val fittedHeight=fittedWidth/aspect
        BoxWithConstraints(Modifier.align(Alignment.Center).size(fittedWidth,fittedHeight).graphicsLayer{alpha=transition.value;scaleX=zoom;scaleY=zoom;translationX=panX;translationY=panY}.clipToBounds()) {
        val outerW=maxWidth;val outerH=maxHeight;val d=LocalDensity.current
        val w=with(d){outerW.toPx()}.coerceAtLeast(1f);val h=with(d){outerH.toPx()}.coerceAtLeast(1f)
        val scale=minOf(d.density,800f/maxOf(w/d.density,h/d.density))
        // The full-screen preview owns the frame clock while the dialog is visible.
        val frame=if(fullPreview)0 else clock
        val (b,overflow)=remember(rendered,frame,w,h,motion,playback){val clipped=mutableSetOf<String>();CanvasArt.render(context,rendered,(w*scale/d.density).roundToInt().coerceAtLeast(1),(h*scale/d.density).roundToInt().coerceAtLeast(1),scale,animationMs=if(motion)android.os.SystemClock.elapsedRealtime() else 0L,spectrum=spectrum.read(),playback=playback,overflow={clipped.add(it)}) to clipped}
        SideEffect{previewFrame.set(b)}
        Image(b.asImageBitmap(),"Widget preview",contentScale=ContentScale.FillBounds,modifier=Modifier.fillMaxSize())
        if(overflow.isNotEmpty())Text("Text cut off · "+shown.layers.filter{it.id in overflow}.joinToString { it.label },
            modifier=Modifier.align(Alignment.BottomCenter).background(MaterialTheme.colorScheme.errorContainer).padding(4.dp),
            color=MaterialTheme.colorScheme.onErrorContainer,fontSize=12.sp)
        if(p.layers.isEmpty())Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text("Add a layer to start",color=MaterialTheme.colorScheme.secondary)}
        val sx=1f-shown.layout.horizontal/50f
        val sy=1f-shown.layout.vertical/50f
        val cw=outerW*sx
        val ch=outerH*sy
        Box(Modifier.align(Alignment.Center).requiredSize(cw,ch)){
        visibleLayers.forEach{l->
            val isSelected=l.id in selection||selected==l.id
            Box(Modifier.offset(cw*l.x,ch*l.y).size(cw*l.width,ch*l.height)
                .then(if(isSelected)Modifier.border(1.dp,Color(0xFFa9a9a9))else Modifier)
                .semantics {
                    contentDescription = "Select ${l.label}, ${l.kind}"
                    this.selected = isSelected
                    if (l.locked) stateDescription = "Locked"
                }.combinedClickable(enabled=!panMode,onLongClickLabel="Layer actions",
                    onLongClick={if(!gestureTransform)actions=l.id},
                    onClick={choose(l);if(!multi){tab="Properties";geometryOpen=false}})
                .pointerInput(l.id,l.locked,w,h,sx,sy,snap,divisions,panMode,multi){
                    if(!panMode){
                        var dx=0f;var dy=0f;var origins=emptyList<CanvasLayer>()
                        detectDragGestures(onDragStart={
                            if(l.id !in selection)choose(l)
                            if(!l.locked&&!gestureTransform){checkpoint();haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove);origins=current.layers.filter{it.id in selection&&!it.locked};dx=0f;dy=0f}
                        }){change,delta->
                            change.consume()
                            if(origins.isNotEmpty()&&!gestureTransform){
                                dx+=delta.x/(w*sx);dy+=delta.y/(h*sy)
                                val ax=dx.coerceIn(-origins.minOf{it.x},1f-origins.maxOf{it.x+it.width})
                                val ay=dy.coerceIn(-origins.minOf{it.y},1f-origins.maxOf{it.y+it.height})
                                val left=origins.minOf{it.x};val right=origins.maxOf{it.x+it.width};val top=origins.minOf{it.y};val bottom=origins.maxOf{it.y+it.height}
                                val others=visibleLayers.filter{it.id !in selection}
                                val mx=if(snap)CanvasGeometry.moveAxis(ax,left,right,divisions,others,true,(6.dp.toPx()/(w*sx)).coerceAtMost(.03f))else ax
                                val my=if(snap)CanvasGeometry.moveAxis(ay,top,bottom,divisions,others,false,(6.dp.toPx()/(h*sy)).coerceAtMost(.03f))else ay
                                val moved=origins.associate{it.id to it.copy(x=it.x+mx.coerceIn(-left,1f-right),y=it.y+my.coerceIn(-top,1f-bottom)).fitted()}
                                changed(current.copy(layers=current.layers.map{moved[it.id]?:it}))
                            }
                        }
                    }
                }) {
                if(isSelected&&!l.locked&&!panMode&&selection.size<=1){
                    listOf(Triple(Alignment.TopStart,true,true),Triple(Alignment.TopEnd,false,true),Triple(Alignment.BottomStart,true,false),Triple(Alignment.BottomEnd,false,false)).forEach{(corner,left,top)->
                        Box(Modifier.align(corner).size(22.dp).pointerInput(l.id,w,h,sx,sy,left,top,snap,divisions){
                            var origin:CanvasLayer?=null;var dx=0f;var dy=0f
                            detectDragGestures(onDragStart={checkpoint();origin=current.layers.find{it.id==l.id};dx=0f;dy=0f;haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)}){change,delta->
                                change.consume();val start=origin?:return@detectDragGestures
                                if(!gestureTransform){dx+=delta.x/(w*sx);dy+=delta.y/(h*sy);replace(CanvasGeometry.resize(start,dx,dy,left,top,snap,divisions,visibleLayers))}
                            }
                        },contentAlignment=Alignment.Center){Box(Modifier.size(10.dp).background(Color(0xFFa9a9a9),RoundedCornerShape(3.dp)).border(1.dp,Color.White,RoundedCornerShape(3.dp)))}
                    }
                }
            }
        }
    if(guides || (snap && selected!=null))androidx.compose.foundation.Canvas(Modifier.matchParentSize()){
        val col=Color(0xFFa9a9a9).copy(alpha=.32f)
        if(guides)for(i in 1 until divisions){
            val x=size.width*i/divisions;val y=size.height*i/divisions
            val line=col.copy(alpha=if(i%5==0).20f else .08f)
            drawLine(line,Offset(x,0f),Offset(x,size.height),1f)
            drawLine(line,Offset(0f,y),Offset(size.width,y),1f)
        }
        active?.takeIf{it in visibleLayers}?.let{a->
            val edge=Color(0xFFececec)
            val others=visibleLayers.filter{it.id !in selection}
            val left = others.filter { it.x+it.width <= a.x && it.y < a.y+a.height && it.y+it.height > a.y }
                .maxOfOrNull { it.x+it.width } ?: 0f
            val above = others.filter { it.y+it.height <= a.y && it.x < a.x+a.width && it.x+it.width > a.x }
                .maxOfOrNull { it.y+it.height } ?: 0f
            val pen = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                color=android.graphics.Color.WHITE
                textSize=11.sp.toPx()
                setShadowLayer(4f,0f,0f,android.graphics.Color.BLACK)
            }
            val start=Offset(size.width*a.x,size.height*a.y)
            drawLine(edge,Offset(left*size.width,start.y),start,2f)
            drawLine(edge,Offset(start.x,above*size.height),start,2f)
            val gapX=((a.x-left)*size.width/density).roundToInt()
            val gapY=((a.y-above)*size.height/density).roundToInt()
            val label="← $gapX  ↑ $gapY dp"
            drawContext.canvas.nativeCanvas.drawText(label,start.x.coerceAtMost((size.width-pen.measureText(label)).coerceAtLeast(0f)),
                (start.y-4.dp.toPx()).coerceAtLeast(pen.textSize),pen)
            for(x in listOf(a.x,a.x+a.width/2,a.x+a.width)){
                if(others.any{b->listOf(b.x,b.x+b.width/2,b.x+b.width).any{kotlin.math.abs(it-x)<.001f}})
                    drawLine(edge,Offset(size.width*x,0f),Offset(size.width*x,size.height),2f)
            }
            for(y in listOf(a.y,a.y+a.height/2,a.y+a.height)){
                if(others.any{b->listOf(b.y,b.y+b.height/2,b.y+b.height).any{kotlin.math.abs(it-y)<.001f}})
                    drawLine(edge,Offset(0f,size.height*y),Offset(size.width,size.height*y),2f)
            }
        }
        drawLine(col,Offset(size.width/2,0f),Offset(size.width/2,size.height),1f)
        drawLine(col,Offset(0f,size.height/2),Offset(size.width,size.height/2),1f)
    }
    }
    }
    }
    }
    val inspector: @Composable (Modifier)->Unit = { modifier ->
    Column(modifier,verticalArrangement=Arrangement.spacedBy(6.dp)){
    if(notice.isNotBlank())Text(notice,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary,maxLines=3)
    if(assetNotice.isNotBlank())Text(assetNotice,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        TextButton(onClick={if(focus)tray=false else focus=true},modifier=Modifier.testTag("hide_panels")){Text("Hide")}
        listOf("Layers","Properties","Widget").forEach{t->FilterChip(selected=tab==t,onClick={tab=t},label={Text(when(t){"Properties"->"Edit element";"Widget"->"Background";else->t})})}
    }
    HorizontalDivider(color=Color(0xFF353535))
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(inspectorScroll).padding(bottom=12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
    if(tab=="Layers") InspectorSection {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            FilterChip(selected=multi,onClick={multi=!multi;if(!multi){selection=emptySet();selected=null}},label={Text("Multi · "+selection.size)})
            TextButton(onClick={componentsOpen=true},modifier=Modifier.testTag("components")){Text("Components")}
        }
        Row(verticalAlignment=Alignment.CenterVertically){Text("Elements · ${p.layers.size}",fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f));TextButton(onClick={layerMore=!layerMore}){Text(if(layerMore)"Less" else "Organize")}}
        if(layerMore||multi){Row(Modifier.horizontalScroll(rememberScrollState())){
            TextButton(enabled=selection.isNotEmpty(),onClick={
                copied=source.layers.filter{it.id in selection}
                clipboard.edit().putString("layers",Preset(type="Custom",layers=copied).json().toString()).apply()
                assetNotice="Copied "+copied.size+" layers"
            }){Text("Copy layers")}
            TextButton(enabled=copied.isNotEmpty()&&source.layers.size+copied.size<=24,onClick={
                val parts=StudioParts.copies(copied).map{it.copy(displayOn=target,componentId="",componentLayer="")}
                checkpoint()
                onChange(source.copy(layers=source.layers+parts))
                selection=parts.map{it.id}.toSet()
                selected=selection.firstOrNull()
                multi=parts.size>1
            }){Text("Paste ("+copied.size+")")}
            TextButton(onClick={selection=visibleLayers.filterNot{it.locked||it.hidden}.map{it.id}.toSet();selected=selection.firstOrNull();multi=true}){Text("Select all")}
            TextButton(onClick={selection=emptySet();selected=null}){Text("Clear")}
            TextButton(enabled=selection.isNotEmpty()&&p.layers.size+selection.size<=24,onClick={
                val copies=StudioParts.copies(current.layers.filter{it.id in selection}).map{it.copy(x=it.x+.025f,y=it.y+.025f).fitted()}
                checkpoint();changed(current.copy(layers=current.layers+copies))
                selection=copies.map{it.id}.toSet();selected=selection.firstOrNull()
            }){Text("Duplicate")}
            val members=visibleLayers.filter{it.id in selection}
            val complete=members.size==selection.size && members.isNotEmpty()
            val locked=members.all{it.locked}
            TextButton(enabled=complete,onClick={
                checkpoint()
                changed(current.copy(layers=current.layers.map{if(it.id in selection)it.copy(locked=!locked) else it}))
            }){Text(if(complete && locked)"Unlock selection" else "Lock selection")}
            for(horizontal in listOf(true,false)){
                TextButton(enabled=complete && members.size>=3 && members.none{it.locked},onClick={
                    val result=CanvasGeometry.distribute(members,horizontal)
                    if(result==null)assetNotice="Make more room between the outer edges first."
                    else{
                        assetNotice=""
                        checkpoint()
                        changed(current.copy(layers=current.layers.map{result[it.id]?:it}))
                    }
                }){Text(if(horizontal)"Space across" else "Space down")}
            }
            TextButton(enabled=complete && members.size>1 && members.none{it.locked},onClick={val g=UUID.randomUUID().toString();updateSelection{it.copy(group=g)}}){Text("Group")}
            TextButton(enabled=complete && members.none{it.locked},onClick={updateSelection{it.copy(group="")}}){Text("Ungroup")}
            TextButton(enabled=selection.isNotEmpty(),onClick={checkpoint();changed(current.copy(layers=current.layers.filterNot{it.id in selection&&!it.locked}));selection=emptySet();selected=null;selection=emptySet()}){Text("Delete")}
            TextButton(enabled=members.size>1 && members.none{it.locked},onClick={
                val edge=members.maxOf{it.x+it.width}
                updateSelection{it.copy(x=edge-it.width).fitted()}
            }){Text("Align right")}
            TextButton(enabled=members.size>1 && members.none{it.locked},onClick={
                val edge=members.maxOf{it.y+it.height}
                updateSelection{it.copy(y=edge-it.height).fitted()}
            }){Text("Align bottom")}
            TextButton(enabled=selection.size>1,onClick={val items=current.layers.filter{it.id in selection};val x=items.minOfOrNull{it.x};if(x!=null)updateSelection{it.copy(x=x)}}){Text("Align left")}
            TextButton(enabled=selection.size>1,onClick={val items=current.layers.filter{it.id in selection};val y=items.minOfOrNull{it.y};if(y!=null)updateSelection{it.copy(y=y)}}){Text("Align top")}
            TextButton(enabled=selection.isNotEmpty(),onClick={updateSelection{it.copy(x=(1f-it.width)/2)}}){Text("Center X")}
            TextButton(enabled=selection.isNotEmpty(),onClick={updateSelection{it.copy(y=(1f-it.height)/2)}}){Text("Center Y")}
        }}
    if(p.layers.isEmpty())Text("Tap Add element to place a clock, image, text or other item.",color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
    val groups=p.layers.asReversed().map{it.group}.filter{it.isNotBlank()}.distinct()
    p.layers.asReversed().forEachIndexed{order,l->key(l.id){
        if(l.group.isNotBlank() && p.layers.asReversed().getOrNull(order-1)?.group!=l.group)
            Text("Group "+(groups.indexOf(l.group)+1),fontSize=12.sp,fontWeight=FontWeight.SemiBold)
        Row(Modifier.padding(start=if(l.group.isBlank())0.dp else 14.dp).fillMaxWidth().testTag("layer_order_"+order).semantics {
            stateDescription = listOfNotNull("Layer ${order+1}", if (l.locked) "Locked" else null,
                if (l.hidden) "Hidden" else null).joinToString(", ")
            if (!l.locked) customActions = listOf("Raise layer" to 1,"Lower layer" to -1).mapNotNull { (label,step) ->
                if (order-step !in current.layers.indices) null else CustomAccessibilityAction(label) {
                    checkpoint()
                    changed(StudioParts.reorder(current,l.id,-step))
                    true
                }
            }
        }.background(if(l.id in selection)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(10.dp)).combinedClickable(onLongClickLabel="Layer actions",onLongClick={actions=l.id},onClick={choose(l);if(!multi)tab="Properties"}).padding(horizontal=12.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
            var dragging by remember{mutableStateOf(false)}
            val density=LocalDensity.current
            Text("☰",modifier=Modifier.testTag("drag_rank_"+order).background(if(dragging)MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                .pointerInput(l.id,l.locked){
                    if(!l.locked){
                        var distance=0f
                        var moved=false
                        detectDragGestures(onDragStart={dragging=true;distance=0f;moved=false},
                            onDragEnd={dragging=false},onDragCancel={dragging=false}){change,amount->
                            change.consume()
                            distance+=amount.y
                            val step=with(density){64.dp.toPx()}
                            val count=(distance/step).toInt()
                            if(count!=0){
                                val next=StudioParts.reorder(current,l.id,count)
                                if(next!=current){
                                    if(!moved){checkpoint();moved=true}
                                    changed(next)
                                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                }
                                distance-=count*step
                            }
                        }
                    }
                }.padding(horizontal=8.dp,vertical=14.dp))
            val thumb=remember(l){CanvasArt.render(context,Preset(type="Custom",glassStyle="Clear",borderWidth=0,layers=listOf(l.copy(x=.1f,y=.1f,width=.8f,height=.8f,hidden=false))),64,64,.7f)};Image(thumb.asImageBitmap(),null,modifier=Modifier.size(36.dp).background(Color(0xFF353535),RoundedCornerShape(7.dp)));Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Text(l.label,maxLines=1);Text(l.kind+if(p.wideAt>0)" · "+l.displayOn else "",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)}
            TextButton(onClick={edit(l.copy(hidden=!l.hidden))}){Text(if(l.hidden)"Show" else "Hide")}
            TextButton(onClick={edit(l.copy(locked=!l.locked))}){Text(if(l.locked)"Unlock" else "Lock")}
        }
    }}
    }
    if(tab=="Properties"&&active==null)Text("Select a layer on the canvas or in Layers.",color=MaterialTheme.colorScheme.secondary)
    if(tab=="Properties"&&active!=null){
        Text(active.label,fontSize=20.sp,fontWeight=FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(4.dp)){
            OutlinedButton(onClick={styleOpen=true;geometryOpen=false},modifier=Modifier.weight(1f),contentPadding=PaddingValues(horizontal=4.dp)){Text("Style")}
            OutlinedButton(onClick={geometryOpen=true;styleOpen=false},modifier=Modifier.weight(1f).testTag("layer_position"),contentPadding=PaddingValues(horizontal=4.dp)){Text("Position")}
        }
        if(!geometryOpen && !styleOpen){
            if(p.wideAt>0){
                Text("Show on",fontSize=12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    listOf("Both","Cover","Unfolded").forEach{screen->
                        FilterChip(selected=active.displayOn==screen,enabled=!active.locked,onClick={
                            edit(active.copy(displayOn=screen))
                            if(screen!="Both"){onSize(if(screen=="Unfolded")"Wide" else "Large")}
                        },label={Text(screen)},modifier=Modifier.testTag("show_on_"+screen))
                    }
                }
            }
            if(active.action!="Toggle details"){
                Text("Show when",fontSize=12.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    listOf("Always","Collapsed","Expanded").forEach{state->
                        FilterChip(selected=active.showWhen==state,enabled=!active.locked,onClick={
                            edit(active.copy(showWhen=state))
                            if(state!="Always")details=state=="Expanded"
                        },label={Text(state)},modifier=Modifier.testTag("show_when_"+state))
                    }
                }
            }
        }
        if (active.componentId.isNotEmpty()) {
            TextButton(onClick = { edit(active.copy(componentId="",componentLayer="")) }) {
                Text("Unlink layer style")
            }
        }
        if(geometryOpen){
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            val index = current.layers.indexOfFirst { it.id == active.id }
            for ((label,step) in listOf("Raise layer" to 1, "Lower layer" to -1)) {
                TextButton(enabled = !active.locked && index + step in current.layers.indices, onClick = {
                    checkpoint()
                    changed(StudioParts.reorder(current,active.id,-step))
                }) { Text(label) }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            for ((label,delta) in listOf("Narrower" to (-.01f to 0f), "Wider" to (.01f to 0f),
                "Shorter" to (0f to -.01f), "Taller" to (0f to .01f))) {
                TextButton(enabled = !active.locked, onClick = {
                    edit(CanvasGeometry.resize(active,delta.first,delta.second,false,false,false))
                }) { Text(label) }
            }
        }
        Text("Size ${(active.width*100).roundToInt()}% by ${(active.height*100).roundToInt()}%")
        Text("Nudge · 0.5% per tap",fontSize=12.sp)
        Text("X "+(active.x*1000).roundToInt()/10f+"%   Y "+(active.y*1000).roundToInt()/10f+"%",modifier=Modifier.testTag("layer_coordinates"),fontSize=12.sp)
        Row(Modifier.fillMaxWidth()){
            listOf("Left" to (-.005f to 0f),"Right" to (.005f to 0f),"Up" to (0f to -.005f),"Down" to (0f to .005f)).forEach{(label,delta)->
                TextButton(enabled=!active.locked,onClick={
                    val items=current.layers.filter{it.id in selection&&!it.locked}
                    if(items.isNotEmpty()){
                        val dx=delta.first.coerceIn(-items.minOf{it.x},(1f-items.maxOf{it.x+it.width}).coerceAtLeast(0f))
                        val dy=delta.second.coerceIn(-items.minOf{it.y},(1f-items.maxOf{it.y+it.height}).coerceAtLeast(0f))
                        updateSelection{it.copy(x=it.x+dx,y=it.y+dy)}
                    }
                },modifier=Modifier.weight(1f).testTag("nudge_"+label),contentPadding=PaddingValues(horizontal=1.dp)){Text(label)}
            }
        }
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){TextButton(onClick={copiedStyle=active;assetNotice="Style copied"}){Text("Copy style")};TextButton(enabled=copiedStyle!=null,onClick={copiedStyle?.let{edit(CanvasGeometry.pasteStyle(active,it));assetNotice="Style pasted"}}){Text("Paste style")}}
        Text("Tap or drag the element on the preview to reposition it.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
        if(layerMore){OutlinedTextField(active.label,{replace(active.copy(label=it.take(80)))},label={Text("Layer name")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            TextButton(onClick={checkpoint();val list=current.layers.toMutableList();val i=list.indexOfFirst{it.id==active.id};if(i>=0&&i<list.lastIndex){java.util.Collections.swap(list,i,i+1);changed(current.copy(layers=list))}}){Text("Forward")}
            TextButton(onClick={checkpoint();val list=current.layers.toMutableList();val i=list.indexOfFirst{it.id==active.id};if(i>0){java.util.Collections.swap(list,i,i-1);changed(current.copy(layers=list))}}){Text("Back")}
            TextButton(enabled=p.layers.size<24,onClick={checkpoint();val copy=active.copy(id=UUID.randomUUID().toString(),label=active.label.take(70)+" copy",group="",x=active.x+.04f,y=active.y+.04f).fitted();changed(current.copy(layers=current.layers+copy));selected=copy.id;selection=setOf(copy.id)}){Text("Copy")}
            TextButton(enabled=!active.locked,onClick={checkpoint();changed(current.copy(layers=current.layers.filterNot{it.id==active.id}));selected=null;selection=emptySet()}){Text("Delete")}
        }
        }
        if(active.kind=="Switch"||active.kind=="Button")InteractiveFields(active){edit(it)}
        if(active.kind=="Photo"){
            LayerSlider("Blur",active.blur,0..24,true,{replace(active.copy(blur=it))},{checkpoint()})
            OutlinedButton(onClick={
                checkpoint()
                val background=active.copy(x=0f,y=0f,width=1f,height=1f,blur=if(active.blur==0)10 else active.blur,
                    radius=p.radius,opacity=65,mask="Rounded")
                changed(current.copy(layers=listOf(background)+current.layers.filterNot{it.id==active.id}))
            }){Text("Use as blurred background")}
        }
        if(active.kind=="Text")Options(listOf("Straight","Arc","Circle"),active.option.takeIf{it in listOf("Arc","Circle")}?:"Straight"){
            edit(active.copy(option=if(it=="Straight")"" else it))
        }
        if(active.kind=="Album art")Options(listOf("Sleeve","Vinyl","CD"),if(active.option=="CD")"CD" else if(active.spin)"Vinyl" else "Sleeve"){
            edit(active.copy(option=if(it=="CD")it else "",mask=if(it=="Sleeve")"Rounded" else "Circle",spin=it!="Sleeve"))
        }
        if(active.kind=="Text" && active.option !in listOf("Arc","Circle"))FilterChip(selected=active.option=="Fit",onClick={edit(active.copy(option=if(active.option=="Fit")"" else "Fit"))},label={Text("Fit long text")})
        if(active.kind=="System info" && active.option=="Bluetooth battery")AccessoryPicker()
        if(active.kind=="Agenda")FilterChip(selected=active.option=="Next countdown",onClick={edit(active.copy(option=if(active.option=="Next countdown")"Calendar" else "Next countdown"))},label={Text("Next event countdown")})
        if(active.kind=="Text")OutlinedTextField(active.value,{replace(active.copy(value=it.take(250)))},label={Text("Text")},modifier=Modifier.fillMaxWidth())
        if(active.kind=="Photo")OutlinedButton(onClick={photoTarget=active.id;photo.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text("Choose image")}
        if(active.kind=="GIF"){OutlinedButton(onClick={assetTarget=active.id;gifPicker.launch(arrayOf("image/gif","application/octet-stream"))},modifier=Modifier.fillMaxWidth()){Text("Import animated GIF")};Text("Animated editor preview only. Home screen displays the first frame.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)}
        if (active.kind=="Music bars") {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                PlaybackStyle.modes.forEach { mode ->
                    FilterChip(active.option.ifBlank { "Bars" } == mode,
                        { edit(active.copy(option=mode)) },label={ Text(mode) })
                }
            }
        }
        if(active.kind=="Music bars")Text("Decorative playback animation, not a measured audio waveform. Home screen displays static bars.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
        if(active.kind=="World clock"){Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){UtilityElements.zones.forEach{o->FilterChip(selected=active.option==o,onClick={edit(active.copy(option=o))},label={Text(o.substringAfterLast('/').replace('_',' '))})}}}
        if(active.kind=="Agenda")OutlinedButton(onClick={calendarPermission.launch(android.Manifest.permission.READ_CALENDAR)}){Text("Connect calendar")}
        if(active.kind=="Checklist")TaskFields(active){replace(it)}
        if(active.kind=="Screen time")OutlinedButton(onClick={context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))}){Text("Allow usage access")}
        if(active.kind=="Settings shortcut")Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){UtilityElements.shortcuts.forEach{o->FilterChip(selected=active.option==o,onClick={edit(active.copy(option=o))},label={Text(o)})}}
        if(active.kind=="Countdown"){
            OutlinedTextField(active.value,{replace(active.withTarget(it))},label={Text("Target date · YYYY-MM-DD")},singleLine=true,modifier=Modifier.fillMaxWidth())
            Text(AdvancedElements.countdown(active.value),color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
        }
        if(active.kind=="Battery")FilterChip(active.option=="Charging bar",{edit(active.copy(option=if(active.option=="Charging bar")"" else "Charging bar"))},{Text("Charging bar")})
        if(active.kind=="Calendar")Text(if(active.option=="Week agenda")"This week and today’s events" else "Calendar with today highlighted",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
        if(active.kind=="Analog clock")Text("Live native hour and minute hands. Custom tint on Android 12+.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
        if(active.kind=="Ring"||active.kind=="System info"||active.kind=="Weather"){
            val options=when(active.kind){"Ring"->AdvancedElements.ringSources;"System info"->AdvancedElements.systemSources;"Weather"->AdvancedElements.weatherFields;else->AdvancedElements.haActions}
            Text("Data / action",fontWeight=FontWeight.Medium)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){options.forEach { option ->
                FilterChip(selected=active.option==option,onClick={
                    val action=when {
                        option=="Forecast switch" -> "Toggle details"
                        active.option=="Forecast switch" && active.action=="Toggle details" -> "Refresh"
                        else -> active.action
                    }
                    edit(active.copy(option=option,action=action))
                },label={Text(option)})
            }}
        }
        if(active.kind=="Ring"){
            LayerSlider("Ring thickness",active.stroke,1..30,true,{replace(active.copy(stroke=it))},{checkpoint()})
            Row(verticalAlignment=Alignment.CenterVertically){Text("Show percentage",Modifier.weight(1f));Switch(active.showValue,{edit(active.copy(showValue=it))})}
        }
        if(active.kind=="Weather"){
            if (active.option=="Forecast switch") Text("Tap the installed forecast to switch between hourly and seven-day views.")
            if (active.option=="Live capsule") {
                Text("Shows playing music, charging, an event in the next two hours, then weather.")
                TextButton(onClick={ calendarPermission.launch(android.Manifest.permission.READ_CALENDAR) }) { Text("Allow calendar access") }
                TextButton(onClick={ context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }) { Text("Allow music access") }
            }
            OutlinedTextField(active.latitude,{replace(active.copy(latitude=it.take(24)))},label={Text("Latitude")},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(active.longitude,{replace(active.copy(longitude=it.take(24)))},label={Text("Longitude")},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedButton(onClick={assetNotice="Fetching weather…";Weather.request(context,active){ok->assetNotice=if(ok)"Weather updated"else "Weather unavailable. Check coordinates and connection."}},modifier=Modifier.fillMaxWidth()){Text("Fetch weather")}
            Text("US units · coordinates are sent to Open-Meteo. Cached forecasts refresh periodically.",color=MaterialTheme.colorScheme.secondary,fontSize=12.sp)
        }
        if(active.kind in listOf("Slideshow","Photo collage")){
            OutlinedButton(enabled=active.photos.size<(if(active.kind=="Photo collage")6 else 20),onClick={assetTarget=active.id;slidePicker.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text("Add photos ("+active.photos.size+"/"+(if(active.kind=="Photo collage")6 else 20)+")")}
            if(active.kind=="Slideshow")LayerSlider("Interval · minutes",active.interval,15..120,true,{replace(active.copy(interval=it))},{checkpoint()})
            active.photos.forEachIndexed{index,name->Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text("Photo "+(index+1),Modifier.weight(1f));TextButton(enabled=index>0,onClick={val list=active.photos.toMutableList();java.util.Collections.swap(list,index,index-1);edit(active.copy(photos=list))}){Text("↑")};TextButton(enabled=index<active.photos.lastIndex,onClick={val list=active.photos.toMutableList();java.util.Collections.swap(list,index,index+1);edit(active.copy(photos=list))}){Text("↓")};TextButton(onClick={edit(active.copy(photos=active.photos.filterIndexed{i,_->i!=index}))}){Text("Remove")}}}
            Text("Photos are stored locally; home-screen refreshes are approximate because Android schedules background work.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
        }
        if(active.kind=="HA control")HomeFields(active){replace(it)}

        if(active.accent||(active.kind=="Ring"&&active.option=="Music")||active.kind in listOf("Track title","Artist","Album art","Progress","Play / pause","Previous","Next","Music bars"))TextButton(onClick={context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Enable music access")}
        if(!layerMore)TextButton(onClick={layerMore=true}){Text("Rename, duplicate or delete element")}
        TextButton(onClick={geometryOpen=!geometryOpen}){Text(if(geometryOpen)"▾ Position and size" else "› Position and size")}
        if(geometryOpen){
        LayerSlider("X",(active.x*100).roundToInt(),0..100, !active.locked,{replace(active.copy(x=it/100f))},{checkpoint()})
        LayerSlider("Y",(active.y*100).roundToInt(),0..100,!active.locked,{replace(active.copy(y=it/100f))},{checkpoint()})
        LayerSlider("Width",(active.width*100).roundToInt(),6..100,!active.locked,{replace(active.copy(width=it/100f))},{checkpoint()})
        LayerSlider("Height",(active.height*100).roundToInt(),6..100,!active.locked,{replace(active.copy(height=it/100f))},{checkpoint()})
        }
        FormulaPanel(active){replace(it)}
        TextButton(onClick={styleOpen=!styleOpen}){Text(if(styleOpen)"▾ Colors, text and effects" else "› Colors, text and effects")}
        if(styleOpen){
        if(active.kind !in listOf("Clock","Date","Analog clock","World clock","Checklist","Switch")){LayerSlider("Rotation · degrees",active.rotation,-180..180,!active.locked,{replace(active.copy(rotation=it))},{checkpoint()});if(active.action!="None"&&active.rotation!=0)Text("Tap area remains rectangular and unrotated.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)}
        if(active.kind !in listOf("Clock","Date","Analog clock","Calendar","Ring","Progress","Music bars","Photo","Album art","Slideshow","GIF","Icon","App shortcut")){
            if (active.kind in listOf("Text","Weather","Button")) {
                LayerSlider("Line height · %",active.lineHeight,80..180,true,{replace(active.copy(lineHeight=it))},{checkpoint()})
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    TextButton(onClick={edit(active.copy(outline=0,glow=0,shadow=0))}) { Text("Plain text") }
                    TextButton(onClick={edit(active.copy(outline=1,glow=5,shadow=0,tracking=6))}) { Text("Neon edge") }
                    TextButton(onClick={edit(active.copy(outline=0,glow=0,shadow=7,shadowY=3,weight=600))}) { Text("Raised text") }
                }
            }
            if(active.kind!="Shape")LayerSlider("Letter spacing",active.tracking,-5..30,true,{replace(active.copy(tracking=it))},{checkpoint()})
            if(active.shadow>0)LayerSlider("Shadow horizontal",active.shadowX,-24..24,true,{replace(active.copy(shadowX=it))},{checkpoint()})
            if(active.glow>0 && active.kind!="Shape")Options(listOf("Match")+BlackStyle.ink,active.glowInk.ifBlank{"Match"}){edit(active.copy(glowInk=if(it=="Match")"" else it))}
            LayerSlider("Shadow",active.shadow,0..24,true,{replace(active.copy(shadow=it))},{checkpoint()})
            if(active.shadow>0)LayerSlider("Shadow offset",active.shadowY,-24..24,true,{replace(active.copy(shadowY=it))},{checkpoint()})
            LayerSlider("Glow",active.glow,0..24,true,{replace(active.copy(glow=it))},{checkpoint()})
        }
        if(active.kind !in listOf("Clock","Date","Analog clock","Calendar","Ring","Progress","Music bars")){
            LayerSlider("Outline",active.outline,0..12,true,{replace(active.copy(outline=it))},{checkpoint()})
            if(active.outline>0)HexInput("Outline color",active.outlineColor){replace(active.copy(outlineColor=it))}
        }
        if(active.kind=="Shape"){
            Text("Shape",fontWeight=FontWeight.Medium)
            ShapeDesigner(active){edit(it)}
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Rounded","Rectangle","Circle","Oval","Diamond","Triangle").forEach{t->FilterChip(selected=active.shapeStyle==t,onClick={edit(active.copy(shapeStyle=t))},label={Text(t)})}}
            Row(verticalAlignment=Alignment.CenterVertically){Text("Gradient fill",Modifier.weight(1f));Switch(active.fillEnd.isNotEmpty(),{edit(active.copy(fillEnd=if(it)"#303030" else ""))})}
            if(active.fillEnd.isNotEmpty())LayerSlider("Fill angle",if(active.fillAngle<0)45 else active.fillAngle,0..360,true,{replace(active.copy(fillAngle=it))},{checkpoint()})
        if(active.fillEnd.isNotEmpty())HexInput("Gradient end",active.fillEnd){replace(active.copy(fillEnd=it))}
        }
        if(active.kind in listOf("Photo","Album art","Slideshow","Icon","App shortcut","GIF")){
            Text("Image mask",fontWeight=FontWeight.Medium)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Rounded","Rectangle","Circle","Oval","Diamond","Triangle").forEach{t->FilterChip(selected=active.mask==t,onClick={edit(active.copy(mask=t))},label={Text(t)})}}
            LayerSlider("Crop zoom",active.cropZoom,100..250,true,{replace(active.copy(cropZoom=it))},{checkpoint()})
            LayerSlider("Crop horizontal",active.cropX,-100..100,true,{replace(active.copy(cropX=it))},{checkpoint()})
            LayerSlider("Crop vertical",active.cropY,-100..100,true,{replace(active.copy(cropY=it))},{checkpoint()})
        }
        if(active.kind=="Album art")LayerSlider("Artwork blur",active.blur,0..24,true,{replace(active.copy(blur=it))},{checkpoint()})
        if(active.kind=="Album art"){Row(verticalAlignment=Alignment.CenterVertically){Text("Spin artwork in editor",Modifier.weight(1f));Switch(active.spin,{edit(active.copy(spin=it))})}}
        if(active.kind=="Progress"){
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Rounded","Square","Segments","Dot").forEach{t->FilterChip(selected=active.progressStyle==t,onClick={edit(active.copy(progressStyle=t))},label={Text(t)})}}
            LayerSlider("Bar thickness",active.stroke,1..30,true,{replace(active.copy(stroke=it))},{checkpoint()})
        }
        LayerSlider("Opacity",active.opacity,0..100,true,{replace(active.copy(opacity=it))},{checkpoint()})
        LayerSlider("Text size",active.size,8..100,true,{replace(active.copy(size=it))},{checkpoint()})
        LayerSlider("Corners",active.radius,0..50,true,{replace(active.copy(radius=it))},{checkpoint()})
        Text(if(active.kind=="Shape")"Black fill" else "Text and icon brightness")
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){(if(active.kind=="Shape")BlackStyle.surfaces else BlackStyle.ink).forEach{c->Box(Modifier.size(34.dp).background(Color(android.graphics.Color.parseColor(c)),RoundedCornerShape(8.dp)).border(1.dp,Color.Gray,RoundedCornerShape(8.dp)).clickable{edit(active.copy(color=c))})}}
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Left","Center","Right").forEach{a->FilterChip(selected=active.align==a,onClick={edit(active.copy(align=a))},label={Text(a)})}}
        if(active.kind!="Clock"&&active.kind!="Date"){Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Sans","Serif","Mono","Condensed").forEach{f->FilterChip(selected=active.font==f,onClick={edit(active.copy(font=f,fontFile=""))},label={Text(f)})}};Row(verticalAlignment=Alignment.CenterVertically){Text("Bold",Modifier.weight(1f));Switch(if(active.weight>0)active.weight>=600 else active.bold,{edit(active.copy(bold=it,weight=0))})}}
        if(active.kind in listOf("Text","Button","Switch","Checklist","Track title","Artist","Battery","Weather","Countdown","Settings shortcut","System info","Screen time","Network")){
            TypeSample(p.layout.typography(active))
            Text("Font weight")
            Row(Modifier.horizontalScroll(rememberScrollState())){
                listOf(100,200,300,400,500,600,700,800,900).forEach{weight->
                    FilterChip(selected=(if(active.weight!=0)active.weight else if(active.bold)700 else 400)==weight,
                        onClick={edit(active.copy(weight=weight,bold=weight>=600))},label={Text(weight.toString())})
                }
            }
        }
        if(active.kind!="Clock"&&active.kind!="Date"){FontShelf(active){edit(active.copy(fontFile=it))};OutlinedButton(onClick={assetTarget=active.id;fontPicker.launch(arrayOf("*/*"))}){Text(if(active.fontFile.isEmpty())"Import font (TTF / OTF)" else "Replace imported font")};if(active.fontFile.isNotEmpty())TextButton(onClick={edit(active.copy(fontFile=""))}){Text("Use system font")}}
        if(active.kind in listOf("Icon","App shortcut")){OutlinedButton(onClick={assetTarget=active.id;iconPicker.launch(arrayOf("image/*","image/svg+xml","application/octet-stream","text/xml"))}){Text("Import PNG / SVG icon")};if(active.iconFile.isNotEmpty())TextButton(onClick={edit(active.copy(iconFile=""))}){Text("Remove imported icon")};OutlinedButton(onClick={glyphSearch="";iconLibrary=true}){Text("Icon library")};Row(verticalAlignment=Alignment.CenterVertically){Text("Tint icon",Modifier.weight(1f));Switch(active.iconTint,{edit(active.copy(iconTint=it))})};Row(verticalAlignment=Alignment.CenterVertically){Text("Icon tile background",Modifier.weight(1f));Switch(active.iconBackground,{edit(active.copy(iconBackground=it))})}}
        }
        if(active.kind !in listOf("Checklist","Switch"))TextButton(onClick={actionOpen=!actionOpen}){Text(if(actionOpen)"▾ Tap action" else "› Tap action")}
        if(actionOpen && active.kind !in listOf("Checklist","Switch")){
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){CanvasLayer.actions.filter{it!="Home Assistant"||active.kind=="HA control"}.forEach{a->FilterChip(selected=active.action==a,onClick={edit(active.copy(action=a,showWhen=if(a=="Toggle details")"Always" else active.showWhen,value=if(active.kind=="Button"&&active.value==active.action)a else active.value))},label={Text(a)})}}
        if(active.action in PlayerTools.modes)Text("Requires a player session offering this control. A dash means unavailable.")
        if(active.action in PlayerTools.timers)Text("Opens your Clock app with the selected duration.")
        if(active.kind=="App shortcut"||active.action=="Open app")OutlinedButton(onClick={search="";choosingApp=true},modifier=Modifier.fillMaxWidth()){Text(if(active.app.isBlank())"Choose app" else active.app)}
        if(active.kind!="Settings shortcut"&&active.action=="Open settings")Row(Modifier.horizontalScroll(rememberScrollState())){UtilityElements.shortcuts.forEach{o->FilterChip(selected=active.option==o,onClick={edit(active.copy(option=o))},label={Text(o)})}}
        if(active.action=="Open URL")OutlinedTextField(active.url,{replace(active.copy(url=it.take(1000)))},label={Text("https:// URL")},singleLine=true,modifier=Modifier.fillMaxWidth())
        }
    }
    if(tab=="Widget") InspectorSection {
        EditorGroup("Interactions and Fold layouts"){
            if(p.layers.none{it.action=="Toggle details"}){
                OutlinedButton(enabled=p.layers.size<24,onClick={
                    val toggle=CanvasLayer.create("Button").copy(value="Details ↕",action="Toggle details",y=.78f,height=.2f)
                    checkpoint()
                    changed(current.copy(layers=current.layers+toggle))
                    selected=toggle.id
                    selection=setOf(toggle.id)
                },modifier=Modifier.testTag("add_details")){Text("+ Details button")}
            }
            Text("Use Show when in layer properties to swap controls. Tap Details in Preview or on the home screen.",fontSize=12.sp)
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("Separate Fold layouts",Modifier.weight(1f))
                Switch(source.wideAt>0,{enabled->
                    checkpoint()
                    if(enabled)onSize("Large")
                    onChange(if(enabled)StudioParts.freezePositions(source.copy(wideAt=360)) else source.copy(wideAt=0))
                },modifier=Modifier.testTag("fold_layouts"))
            }
            if(source.wideAt>0){
                val count=source.layers.count{it.displayOn=="Both"}
                if(count>0)TextButton(enabled=source.layers.size+count<=24,onClick={
                    checkpoint()
                    onChange(StudioParts.separate(base))
                }){Text(if(source.layers.size+count<=24)"Separate cover and unfolded content" else "Separate content needs "+(source.layers.size+count)+" of 24 layers")}
                Text(if(separate)"New layers appear only on the current layout." else "Layers set to Both share content across layouts.",fontSize=12.sp)
                FilterChip(follow,{follow=!follow},{Text("Follow screen width in preview")})
                Text("Android selects the layout by widget width. Make the unfolded widget wider than the cover widget.",fontSize=12.sp)
                LayerSlider("Unfolded from · dp",source.wideAt,160..640,true,{onChange(source.copy(wideAt=it))},{checkpoint()})
                TextButton(onClick={checkpoint();onChange(StudioParts.freezePositions(source.copy(layers=source.layers.map{it.copy(wideBox=null)})))}){Text("Copy cover positions to unfolded")}
            }
        }
        EditorGroup("Wallpaper and textures"){
            Row(Modifier.horizontalScroll(rememberScrollState())){
                TextButton(enabled=p.layers.size<24,onClick={wallpaper=true;texture=false;backgroundPicker.launch("image/*")}){Text("Frost wallpaper")}
                TextButton(enabled=p.layers.size<24,onClick={wallpaper=false;texture=false;backgroundPicker.launch("image/*")}){Text("Import background")}
                TextButton(enabled=p.layers.size<24,onClick={wallpaper=false;texture=true;backgroundPicker.launch("image/*")}){Text("Tile texture")}
            }
            Row(Modifier.fillMaxWidth()){
                TextButton(onClick={checkpoint();changed(QuickStyles.apply(current,"Transparent").copy(borderWidth=0))}){Text("Transparent")}
                TextButton(onClick={checkpoint();changed(QuickStyles.apply(current,"Frosted").copy(borderWidth=1))}){Text("Frosted")}
            }
            Row(Modifier.horizontalScroll(rememberScrollState())){
                OutlinedButton(onClick={checkpoint();changed(BlackSeries.finish(current,"OLED"))}){Text("Pure black OLED")}
                TextButton(onClick={checkpoint();onChange(StudioParts.freezePositions(source.copy(wideAt=340)));onSize("Wide")}){Text("Galaxy Fold preset")}
            }
            Text("Pair a wallpaper sample with the design. Adjust crop and blur on its photo layer.",fontSize=12.sp)
        }
        OutlinedTextField(p.name,{changed(current.copy(name=it.take(80)))},label={Text("Widget name")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Glass","Solid","Clear","Gradient").forEach{t->FilterChip(selected=p.glassStyle==t,onClick={changed(current.copy(glassStyle=t))},label={Text(t)})}}
        if(p.glassStyle=="Gradient"){
            Text("Set the black fade in Glass preview.")
            LayerSlider("Gradient angle",p.gradientAngle,0..360,true,{changed(current.copy(gradientAngle=it))},{})
        }
        OutlinedButton(onClick={previewFrame.get()?.let{WallpaperPreviewActivity.show(context,it)}},
            modifier=Modifier.fillMaxWidth().testTag("wallpaper_preview")){Text("Preview on wallpaper")}
        PresetPanel(p){checkpoint();changed(it)}
        StylePanel(p,wide,{onSize(if(it)"Wide" else "Large")}){changed(it)}
        EditorGroup("Surface controls"){
            GlassControls(p){changed(it)}
            LayerSlider("Background opacity",p.opacity,0..100,true,{changed(current.copy(opacity=it))},{})
            LayerSlider("Rounded corners",p.radius,0..40,true,{changed(current.copy(radius=it,finish=current.finish.copy(adaptiveCorners=false,pill=false)))},{})
        }
        TextButton(onClick={effectsMore=!effectsMore}){Text(if(effectsMore)"Hide advanced background options" else "More background options")}
        if(effectsMore){Text("Custom canvas size · preview ratio",fontWeight=FontWeight.Medium)
        LayerSlider("Width · dp",p.canvasWidth,80..800,true,{changed(current.copy(canvasWidth=it));onSize("Custom")},{})
        LayerSlider("Height · dp",p.canvasHeight,80..800,true,{changed(current.copy(canvasHeight=it));onSize("Custom")},{})
        Text("The launcher determines actual home-screen size.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)
        Text("Glass effects",fontWeight=FontWeight.Medium)
        LayerSlider("Reflection highlight",p.highlight,0..100,true,{changed(current.copy(highlight=it))},{})
        LayerSlider("Frost texture",p.frost,0..100,true,{changed(current.copy(frost=it))},{})
        LayerSlider("Inner shadow",p.innerShade,0..100,true,{changed(current.copy(innerShade=it))},{})
        LayerSlider("Edge glow",p.edgeGlow,0..100,true,{changed(current.copy(edgeGlow=it))},{})
        if(p.edgeGlow>0)HexInput("Glow color",p.glowColor){changed(current.copy(glowColor=it))}
        Text("Frost is a simulated texture, not live wallpaper blur.",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary)

        LayerSlider("Border thickness",p.borderWidth,0..5,true,{changed(current.copy(borderWidth=it))},{})
        LayerSlider("Border opacity",p.border,0..100,true,{changed(current.copy(border=it))},{})
        OutlinedTextField(p.folder,{changed(current.copy(folder=it.take(60)))},label={Text("Folder (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Text("Apply palette",fontWeight=FontWeight.Medium)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){StudioThemes.names.forEach{t->FilterChip(selected=false,onClick={checkpoint();changed(StudioThemes.apply(current,t))},label={Text(t)})}}
        OutlinedButton(onClick=onShare,modifier=Modifier.fillMaxWidth()){Text("Share design with assets")}
        OutlinedButton(onClick=onExport,modifier=Modifier.fillMaxWidth()){Text("Export layout JSON")}
        }
        if(WidgetHealth.media(p)){
            PlayerAppearance(p){checkpoint();changed(it)}
            Text("Auto follows playback. A named player controls only that app.",fontSize=12.sp)
        }
        TapPanels(p){checkpoint();changed(it)}
        KitPanel(p){checkpoint();changed(it)}
        SmartRulePanel(p){checkpoint();changed(it)}
        if(!installed)TextButton(onClick=onManual){Text("Need help adding to home screen?")}
        Text("Share includes local images and fonts, but removes weather coordinates, URL actions and Home Assistant entity IDs. JSON exports contain settings only.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
    }
    }
    }
    }
    val config=androidx.compose.ui.platform.LocalConfiguration.current
    if(focus){
        Box(Modifier.fillMaxWidth().weight(1f).testTag("focus_canvas")){
            canvasContent(Modifier.fillMaxSize().padding(top=if(dockTop)58.dp else 0.dp,bottom=if(dockTop)0.dp else 58.dp))
            Surface(Modifier.align(if(dockTop)Alignment.TopCenter else Alignment.BottomCenter)
                .padding(3.dp).testTag("floating_tools"),shape=RoundedCornerShape(28.dp),tonalElevation=8.dp,shadowElevation=6.dp){
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=8.dp)){
                    TextButton(onClick={focus=false},modifier=Modifier.testTag("toggle_inspector")){Text("Show panels")}
                    TextButton(onClick={tray=!tray},modifier=Modifier.testTag("focus_tray")){Text(if(tray)"Collapse" else "Tools")}
                    TextButton(enabled=history.isNotEmpty(),onClick={undoEdit()}){Text("Undo")}
                    TextButton(enabled=redo.isNotEmpty(),onClick={redoEdit()}){Text("Redo")}
                    TextButton(onClick={fullPreview=true}){Text("Preview")}
                    TextButton(onClick=onCompare,modifier=Modifier.testTag("edit_compare")){Text("Compare")}
                    TextButton(onClick={dockTop=!dockTop},modifier=Modifier.testTag("move_toolbar")){Text(if(dockTop)"Dock below" else "Dock above")}
                }
            }
        }
        if(tray)inspector(Modifier.fillMaxWidth().weight(.85f).testTag("focus_inspector"))
    }else if(StudioLayout.split(config.screenWidthDp,config.screenHeightDp)) {
        Row(Modifier.fillMaxWidth().weight(1f).testTag("canvas_split"),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            canvasContent(Modifier.weight(if(canvasPriority)1.48f else if(config.screenWidthDp>=840)1.2f else .93f).fillMaxHeight().clipToBounds())
            inspector(Modifier.weight(1f).fillMaxHeight())
        }
    }else{
        canvasContent(Modifier.fillMaxWidth().testTag("canvas_compact").weight(1f).heightIn(min=90.dp,max=height.dp))
        inspector(Modifier.fillMaxWidth().weight(1f))
    }
    if(!focus)Surface(Modifier.fillMaxWidth().padding(horizontal=4.dp,vertical=4.dp),shape=RoundedCornerShape(24.dp),tonalElevation=6.dp,shadowElevation=5.dp){
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=6.dp)){
            if(!installed)TextButton(onClick=onSave){Text("Save")}
            Button(onClick=onApply){Text(if(installed)"Apply changes" else "Add to home screen")}
            if(StudioLayout.split(config.screenWidthDp,config.screenHeightDp)){
                TextButton(onClick={canvasPriority=!canvasPriority},modifier=Modifier.testTag("balance_panes")){
                    Text(if(canvasPriority)"Wider panel" else "Wider canvas")
                }
            }
            TextButton(onClick={compactTools=!compactTools}){Text(if(compactTools)"Expand" else "One hand")}
            if(compactTools){
                TextButton(enabled=p.layers.size<24,onClick={elementSearch="";adding=true}){Text("+ Add element")}
                TextButton(onClick={fullPreview=true}){Text("Preview")}
                TextButton(onClick=onSimple){Text("Simple")}
                TextButton(enabled=history.isNotEmpty(),onClick={undoEdit()}){Text("Undo")}
            }else{
                TextButton(onClick={tab="Layers";layerMore=true}){Text("Order")}
                TextButton(onClick={tab="Properties";styleOpen=true}){Text("Style tools")}
            }
            TextButton(onClick={tab="Widget"}){Text("Stack")}
        }
    }

    }
    current.layers.find{it.id==actions}?.let{layer->
        AlertDialog(onDismissRequest={actions=null},title={Text(layer.label)},text={
            Column(Modifier.verticalScroll(rememberScrollState()).testTag("layer_actions")){
                fun applyLayer(next:CanvasLayer){edit(next);actions=null}
                TextButton(onClick={
                    selected=layer.id;selection=setOf(layer.id);tab="Properties";tray=focus;actions=null
                }){Text("Edit element")}
                TextButton(onClick={applyLayer(layer.copy(locked=!layer.locked))}){Text(if(layer.locked)"Unlock" else "Lock")}
                TextButton(onClick={applyLayer(layer.copy(hidden=!layer.hidden))}){Text(if(layer.hidden)"Show" else "Hide")}
                TextButton(enabled=current.layers.size<24,onClick={
                    val copy=StudioParts.copies(listOf(layer)).single().let{it.copy(x=it.x+.025f,y=it.y+.025f,locked=false).fitted()}
                    checkpoint();changed(current.copy(layers=current.layers+copy))
                    selected=copy.id;selection=setOf(copy.id);actions=null
                }){Text("Duplicate")}
                listOf("Bring forward" to 1,"Send backward" to -1).forEach{(title,step)->
                    TextButton(enabled=!layer.locked && current.layers.indexOf(layer)+step in current.layers.indices,onClick={
                        checkpoint();changed(StudioParts.reorder(current,layer.id,-step));actions=null
                    }){Text(title)}
                }
            }
        },confirmButton={TextButton(onClick={actions=null}){Text("Done")}})
    }
    if(componentsOpen)ComponentShelf(source,selection,store,{componentsOpen=false}){component, link ->
        val parts = StudioParts.copies(component.layers).mapIndexed { index, layer ->
            layer.copy(componentId = if (link) component.id else "",
                componentLayer = if (link) component.layers[index].id else "")
        }
        checkpoint()
        onChange(source.copy(layers=source.layers+parts))
        selection=parts.map{it.id}.toSet();selected=selection.firstOrNull();componentsOpen=false;tab="Layers"
    }
    if(fullPreview)InteractivePreview(source,previewSize,wide,clock){fullPreview=false}
    if(iconLibrary&&active!=null)AlertDialog(onDismissRequest={iconLibrary=false},title={Text("Icon library")},text={Column(Modifier.heightIn(max=380.dp).verticalScroll(rememberScrollState())){OutlinedTextField(glyphSearch,{glyphSearch=it},label={Text("Search icons")},singleLine=true);OutlinedButton(onClick={iconPackPicker.launch(arrayOf("image/*","image/svg+xml","application/octet-stream","text/xml"))},modifier=Modifier.fillMaxWidth()){Text("Import local icon set")};if(importedIcons.isNotEmpty()){Text("Imported",fontWeight=FontWeight.Medium);importedIcons.filter{it.first.contains(glyphSearch,true)}.chunked(3).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){row.forEach{item->Column(Modifier.weight(1f).clickable{edit(active.copy(glyph="",iconFile=item.second));iconLibrary=false}.padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){CanvasArt.localImage(context,item.second)?.let{Image(it.asImageBitmap(),item.first,modifier=Modifier.size(30.dp))};Text(item.first,fontSize=11.sp,maxLines=2)}};repeat(3-row.size){Spacer(Modifier.weight(1f))}}}};Text("Built-in",fontWeight=FontWeight.Medium);StudioIcons.names.filter{it.contains(glyphSearch,true)}.chunked(3).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){row.forEach{name->Column(Modifier.weight(1f).clickable{edit(active.copy(glyph=name,iconFile=""));iconLibrary=false}.padding(8.dp),horizontalAlignment=Alignment.CenterHorizontally){StudioIcons.bitmap(name)?.let{Image(it.asImageBitmap(),name,modifier=Modifier.size(30.dp))};Text(name,fontSize=11.sp)}};repeat(3-row.size){Spacer(Modifier.weight(1f))}}}}},confirmButton={TextButton(onClick={iconLibrary=false}){Text("Cancel")}})
    if(adding)AlertDialog(onDismissRequest={adding=false},title={Text("Add element")},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())){OutlinedTextField(elementSearch,{elementSearch=it},label={Text("Search elements")},singleLine=true,modifier=Modifier.fillMaxWidth());(recent+CanvasLayer.kinds).distinct().filter{it.contains(elementSearch,true)}.forEach{k->TextButton(onClick={checkpoint();val l=CanvasLayer.create(k).copy(displayOn=target);changed(current.copy(layers=current.layers+l));selected=l.id;selection=setOf(l.id);actionOpen=k=="Button"||k=="App shortcut";tab="Properties";recent=(listOf(k)+recent).distinct().take(5);adding=false},modifier=Modifier.fillMaxWidth()){Text(k)}}}},confirmButton={TextButton(onClick={adding=false}){Text("Cancel")}})
    if(choosingApp&&active!=null){val apps=remember{val i=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);context.packageManager.queryIntentActivities(i,0).distinctBy{it.activityInfo.packageName}.sortedBy{it.loadLabel(context.packageManager).toString().lowercase()}};AlertDialog(onDismissRequest={choosingApp=false},title={Text("Choose app")},text={Column{OutlinedTextField(search,{search=it},singleLine=true,label={Text("Search")});Column(Modifier.heightIn(max=350.dp).verticalScroll(rememberScrollState())){apps.filter{it.loadLabel(context.packageManager).toString().contains(search,true)}.forEach{a->TextButton(onClick={edit(active.copy(app=a.activityInfo.packageName,action="Open app"));choosingApp=false}){Text(a.loadLabel(context.packageManager).toString())}}}}},confirmButton={TextButton(onClick={choosingApp=false}){Text("Cancel")}})}
}
@Composable private fun LayerSlider(label:String,value:Int,range:IntRange,enabled:Boolean,onChange:(Int)->Unit,onStart:()->Unit) {
    var editing by remember{mutableStateOf(false)}
    Column{Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f));Text(value.toString(),color=MaterialTheme.colorScheme.secondary)};Slider(value=value.toFloat().coerceIn(range.first.toFloat(),range.last.toFloat()),onValueChange={if(!editing){onStart();editing=true};onChange(it.roundToInt())},onValueChangeFinished={editing=false},enabled=enabled,valueRange=range.first.toFloat()..range.last.toFloat())}
}

@Composable private fun HexInput(label:String,value:String,onChange:(String)->Unit){
    Text(label)
    val surface=label=="Gradient end"
    Options(if(surface)BlackStyle.surfaces else BlackStyle.ink,BlackStyle.tone(value,surface),onChange)
}

@Composable internal fun InteractiveFields(layer:CanvasLayer,update:(CanvasLayer)->Unit){
    if(layer.kind=="Button"){
        OutlinedTextField(layer.value,{update(layer.copy(value=it.take(80)))},label={Text("Button label")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Text("Tap action · "+layer.action+" · Configure in Advanced",fontSize=12.sp)
    }else{
        OutlinedTextField(layer.label,{update(layer.copy(label=it.take(80)))},label={Text("Switch label")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("Local switch",Modifier.weight(1f))
            Switch(layer.value=="On",{update(layer.copy(value=if(it)"On" else "Off"))},modifier=Modifier.testTag("local_switch"))
        }
        Text("Each home screen widget remembers its own switch state.",fontSize=12.sp)
    }
}

@Composable internal fun TaskFields(layer:CanvasLayer,update:(CanvasLayer)->Unit){
    val layer=layer.today()
    FilterChip(selected=layer.daily(),onClick={update(layer.copy(option=if(layer.daily())"" else "Daily habit",habitDay=java.time.LocalDate.now().toString()))},label={Text("Reset daily")})
    val rows=UtilityElements.tasks(layer.value)
    OutlinedTextField(layer.value,{raw->
        val budget=UtilityElements.tasks(raw).count{it.startsWith("[ ] ")||UtilityElements.checked(it)}*4
        if(raw.length<=250+budget || raw.length<layer.value.length)update(layer.copy(value=raw,rotation=0))
    },label={Text("Tasks · one per line")},modifier=Modifier.fillMaxWidth().testTag("task_input"))
    val count=layer.value.lineSequence().count{it.isNotBlank()}
    Text(if(count>8)"Only the first 8 tasks appear. Extra lines are saved." else "Tap a row here or on your widget. Up to 8 tasks.",fontSize=12.sp)
    if(rows.isNotEmpty()){
        val done=rows.count{UtilityElements.checked(it)}
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("$done of ${rows.size} complete",modifier=Modifier.weight(1f))
            TextButton(enabled=done>0,onClick={update(layer.copy(value=UtilityElements.resetVisible(layer.value),rotation=0))},
                modifier=Modifier.testTag("task_reset")){Text("Uncheck visible")}
        }
    }
    rows.forEachIndexed{index,row->
        val done=UtilityElements.checked(row)
        Row(Modifier.fillMaxWidth().testTag("task_preview_"+index).clickable{
            update(layer.copy(value=UtilityElements.toggle(layer.value,index),rotation=0))
        },verticalAlignment=Alignment.CenterVertically){
            Checkbox(done,null,modifier=Modifier.padding(12.dp))
            Text(UtilityElements.taskLabel(row),modifier=Modifier.weight(1f))
        }
    }
}

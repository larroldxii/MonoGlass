package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable internal fun ComponentShelf(source:Preset,selection:Set<String>,store:Store,close:()->Unit,insert:(Preset, Boolean)->Unit){
    var name by rememberSaveable{mutableStateOf("")}
    var items by remember{mutableStateOf(store.presets().filter{it.type=="Custom"&&it.folder=="Components"&&it.layers.isNotEmpty()})}
    AlertDialog(onDismissRequest=close,title={Text("Components")},text={
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Text("Save selected layers in Library → Components. Inserted copies can be edited independently.",fontSize=13.sp)
            if(selection.isEmpty())Text("Select layers using Multi to save a component.")
            else {
                OutlinedTextField(name,{name=it.take(70)},label={Text("Component name")},singleLine=true,modifier=Modifier.testTag("component_name"))
                Button(enabled=name.isNotBlank(),onClick={
                    val component=StudioParts.component(source,selection,name)
                    store.save(component);items=listOf(component)+items;name=""
                }){Text("Save selection")}
            }
            Text("Link styles to follow future changes to matching layers. Position, text and actions stay local.")
            items.forEach{item->
                val fits=source.layers.size+item.layers.size<=24
                if (item.id != source.id && source.folder != "Components") {
                    TextButton(enabled = fits, onClick = { insert(item,true) }) { Text("Link styles · " + item.name) }
                }
                OutlinedButton(enabled=fits,onClick={insert(item,false)},modifier=Modifier.fillMaxWidth()){
                    Text(item.name+" · "+item.layers.size+if(fits)" layers" else " · exceeds 24 layers")
                }
            }
        }
    },confirmButton={TextButton(onClick=close){Text("Done")}})
}

@Composable internal fun InteractivePreview(source:Preset,sizeName:String,startWide:Boolean,tick:Int,close:()->Unit){
    val context=LocalContext.current
    var wide by rememberSaveable(source.id){mutableStateOf(startWide)}
    var simulate by rememberSaveable(source.id){mutableStateOf(true)}
    var draft by remember(source){mutableStateOf(source)}
    var hint by remember{mutableStateOf("Try checklist rows and switches. Other taps show their action.")}
    var backdrop by remember{mutableStateOf<android.graphics.Bitmap?>(null)}
    var picked by remember{mutableStateOf<android.net.Uri?>(null)}
    var coverY by rememberSaveable(source.id){mutableFloatStateOf(.5f)}
    var wideY by rememberSaveable(source.id){mutableFloatStateOf(.5f)}
    var coverX by rememberSaveable(source.id){mutableFloatStateOf(.5f)}
    var wideX by rememberSaveable(source.id){mutableFloatStateOf(.5f)}
    var transparent by rememberSaveable(source.id){mutableStateOf(false)}
    val placement=if(wide)wideY else coverY
    val horizontal=if(wide)wideX else coverX
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->
        if(uri!=null)picked=uri
    }
    LaunchedEffect(picked){
        val uri=picked?:return@LaunchedEffect
        hint="Preparing background…"
        val result=withContext(Dispatchers.IO){runCatching{previewPhoto(context,uri)}.getOrNull()}
        if(result!=null)backdrop=result
        hint=if(result==null)"Could not open that image. Choose another." else "Preview only · adjust the widget position below."
        picked=null
    }
    val effective=remember(draft,simulate,tick){if(simulate)SmartRules.effective(context,draft) else draft}
    var expanded by rememberSaveable(source.id){mutableStateOf(false)}
    val placed=LocalHomeSize.current
    val shownSize=if(source.wideAt==0 || wide==HomeSize.wide(source,sizeName,placed))sizeName else if(wide)"Wide" else "Small"
    val (frameWidth,frameHeight)=HomeSize.box(source,shownSize,placed)
    val visible=SizeForms.arrange(effective,frameWidth,frameHeight,expanded)?:StudioParts.visible(if(wide && effective.wideAt>0)StudioParts.swap(effective)else effective,wide,expanded)
    var panels by remember(source.id){mutableStateOf(emptyMap<String,Int>())}
    val interactive=HomePanels.project(visible,panels)
    val p=if(transparent)QuickStyles.apply(interactive,"Transparent").copy(borderWidth=0) else interactive
    val foreground=foregroundPreview()
    val playback=rememberPlayback(p,foreground)
    val sky=remember(p,foreground){Weather.conditionFor(context,p)}
    val animate=motionAllowed() && foreground && (p.animatedNow(playback) || sky in Atmosphere.conditions)
    var animation by remember{mutableLongStateOf(0L)}
    LaunchedEffect(animate){while(animate){animation=android.os.SystemClock.elapsedRealtime();kotlinx.coroutines.delay(125)}}
    val flash=remember{androidx.compose.animation.core.Animatable(0f)}
    var hit by remember{mutableStateOf<CanvasLayer?>(null)}
    var taps by remember{mutableIntStateOf(0)}
    LaunchedEffect(taps){
        if(taps>0){
            flash.snapTo(.26f)
            flash.animateTo(0f,androidx.compose.animation.core.tween(280))
        }
    }
    val ratio=HomeSize.ratio(source,shownSize,placed)
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(modifier=Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background){
            Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),horizontalAlignment=Alignment.CenterHorizontally){
                Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
                    if(source.wideAt>0){
                        FilterChip(selected=!wide,onClick={wide=false},label={Text("Cover")})
                        FilterChip(selected=wide,onClick={wide=true},label={Text("Unfolded")})
                    }
                    if(source.smart.mode!="Off")FilterChip(selected=simulate,onClick={simulate=!simulate},label={Text("Smart appearance")})
                    TextButton(onClick={draft=source;expanded=false;hint="Preview reset"}){Text("Reset")}
                    Button(onClick=close){Text("Done")}
                    TextButton(onClick={picker.launch("image/*")},modifier=Modifier.testTag("choose_wallpaper")){Text("Choose wallpaper")}
                    FilterChip(transparent,{transparent=!transparent},{Text("Transparent preview")})
                    if(backdrop!=null)TextButton(onClick={backdrop=null;coverX=.5f;wideX=.5f;coverY=.5f;wideY=.5f;hint="Background removed"}){Text("Remove wallpaper")}
                }
                backdrop?.let { image ->
                    val suggestion = remember(image,horizontal,placement) {
                        val x = (horizontal * (image.width-1)).toInt()
                        val y = (placement * (image.height-1)).toInt()
                        val brightness = (-2..2).flatMap { dx -> (-2..2).map { dy ->
                            android.graphics.Color.luminance(image.getPixel(
                                (x+dx*image.width/16).coerceIn(0,image.width-1),
                                (y+dy*image.height/16).coerceIn(0,image.height-1)))
                        } }.average()
                        if (brightness > .18) "Bright area · use a darker glass finish for white text."
                        else "Dark area · try transparent glass with white text."
                    }
                    Text(suggestion,style=MaterialTheme.typography.bodySmall)
                }
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).then(if(backdrop!=null)Modifier.clipToBounds() else Modifier),contentAlignment=Alignment.Center){
                    backdrop?.let{Image(it.asImageBitmap(),"Wallpaper preview",Modifier.fillMaxSize(),contentScale=ContentScale.Crop)}
                    val w=minOf(maxWidth,maxHeight*ratio)*(if(backdrop!=null).88f else 1f)
                    val shift=(maxHeight-w/ratio)*(placement-.5f)
                    if(p.type=="Custom"){
                        val bitmap=remember(p,ratio,frameWidth,tick,animation,playback,animate,sky){
                            val px=minOf(840,(900*ratio).toInt())
                            CanvasArt.render(context,p,px,(px/ratio).toInt().coerceAtLeast(1),px.toFloat()/frameWidth,animationMs=if(animate)animation else 0L,playback=playback,sky=sky)
                        }
                        Image(bitmap.asImageBitmap(),"Interactive preview",contentScale=ContentScale.FillBounds,
                            modifier=Modifier.offset(x=(maxWidth-w)*(horizontal-.5f),y=shift).size(w,w/ratio).testTag("interactive_preview").drawWithContent{
                                drawContent()
                                hit?.let{l->if(flash.value>0f)drawRoundRect(
                                    color=androidx.compose.ui.graphics.Color.White.copy(alpha=flash.value),
                                    topLeft=p.layout.box(l,size.width,size.height).let{b->androidx.compose.ui.geometry.Offset(b.left,b.top)},
                                    size=p.layout.box(l,size.width,size.height).let{b->androidx.compose.ui.geometry.Size(b.width(),b.height())},
                                    cornerRadius=androidx.compose.ui.geometry.CornerRadius(10.dp.toPx()))}
                            }.pointerInput(p){
                            detectTapGestures { point->
                                val resolved=Expressions.resolve(context,p)
                                val width=size.width.toFloat()
                                val height=size.height.toFloat()
                                val density=width/frameWidth
                                val l=resolved.layers.lastOrNull{!it.hidden && (it.action!="None"||it.kind in listOf("Checklist","Switch")) &&
                                    hitBounds(resolved,it,width,height,density).contains(point.x,point.y)}
                                hit=l;if(l!=null)taps++
                                if(l==null)hint="No action at this position"
                                else if(l.kind=="Switch"||l.kind=="Checklist"){
                                    val count=UtilityElements.tasks(l.value).size
                                    val bounds=p.layout.box(l,width,height)
                                    val spots=ListArt.look(resolved,l)?.let{ListArt.spots(it,l.today().value,bounds.width(),bounds.height(),density)}
                                    val index=if(spots!=null)spots.firstOrNull{it.box.contains(point.x-bounds.left,point.y-bounds.top)}?.task?.index?:-1 else (((point.y-bounds.top)/bounds.height())*count).toInt().coerceIn(0,(count-1).coerceAtLeast(0))
                                    val action=if(l.kind=="Switch")"switch:"+l.id else "task:"+l.id+":"+index
                                    val next=WidgetInteraction.applyTap(draft,action)
                                    if(next!=null){draft=next;hint="Preview only · "+l.kind+" updated"}else hint="No active row"
                                }else if(HomePanels.enabled(p,l.action)){
                                    val next=((panels[l.action]?:0)+1)%HomePanels.count(l.action)
                                    panels=panels+(l.action to next)
                                    hint=l.action+" · "+(next+1)+" / "+HomePanels.count(l.action)
                                }else if(l.action=="Toggle details"){
                    expanded=!expanded
                    hint=if(expanded)"Expanded" else "Collapsed"
                }else hint="Tap action · "+l.action+when(l.action){
                                    "Open app"->" · "+l.app
                                    "Open settings"->" · "+l.option
                                    else->""
                                }
                            }
                        })
                    } else Preview(p,sizeName)
                }
                if(backdrop!=null)Row(verticalAlignment=Alignment.CenterVertically){
                    Text("X")
                    Slider(horizontal,{if(wide)wideX=it else coverX=it},modifier=Modifier.weight(1f).testTag("wallpaper_x"))
                    Text("Y")
                    Slider(placement,{if(wide)wideY=it else coverY=it},modifier=Modifier.weight(1f).testTag("wallpaper_position"))
                }
                Text(hint,fontSize=13.sp)
                Text("Preview changes are discarded when closed.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
            }
        }
    }
}

// Decode a preview-sized, transient copy. Never save a wallpaper URI in a design.
private fun previewPhoto(c:android.content.Context,uri:android.net.Uri):android.graphics.Bitmap?{
    require(uri.scheme=="content")
    val resolver=c.contentResolver
    if(android.os.Build.VERSION.SDK_INT>=28){
        val source=android.graphics.ImageDecoder.createSource(resolver,uri)
        return android.graphics.ImageDecoder.decodeBitmap(source){decoder,info,_->
            decoder.allocator=android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
            val longest=maxOf(info.size.width,info.size.height)
            if(longest>1440)decoder.setTargetSize(
                (info.size.width*1440L/longest).toInt().coerceAtLeast(1),
                (info.size.height*1440L/longest).toInt().coerceAtLeast(1))
        }
    }
    val opts=android.graphics.BitmapFactory.Options().apply{inJustDecodeBounds=true}
    resolver.openInputStream(uri)?.use{android.graphics.BitmapFactory.decodeStream(it,null,opts)}
    opts.inJustDecodeBounds=false
    opts.inSampleSize=1
    while(maxOf(opts.outWidth,opts.outHeight)/opts.inSampleSize>1440)opts.inSampleSize*=2
    return resolver.openInputStream(uri)?.use{android.graphics.BitmapFactory.decodeStream(it,null,opts)}
}

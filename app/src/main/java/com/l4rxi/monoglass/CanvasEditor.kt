package com.l4rxi.monoglass

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun CanvasEditor(p:Preset, previewSize:String, onChange:(Preset)->Unit) {
    val context=LocalContext.current;val store=remember{Store(context)}
    var selected by remember(p.id){mutableStateOf<String?>(null)}
    var adding by remember{mutableStateOf(false)}
    var choosingApp by remember{mutableStateOf(false)}
    var search by remember{mutableStateOf("")}
    var snap by remember{mutableStateOf(true)}
    var history by remember(p.id){mutableStateOf<List<List<CanvasLayer>>>(emptyList())}
    var redo by remember(p.id){mutableStateOf<List<List<CanvasLayer>>>(emptyList())}
    var photoTarget by remember{mutableStateOf<String?>(null)}
    val current by rememberUpdatedState(p)
    val changed by rememberUpdatedState(onChange)
    fun replace(layer:CanvasLayer){changed(current.copy(layers=current.layers.map{if(it.id==layer.id)layer.fitted()else it}))}
    fun checkpoint(){history=(history+listOf(current.layers)).takeLast(30);redo=emptyList()}
    fun edit(layer:CanvasLayer){checkpoint();replace(layer)}
    val photo=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null){val layer=current.layers.find{it.id==photoTarget};if(layer!=null)runCatching{store.copyPhoto(uri)}.onSuccess{edit(layer.copy(photo=it))}}}
    val active=p.layers.find{it.id==selected}
    var clock by remember{mutableIntStateOf(0)}
    LaunchedEffect(Unit){while(true){delay(1000);clock++}}
    val height=when(previewSize){"Small"->140;"Wide"->150;"Large"->300;else->220}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text("Canvas",fontSize=20.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
        TextButton(enabled=history.isNotEmpty(),onClick={redo=redo+listOf(current.layers);changed(current.copy(layers=history.last()));history=history.dropLast(1)}){Text("Undo")}
        TextButton(enabled=redo.isNotEmpty(),onClick={history=history+listOf(current.layers);changed(current.copy(layers=redo.last()));redo=redo.dropLast(1)}){Text("Redo")}
    }
    BoxWithConstraints(Modifier.fillMaxWidth(if(previewSize=="Small") .7f else 1f).height(height.dp).clipToBounds().background(Color(0xFF35353B)).border(1.dp,Color(0xFF777780))) {
        val cw=maxWidth;val ch=maxHeight;val d=LocalDensity.current
        val w=with(d){cw.toPx()};val h=with(d){ch.toPx()}
        val scale=minOf(d.density,800f/maxOf(w/d.density,h/d.density))
        val b=remember(p,clock,w,h){CanvasArt.render(context,p,(w*scale/d.density).roundToInt().coerceAtLeast(1),(h*scale/d.density).roundToInt().coerceAtLeast(1),scale)}
        Image(b.asImageBitmap(),"Widget preview",contentScale=ContentScale.FillBounds,modifier=Modifier.fillMaxSize())
        if(p.layers.isEmpty())Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text("Add a layer to start",color=Color.LightGray)}
        p.layers.filterNot{it.hidden}.forEach{l->
            val isSelected=selected==l.id
            Box(Modifier.offset(cw*l.x,ch*l.y).size(cw*l.width,ch*l.height)
                .then(if(isSelected)Modifier.border(1.dp,Color(0xFF80ADFF))else Modifier)
                .clickable{selected=l.id}
                .pointerInput(l.id,l.locked,w,h,snap){
                    var x=0f;var y=0f
                    detectDragGestures(onDragStart={selected=l.id;if(!l.locked){checkpoint();current.layers.find{it.id==l.id}?.let{x=it.x;y=it.y}}}){change,delta->
                        change.consume()
                        if(!l.locked){val layer=current.layers.find{it.id==l.id}?:return@detectDragGestures;x=(x+delta.x/w).coerceIn(0f,1f-layer.width);y=(y+delta.y/h).coerceIn(0f,1f-layer.height);val nx=if(snap)(x*50).roundToInt()/50f else x;val ny=if(snap)(y*50).roundToInt()/50f else y;replace(layer.copy(x=nx,y=ny))}
                    }
                }) {
                if(isSelected&&!l.locked)Box(Modifier.align(Alignment.BottomEnd).size(22.dp).background(Color(0xFF80ADFF).copy(alpha=.85f),RoundedCornerShape(4.dp)).pointerInput(l.id,w,h,snap){
                    var width=0f;var height=0f
                    detectDragGestures(onDragStart={checkpoint();current.layers.find{it.id==l.id}?.let{width=it.width;height=it.height}}){change,delta->change.consume();val layer=current.layers.find{it.id==l.id}?:return@detectDragGestures;width=(width+delta.x/w).coerceIn(.06f,1f-layer.x);height=(height+delta.y/h).coerceIn(.06f,1f-layer.y);replace(layer.copy(width=if(snap)(width*50).roundToInt()/50f else width,height=if(snap)(height*50).roundToInt()/50f else height))}
                })
            }
        }
    }
    Row(verticalAlignment=Alignment.CenterVertically){Text("Snap to grid",Modifier.weight(1f));Switch(snap,{snap=it})}
    Button(enabled=p.layers.size<24,onClick={adding=true},modifier=Modifier.fillMaxWidth()){Text("+ Add layer")}
    Text("Layers · top first",fontWeight=FontWeight.SemiBold)
    p.layers.asReversed().forEach{l->
        Row(Modifier.fillMaxWidth().background(if(selected==l.id)Color(0xFF303747)else Color(0xFF202024),RoundedCornerShape(10.dp)).clickable{selected=l.id}.padding(horizontal=12.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){Text(l.label,maxLines=1);Text(l.kind,fontSize=11.sp,color=Color.Gray)}
            TextButton(onClick={edit(l.copy(hidden=!l.hidden))}){Text(if(l.hidden)"Show" else "Hide")}
            TextButton(onClick={edit(l.copy(locked=!l.locked))}){Text(if(l.locked)"Unlock" else "Lock")}
        }
    }
    if(active!=null){
        Text("Layer properties",fontSize=20.sp,fontWeight=FontWeight.SemiBold)
        OutlinedTextField(active.label,{replace(active.copy(label=it.take(80)))},label={Text("Layer name")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            TextButton(onClick={checkpoint();val list=current.layers.toMutableList();val i=list.indexOfFirst{it.id==active.id};if(i>=0&&i<list.lastIndex){java.util.Collections.swap(list,i,i+1);changed(current.copy(layers=list))}}){Text("Forward")}
            TextButton(onClick={checkpoint();val list=current.layers.toMutableList();val i=list.indexOfFirst{it.id==active.id};if(i>0){java.util.Collections.swap(list,i,i-1);changed(current.copy(layers=list))}}){Text("Back")}
            TextButton(enabled=p.layers.size<24,onClick={checkpoint();val copy=active.copy(id=UUID.randomUUID().toString(),label=active.label.take(70)+" copy",x=active.x+.04f,y=active.y+.04f).fitted();changed(current.copy(layers=current.layers+copy));selected=copy.id}){Text("Copy")}
            TextButton(onClick={checkpoint();changed(current.copy(layers=current.layers.filterNot{it.id==active.id}));selected=null}){Text("Delete")}
        }
        if(active.kind=="Text")OutlinedTextField(active.value,{replace(active.copy(value=it.take(250)))},label={Text("Text")},modifier=Modifier.fillMaxWidth())
        if(active.kind=="Photo")OutlinedButton(onClick={photoTarget=active.id;photo.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text("Choose image")}
        if(active.kind in listOf("Track title","Artist","Album art","Progress","Play / pause","Previous","Next"))TextButton(onClick={context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Enable music access")}
        Text("Position and size")
        LayerSlider("X",(active.x*100).roundToInt(),0..100, !active.locked,{replace(active.copy(x=it/100f))},{checkpoint()})
        LayerSlider("Y",(active.y*100).roundToInt(),0..100,!active.locked,{replace(active.copy(y=it/100f))},{checkpoint()})
        LayerSlider("Width",(active.width*100).roundToInt(),6..100,!active.locked,{replace(active.copy(width=it/100f))},{checkpoint()})
        LayerSlider("Height",(active.height*100).roundToInt(),6..100,!active.locked,{replace(active.copy(height=it/100f))},{checkpoint()})
        LayerSlider("Opacity",active.opacity,0..100,true,{replace(active.copy(opacity=it))},{checkpoint()})
        LayerSlider("Text size",active.size,8..100,true,{replace(active.copy(size=it))},{checkpoint()})
        LayerSlider("Corners",active.radius,0..50,true,{replace(active.copy(radius=it))},{checkpoint()})
        var hex by remember(active.id,active.color){mutableStateOf(active.color)}
        OutlinedTextField(hex,{hex=it.take(7);if(hex.matches(Regex("#[0-9a-fA-F]{6}")))replace(active.copy(color=hex))},label={Text("Color · #RRGGBB")},singleLine=true,modifier=Modifier.fillMaxWidth())
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("#FFFFFF","#B0B0B0","#353539","#000000","#8BA9D5","#E4BAA0").forEach{c->Box(Modifier.size(34.dp).background(Color(android.graphics.Color.parseColor(c)),RoundedCornerShape(8.dp)).border(1.dp,Color.Gray,RoundedCornerShape(8.dp)).clickable{edit(active.copy(color=c))})}}
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Left","Center","Right").forEach{a->FilterChip(selected=active.align==a,onClick={edit(active.copy(align=a))},label={Text(a)})}}
        if(active.kind!="Clock"&&active.kind!="Date"){Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){listOf("Sans","Serif","Mono","Condensed").forEach{f->FilterChip(selected=active.font==f,onClick={edit(active.copy(font=f))},label={Text(f)})}};Row(verticalAlignment=Alignment.CenterVertically){Text("Bold",Modifier.weight(1f));Switch(active.bold,{edit(active.copy(bold=it))})}}
        Text("Tap action",fontWeight=FontWeight.Medium)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){CanvasLayer.actions.forEach{a->FilterChip(selected=active.action==a,onClick={edit(active.copy(action=a))},label={Text(a)})}}
        if(active.kind=="App shortcut"||active.action=="Open app")OutlinedButton(onClick={search="";choosingApp=true},modifier=Modifier.fillMaxWidth()){Text(if(active.app.isBlank())"Choose app" else active.app)}
        if(active.action=="Open URL")OutlinedTextField(active.url,{replace(active.copy(url=it.take(1000)))},label={Text("https:// URL")},singleLine=true,modifier=Modifier.fillMaxWidth())
    }
    if(adding)AlertDialog(onDismissRequest={adding=false},title={Text("Add element")},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())){CanvasLayer.kinds.forEach{k->TextButton(onClick={checkpoint();val l=CanvasLayer.create(k);changed(current.copy(layers=current.layers+l));selected=l.id;adding=false},modifier=Modifier.fillMaxWidth()){Text(k)}}}},confirmButton={TextButton(onClick={adding=false}){Text("Cancel")}})
    if(choosingApp&&active!=null){val apps=remember{val i=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);context.packageManager.queryIntentActivities(i,0).distinctBy{it.activityInfo.packageName}.sortedBy{it.loadLabel(context.packageManager).toString().lowercase()}};AlertDialog(onDismissRequest={choosingApp=false},title={Text("Choose app")},text={Column{OutlinedTextField(search,{search=it},singleLine=true,label={Text("Search")});Column(Modifier.heightIn(max=350.dp).verticalScroll(rememberScrollState())){apps.filter{it.loadLabel(context.packageManager).toString().contains(search,true)}.forEach{a->TextButton(onClick={edit(active.copy(app=a.activityInfo.packageName,action="Open app"));choosingApp=false}){Text(a.loadLabel(context.packageManager).toString())}}}}},confirmButton={TextButton(onClick={choosingApp=false}){Text("Cancel")}})}
}
@Composable private fun LayerSlider(label:String,value:Int,range:IntRange,enabled:Boolean,onChange:(Int)->Unit,onStart:()->Unit) {
    var editing by remember{mutableStateOf(false)}
    Column{Row(Modifier.fillMaxWidth()){Text(label,Modifier.weight(1f));Text(value.toString(),color=Color.Gray)};Slider(value=value.toFloat().coerceIn(range.first.toFloat(),range.last.toFloat()),onValueChange={if(!editing){onStart();editing=true};onChange(it.roundToInt())},onValueChangeFinished={editing=false},enabled=enabled,valueRange=range.first.toFloat()..range.last.toFloat())}
}

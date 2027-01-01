package com.l4rxi.monoglass

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import android.graphics.Bitmap
import android.view.View
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.roundToInt

@Composable internal fun FavoriteOrder(prefs: StudioPreferences) {
    if (prefs.favorites.size < 2) return
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick={ open=true }) { Text("Arrange favorites") }
    if (!open) return
    AlertDialog(onDismissRequest={open=false},title={Text("Drag to reorder")},text={
        LazyColumn(Modifier.heightIn(max=400.dp)) {
            itemsIndexed(prefs.favoriteOrder,key={ _,title -> title }) { index,title ->
                Row(Modifier.height(56.dp).fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("☰",Modifier.pointerInput(title) {
                        var offset=0f
                        detectDragGestures(onDragStart={offset=0f}) { change,delta ->
                            change.consume()
                            offset+=delta.y
                            val step=56.dp.toPx()
                            val moves=(offset/step).toInt()
                            if (moves!=0) {
                                prefs.moveFavorite(title,moves)
                                offset-=step*moves
                            }
                        }
                    }.padding(14.dp))
                    Text(title,Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                    TextButton(enabled=index>0,onClick={prefs.moveFavorite(title,-1)}) { Text("Up") }
                    TextButton(enabled=index<prefs.favoriteOrder.lastIndex,onClick={prefs.moveFavorite(title,1)}) { Text("Down") }
                }
            }
        }
    },confirmButton={ TextButton(onClick={open=false}) { Text("Done") } })
}

internal data class Placement(val id:String,val x:Int,val y:Int,val w:Int,val h:Int) {
    fun fits(columns:Int,others:List<Placement>) = x>=0 && y>=0 && x+w<=columns && y+h<=6 &&
        others.none { it.id!=id && x<it.x+it.w && it.x<x+w && y<it.y+it.h && it.y<y+h }
}

internal fun snapshot(context:Context,p:Preset,width:Int,height:Int): Bitmap {
    // Detached RemoteViews clocks never receive the launcher's window-attach event.
    if(p.type=="Custom"){
        val (w,h)=HomeSize.card(width,height)
        val design=StudioParts.forWidth(p,w)
        val scale=minOf(context.resources.displayMetrics.density,600f/maxOf(width,height))
        val card=CanvasArt.render(context,design,(w*scale).roundToInt(),(h*scale).roundToInt(),scale)
        if(w==width && h==height)return card
        val space=Bitmap.createBitmap((width*scale).roundToInt(),(height*scale).roundToInt(),Bitmap.Config.ARGB_8888)
        android.graphics.Canvas(space).drawBitmap(card,(space.width-card.width)/2f,(space.height-card.height)/2f,null)
        return space
    }
    val view=GlassWidget.views(context,-1,p,width,height,true).apply(context,android.widget.FrameLayout(context))
    if(p.type=="Clock"){
        val now=java.util.Date()
        view.findViewById<android.widget.TextView>(R.id.clock)?.text=android.text.format.DateFormat.getTimeFormat(context).format(now)
        view.findViewById<android.widget.TextView>(R.id.date)?.text=android.text.format.DateFormat.format("EEE, MMM d",now)
    }
    val density=context.resources.displayMetrics.density
    val w=(width*density).roundToInt()
    val h=(height*density).roundToInt()
    view.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),
        View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY))
    view.layout(0,0,w,h)
    val scale=minOf(1f,600f/maxOf(w,h))
    val result=Bitmap.createBitmap((w*scale).roundToInt(),(h*scale).roundToInt(),Bitmap.Config.ARGB_8888)
    val canvas=android.graphics.Canvas(result)
    canvas.scale(scale,scale)
    view.draw(canvas)
    return result
}

@Composable internal fun LauncherStudio(saved:List<Preset>) {
    val context=LocalContext.current
    val shelf=remember { context.getSharedPreferences("mockups",0) }
    var open by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()) { Text("Home screen mockup") }
    if (!open) return
    var manage by rememberSaveable { mutableStateOf(false) }
    var name by rememberSaveable { mutableStateOf("") }
    var restored by remember { mutableStateOf<List<Preset>>(emptyList()) }
    val available = (restored + saved).distinctBy { it.id }
    var columns by rememberSaveable { mutableIntStateOf(4) }
    val formats = listOf("Cover","Unfolded","Landscape","Tablet")
    var dual by rememberSaveable { mutableStateOf(false) }
    var format by rememberSaveable { mutableStateOf("Cover") }
    var selected by rememberSaveable { mutableStateOf(saved.lastOrNull()?.id.orEmpty()) }
    var width by rememberSaveable { mutableIntStateOf(2) }
    var height by rememberSaveable { mutableIntStateOf(2) }
    val data=rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val placed=remember(data.value) { data.value.map {
        val fields=it.split(",",limit=5)
        Placement(fields[4],fields[0].toInt(),fields[1].toInt(),fields[2].toInt(),fields[3].toInt())
    } }
    fun update(items:List<Placement>) {
        data.value=ArrayList(items.map { "${it.x},${it.y},${it.w},${it.h},${it.id}" })
    }
    fun choose(id:String) {
        selected=id
        placed.find { it.id==id }?.let { width=it.w; height=it.h }
    }
    var message by remember { mutableStateOf("") }
    var paper by rememberSaveable{mutableStateOf("Graphite")}
    var clearGlass by rememberSaveable{mutableStateOf(false)}
    var guides by rememberSaveable{mutableStateOf(true)}
    var minute by remember{mutableLongStateOf(System.currentTimeMillis()/60000)}
    val foreground=foregroundPreview()
    LaunchedEffect(foreground){
        while(foreground){
            minute=System.currentTimeMillis()/60000
            delay(60000-System.currentTimeMillis()%60000)
        }
    }
    var lockPair by rememberSaveable{mutableStateOf(false)}
    val scope=rememberCoroutineScope()
    val exportSetup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
        if(uri!=null){
            val items=available.filter{p->placed.any{it.id==p.id}}
            val ids=items.associate{it.id to it.id}
            val pack=items.map{p->StudioArchive.shareCopy(p).copy(kit=p.kit.copy(pages=p.kit.pages.filter{it in ids}),smart=p.smart.remap(ids))}
            val setup=SetupPack(columns,format,dual,paper,clearGlass,lockPair,placed)
            manage=false
            message="Saving setup…"
            scope.launch{
                message=if(runCatching{withContext(Dispatchers.IO){StudioArchive.write(context,uri,pack,previews=true,setup=setup)}}.isSuccess)
                    "Setup saved. Use Library → Import to restore." else "Could not save setup"
            }
        }
    }
    val (screenWidth,cellHeight) = when (format) {
        "Landscape" -> 800 to 60
        "Tablet" -> 900 to 180
        "Unfolded" -> 720 to 120
        else -> 360 to 120
    }
    if (manage) {
        AlertDialog(onDismissRequest={ manage=false },title={ Text("Saved mockups") },text={
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if(placed.isEmpty()){
                    Text("Start with a matching setup")
                    listOf("Atelier" to "Orbit","Ma" to "Silk","Type grid" to "Grid","Fold desk" to "Ridges").forEach{(group,style)->
                        TextButton({
                            val designs=StudioBundle.build(group,false).take(3)
                            restored=designs
                            columns=4
                            dual=group=="Fold desk"
                            format="Cover"
                            lockPair=false
                            clearGlass=false
                            paper=style
                            selected=designs.first().id
                            width=4; height=2
                            update(designs.mapIndexed{i,p->Placement(p.id,0,i*2,4,2)})
                            message="Save a snapshot or export to keep this setup."
                            manage=false
                        }){Text(group+" · "+style)}
                    }
                }
                OutlinedTextField(name,{name=it.take(48)},label={Text("New mockup name")},singleLine=true)
                TextButton(enabled=name.isNotBlank() && placed.isNotEmpty() && !shelf.contains(name.trim()),onClick={
                    val cards=available.filter { p -> placed.any { it.id==p.id } }
                    val json=JSONObject().put("columns",columns).put("format",format).put("dual",dual).put("paper",paper).put("transparent",clearGlass).put("lock",lockPair)
                        .put("positions",JSONArray(data.value)).put("designs",JSONArray(cards.map { it.json() }))
                    shelf.edit().putString(name.trim(),json.toString()).apply()
                    name=""
                    message="Mockup saved on this device"
                    manage=false
                }) { Text("Save snapshot") }
                Text("Export includes placed designs, their text and assets, layout, wallpaper and icons. Review personal content before sharing.")
                OutlinedButton(enabled=placed.isNotEmpty(),onClick={exportSetup.launch("MonoGlass-setup.zip")}){Text("Export setup ZIP")}
                shelf.all.keys.sorted().forEach { key ->
                    TextButton(onClick={
                        runCatching {
                            val json=JSONObject(shelf.getString(key,null)!!)
                            val cards=json.getJSONArray("designs")
                            val positions=json.getJSONArray("positions")
                            val items=List(cards.length()) { Preset.parse(cards.getJSONObject(it)) }
                            require(items.isNotEmpty())
                            val layout=ArrayList(List(positions.length()) { positions.getString(it) })
                            restored=items
                            columns=json.getInt("columns")
                            format=json.getString("format")
                            dual=json.optBoolean("dual")
                            paper=json.optString("paper","Graphite")
                            clearGlass=json.optBoolean("transparent")
                            lockPair=json.optBoolean("lock")
                            data.value=layout
                            selected=items.first().id
                            val parts=layout.first { it.substringAfterLast(",")==selected }.split(",")
                            width=parts[2].toInt()
                            height=parts[3].toInt()
                            message="Loaded $key"
                        }.onFailure { message="Could not load mockup" }
                        manage=false
                    }) { Text("Load · $key") }
                }
            }
        },confirmButton={TextButton(onClick={manage=false}) { Text("Close") }})
    }
    Dialog(onDismissRequest={open=false},properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.systemBarsPadding().padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("Home screen",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    TextButton(onClick={manage=true}) { Text("Save / load") }
                    TextButton(onClick={update(emptyList());restored=emptyList();selected=saved.lastOrNull()?.id.orEmpty();message=""}) { Text("Clear") }
                    TextButton(onClick={open=false}) { Text("Done") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    FilterChip(dual,{dual=!dual;lockPair=false},{Text("Dual screen")})
                    FilterChip(!dual,{ dual=false;lockPair=false;format=formats[(formats.indexOf(format)+1)%formats.size] },{Text("$format ▾")})
                    for (n in 4..6) FilterChip(columns==n,{
                        if (placed.all { it.x+it.w<=n }) { columns=n; width=minOf(width,n); message="" }
                        else message="Move widgets into the first $n columns first."
                    },{Text("$n × 6")})
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    FilterChip(lockPair,{lockPair=!lockPair;dual=false},{Text("Lock + home")})
                    FilterChip(clearGlass,{clearGlass=!clearGlass},{Text("Transparent preview")})
                    FilterChip(guides,{guides=!guides},{Text("Grid lines")})
                    StudioPaper.styles.forEach{style->FilterChip(paper==style,{paper=style},{Text(style)})}
                }
                val backdrop=remember(paper){StudioPaper.bitmap(paper,540,1080).asImageBitmap()}
                Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                for(panel in if(lockPair)listOf("Lock","Home") else if(dual)listOf("Cover","Unfolded") else listOf(format)){
                val screenWidth=if(lockPair)360 else if(dual)if(panel=="Cover")360 else 720 else screenWidth
                val cellHeight=if(lockPair)120 else if(dual)120 else cellHeight
                Column(Modifier.weight(1f)){
                if(dual || lockPair)Text(panel)
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center) {
                    val boardWidth=minOf(maxWidth,maxHeight*screenWidth/(cellHeight*6))
                    val cell=boardWidth/columns
                    val row=boardWidth*cellHeight/screenWidth
                    Box(Modifier.size(boardWidth,row*6).background(Color.DarkGray)) {
                        Image(backdrop,null,Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                        if(panel=="Lock"){
                            Column(Modifier.fillMaxSize().padding(top=row),horizontalAlignment=Alignment.CenterHorizontally){
                                Text(android.text.format.DateFormat.format("EEE, MMM d",System.currentTimeMillis()).toString(),color=Color.White)
                                Text(android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date()),style=MaterialTheme.typography.headlineSmall,color=Color.White)
                                val card=available.find{it.id==selected}
                                if(card!=null){
                                    val lockImage=remember(card,clearGlass,minute){runCatching{
                                        snapshot(context,if(clearGlass)QuickStyles.apply(card,"Transparent") else card,360,150)
                                    }.getOrNull()}
                                    if(lockImage!=null)Image(lockImage.asImageBitmap(),card.name,Modifier.fillMaxWidth().height(row))
                                }
                            }
                        }else{
                        for (y in 0..5) for (x in 0 until columns) {
                            Box(Modifier.offset(cell*x,row*y).size(cell,row).border(1.dp,if(guides)Color.White.copy(alpha=.14f) else Color.Transparent).clickable {
                                val item=Placement(selected,x,y,width,height)
                                if (selected.isNotBlank() && item.fits(columns,placed)) {
                                    update(placed.filterNot { it.id==selected }+item)
                                    message=""
                                } else message="Choose a free area that fits the widget."
                            })
                        }
                        placed.forEach { item ->
                            val preset=available.find { it.id==item.id } ?: return@forEach
                            val image=remember(preset,item.w,item.h,columns,screenWidth,cellHeight,clearGlass,minute) {
                                runCatching { snapshot(context,if(clearGlass)QuickStyles.apply(preset,"Transparent") else preset,screenWidth*item.w/columns,item.h*cellHeight) }.getOrNull()
                            }
                            Box(Modifier.offset(cell*item.x,row*item.y).size(cell*item.w,row*item.h)
                                .border(1.dp,if(!guides)Color.Transparent else if(item.id==selected) Color.White else Color.White.copy(alpha=.28f))
                                .clickable { choose(item.id) }.padding(2.dp)) {
                                if (image!=null) Image(image.asImageBitmap(),preset.name,Modifier.fillMaxSize())
                                else Text(preset.name)
                            }
                        }
                    }
                }
                } } } }
                Text(message.ifEmpty { if(available.isEmpty())"Open Save / load to try a matching setup." else "Select a widget and size, then tap a cell to place or move it." },style=MaterialTheme.typography.bodySmall)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    available.asReversed().forEach { p -> FilterChip(selected==p.id,{choose(p.id)},{Text(p.name.ifBlank{"Untitled"})}) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically) {
                    for ((w,h) in listOf(1 to 1,2 to 2,3 to 2,4 to 2,4 to 4,columns to 2).distinct()) {
                        FilterChip(width==w && height==h,{
                            width=w; height=h
                            val resized=placed.find { it.id==selected }?.copy(w=w,h=h)
                            if (resized!=null && resized.fits(columns,placed)) {
                                update(placed.filterNot { it.id==selected }+resized)
                                message=""
                            } else message="Tap a free cell to place this size."
                        },{Text("$w × $h")})
                    }
                    TextButton(onClick={update(placed.filterNot { it.id==selected });message=""}) { Text("Remove") }
                }
            }
        }
    }
}

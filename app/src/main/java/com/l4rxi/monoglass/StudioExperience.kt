package com.l4rxi.monoglass

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal class StudioPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("studio_experience", Context.MODE_PRIVATE)
    var accent by mutableStateOf(prefs.getString("accent", null) ?: "Theme")
        private set
    var favorites by mutableStateOf(prefs.getStringSet("favorites", null)?.toSet().orEmpty())
        private set
    var favoriteOrder by mutableStateOf(
        (prefs.getString("favoriteOrder","").orEmpty().lines().filter { it in favorites } + favorites.sorted()).distinct()
    )
        private set

    fun moveFavorite(title: String, steps: Int) {
        val items = favoriteOrder.toMutableList()
        val from = items.indexOf(title)
        if (from < 0) return
        val to = (from+steps).coerceIn(items.indices)
        items.add(to,items.removeAt(from))
        favoriteOrder = items
        prefs.edit().putString("favoriteOrder",items.joinToString("\n")).apply()
    }

    var recent by mutableStateOf((0..4).mapNotNull { prefs.getString("recent_$it", null) })
        private set

    fun choose(name: String) {
        accent = name
        prefs.edit().putString("accent", name).apply()
    }
    fun favorite(title: String) {
        favorites = if (title in favorites) favorites - title else favorites + title
        favoriteOrder = (favoriteOrder.filter { it in favorites } + favorites).distinct()
        prefs.edit().putStringSet("favorites", favorites)
            .putString("favoriteOrder",favoriteOrder.joinToString("\n")).apply()
    }
    fun record(id: String) {
        recent = (listOf(id) + recent.filterNot { it == id }).take(5)
        val editor = prefs.edit()
        recent.forEachIndexed { index, value -> editor.putString("recent_$index", value) }
        editor.apply()
    }
}

// Keep saved accent keys compatible with older installations.
private val accents=linkedMapOf(
    "Ice" to 0xFFFFFFFF, "Mint" to 0xFFE8E8E8, "Lilac" to 0xFFD8D8D8,
    "Rose" to 0xFFC8C8C8, "Amber" to 0xFFB8B8B8, "Coral" to 0xFFA8A8A8
)
internal fun studioColors(theme:String,accent:String):ColorScheme{
    val paper=when(theme){"Graphite"->Color(0xFF101010);"AMOLED"->Color.Black;else->Color(0xFF080808)}
    val surface=if(theme=="AMOLED")Color(0xFF101010) else Color(0xFF191919)
    val ink=Color(accents[accent]?:0xFFF4F4F4)
    val panel=Color(0xFF343434)
    val gray=Color(0xFFbebebe)
    return darkColorScheme(
        primary=ink,onPrimary=Color.Black,primaryContainer=panel,onPrimaryContainer=Color.White,
        secondary=gray,onSecondary=Color.Black,secondaryContainer=panel,onSecondaryContainer=ink,
        tertiary=ink,onTertiary=Color.Black,tertiaryContainer=panel,onTertiaryContainer=ink,
        background=paper,onBackground=Color.White,surface=surface,onSurface=Color.White,
        surfaceVariant=panel,onSurfaceVariant=gray,outline=Color(0xFF828282),outlineVariant=Color(0xFF383838),
        surfaceTint=ink,surfaceContainerLowest=Color.Black,surfaceContainerLow=Color(0xFF141414),
        surfaceContainer=surface,surfaceContainerHigh=Color(0xFF202020),surfaceContainerHighest=panel,
        surfaceDim=paper,surfaceBright=panel,inverseSurface=ink,inverseOnSurface=Color.Black,inversePrimary=Color.Black,
        error=Color.White,onError=Color.Black,errorContainer=panel,onErrorContainer=Color.White)
}

@Composable internal fun AccentChooser(preferences: StudioPreferences, theme: String) {
    val name = preferences.accent
    Text("Accent · "+if(name=="Theme")"Default" else "Gray "+(accents.keys.indexOf(name)+1), style = MaterialTheme.typography.titleMedium)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / 48.dp).toInt().coerceAtLeast(1)
        Column {
            (listOf("Theme") + accents.keys).chunked(columns).forEach { options ->
                Row {
                    options.forEach { option ->
                        val tint = studioColors(theme, option).primary
                        Box(Modifier.size(48.dp).testTag("accent_$option")
                            .selectable(selected = name == option, role = Role.RadioButton) { preferences.choose(option) }
                            .semantics { contentDescription = if(option=="Theme")"Default accent" else "Gray "+(accents.keys.indexOf(option)+1) }, contentAlignment = Alignment.Center) {
                            if (name == option) Box(Modifier.size(40.dp).border(2.dp, tint, CircleShape))
                            Box(Modifier.size(30.dp).background(tint, CircleShape))
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun TemplateTitle(title: String, prefs: StudioPreferences, category:String="") {
    val marked = title in prefs.favorites
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)){
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if(category.isNotBlank())Text(category,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
        }
        IconToggleButton(checked = marked, onCheckedChange = { prefs.favorite(title) },
            modifier = Modifier.testTag("favorite_$title").semantics {
                contentDescription = if (marked) "Remove $title from favorites" else "Add $title to favorites"
            }) {
            Text(if (marked) "♥" else "♡", fontSize = 23.sp,
                color = if (marked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary)
        }
    }
}

@Composable internal fun RecentDesigns(items: List<Preset>, open: (Preset) -> Unit) {
    if (items.isEmpty()) return
    Text("Recently edited", style = MaterialTheme.typography.titleMedium)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items.forEach { item ->
            OutlinedCard(onClick = { open(item) }, modifier = Modifier.width(156.dp).testTag("recent_"+item.id),
                shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(item.name.ifBlank { "Untitled" }, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                    Text(item.type, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
}

@Composable internal fun DraftsPanel(drafts: List<WidgetDraft>, resume: (Preset) -> Unit, discard: (String) -> Unit) {
    if (drafts.isEmpty()) return
    Text("Drafts", style = MaterialTheme.typography.titleMedium)
    LazyRow(Modifier.fillMaxWidth().testTag("drafts"), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        items(drafts, key = { it.preset.id }) { draft ->
            val preset = draft.preset
            OutlinedCard(Modifier.width(228.dp)) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(preset.name.ifBlank { "Untitled" }, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleSmall)
                    Text(preset.type, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                    Row {
                        TextButton(onClick = { resume(preset) }, modifier = Modifier.testTag("resume_draft_" + preset.id)) {
                            Text("Resume")
                        }
                        TextButton(onClick = { discard(preset.id) }, modifier = Modifier.testTag("discard_draft_" + preset.id)) {
                            Text("Discard draft")
                        }
                    }
                }
            }
        }
    }
}

// Retain the active editor across a display handoff without putting 40 snapshots in the saved-state Bundle.
internal class EditorSession : androidx.lifecycle.ViewModel() {
    // A window change can arrive between an edit and Android's next saved-state snapshot.
    // Prefer the same live state while this activity's ViewModel survives.
    private var current: MutableState<Preset>? = null
    fun draft(initial: () -> Preset): MutableState<Preset> =
        current ?: mutableStateOf(initial()).also { current = it }

    private var history: StudioHistory? = null
    fun historyFor(draft: Preset, editing: Boolean, context: Context?): StudioHistory {
        if (!editing) {
            history = null
            return StudioHistory(draft)
        }
        return history?.takeIf { it.original.id == draft.id }
            ?: StudioHistory(draft).also { if (context != null) it.restore(context,draft); history = it }
    }
}

@Composable internal fun liveCanvasImage(p: Preset, size: String, revision: Int = 0,spectrum:Spectrum?=null): android.graphics.Bitmap {
    val context = LocalContext.current
    val foreground = foregroundPreview()
    val live = p.smart.mode in listOf("Saved styles","Wallpaper","Dawn / dusk","Daily light") || p.layers.any { !it.hidden && (it.kind=="HA control" || Expressions.active(it) || it.accent || it.kind in listOf(
        "Clock","Date","Analog clock","Calendar","Countdown","Battery","Ring","Track title","Artist",
        "Album art","Progress","Play / pause","System info","Weather","Slideshow","World clock",
        "Agenda","Screen time","Network","Music bars")) }
    var tick by remember { mutableIntStateOf(0) }
    val playback=rememberPlayback(p,foreground)
    val weather=remember(p,revision,foreground,tick/150){
        if(p.layers.any{it.kind=="Weather" && !it.hidden})Weather.conditionFor(context,p) else null
    }
    val motion=motionAllowed() && (spectrum?.active==true || p.animatedNow(playback) || weather in Atmosphere.conditions)
    val interval=if(motion)160L else if(WidgetHealth.media(p)||WidgetHealth.musicExpression(p))2000L else 15000L
    LaunchedEffect(foreground, live,interval) {
        if (foreground && (live || motion)) while (true) {
            kotlinx.coroutines.delay(interval)
            tick++
        }
    }
    val display=remember(p,if(motion)tick/100 else tick,foreground){if(p.smart.mode in listOf("Dawn / dusk","Saved styles","Wallpaper","Daily light"))SmartRules.effective(context,p) else p}
    return remember(display, size, revision, foreground, tick, playback,motion,weather) {
        val (model,width,height)=previewFrame(display,size)
        CanvasArt.render(context,model,width,height,width/370f,sky=weather,playback=playback,spectrum=if(motion)spectrum?.read() else null,animationMs=if(motion)android.os.SystemClock.elapsedRealtime() else 0L)
    }
}

internal fun previewFrame(p:Preset,size:String):Triple<Preset,Int,Int>{
    val ratio = when (size) {
        "Wide" -> 2.2f
        "Small", "Large" -> 1f
        "Custom" -> p.canvasWidth.toFloat() / p.canvasHeight.coerceAtLeast(1)
        else -> 1.5f
    }.coerceIn(.25f, 6f)
    val width = minOf(480, (700 * ratio).toInt())
    val dp=when(size){
        "Wide"->maxOf(440,p.wideAt)
        "Custom"->p.canvasWidth
        else->if(p.wideAt>0)minOf(300,p.wideAt-1)else 300
    }
    return Triple(StudioParts.forSize(p,dp,(dp/ratio).toInt()),width,(width/ratio).toInt().coerceIn(80,700))
}

// Keep the latest edits across sessions. Group continuous slider movements and typing into a single edit.
internal class StudioHistory(val original: Preset) {
    val canvas=CanvasTimeline()
    private val past = mutableStateListOf<Preset>()
    private val future = mutableStateListOf<Preset>()
    private var lastKey = ""
    private var lastTime = 0L
    val canUndo get() = past.isNotEmpty()
    val canRedo get() = future.isNotEmpty()
    fun record(before: Preset, after: Preset, key: String) {
        if (before == after) return
        if(key!="canvas")canvas.clear()
        val now = SystemClock.elapsedRealtime()
        if (key.isEmpty() || key != lastKey || now - lastTime > 550 || past.isEmpty()) {
            if (past.size >= 40) past.removeAt(0)
            past.add(before)
        }
        future.clear()
        lastKey = key
        lastTime = now
    }
    fun persist(context: Context, current: Preset) {
        fun encode(entries: List<Pair<Preset,Boolean>>) = JSONArray(entries.takeLast(12).map { (preset, wide) ->
            preset.json().put("historyWide", wide)
        })
        val state = JSONObject().put("current", current.json())
            .put("past", encode(past.map { it to false }))
            .put("future", encode(future.map { it to false }))
            .put("canvasPast", encode(canvas.past)).put("canvasFuture", encode(canvas.future))
        context.getSharedPreferences("undo_history",0).edit().putString(current.id,state.toString()).apply()
    }

    fun restore(context: Context, current: Preset) {
        val raw = context.getSharedPreferences("undo_history",0).getString(current.id,null) ?: return
        runCatching {
            val state = JSONObject(raw)
            if (Preset.parse(state.getJSONObject("current")) != Preset.parse(current.json())) return
            fun decode(key: String): List<Pair<Preset,Boolean>> {
                val entries = state.getJSONArray(key)
                return List(entries.length()) { index ->
                    val item = entries.getJSONObject(index)
                    Preset.parse(item).also { require(it.id == current.id) } to item.optBoolean("historyWide")
                }
            }
            val previous = decode("past")
            val next = decode("future")
            val canvasPrevious = decode("canvasPast")
            val canvasNext = decode("canvasFuture")
            past.addAll(previous.map { it.first })
            future.addAll(next.map { it.first })
            canvas.past = canvasPrevious
            canvas.future = canvasNext
        }
    }

    fun undo(current: Preset): Preset {
        if (!canUndo) return current
        lastKey = ""
        canvas.clear()
        future.add(current)
        return past.removeAt(past.lastIndex)
    }
    fun redo(current: Preset): Preset {
        if (!canRedo) return current
        lastKey = ""
        canvas.clear()
        past.add(current)
        return future.removeAt(future.lastIndex)
    }
}

@Composable internal fun EditTools(history: StudioHistory, current: Preset, apply: (Preset) -> Unit, compare: () -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { apply(history.undo(current)) }, enabled = history.canUndo, modifier = Modifier.testTag("edit_undo")) { Text("↶ Undo") }
        TextButton(onClick = { apply(history.redo(current)) }, enabled = history.canRedo, modifier = Modifier.testTag("edit_redo")) { Text("↷ Redo") }
        TextButton(onClick = compare, modifier = Modifier.testTag("edit_compare")) { Text("Compare") }
    }
}

@Composable internal fun CompareDesigns(before: Preset, after: Preset, size: String, close: () -> Unit) {
    AlertDialog(modifier = Modifier.testTag("compare_dialog"), onDismissRequest = close, title = { Text("Compare changes") }, text = {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if(before.type=="Custom" && after.type=="Custom"){
                var cut by androidx.compose.runtime.saveable.rememberSaveable{mutableFloatStateOf(.5f)}
                val left=liveCanvasImage(before,size)
                val right=liveCanvasImage(after,size)
                Text("Before · "+before.name,Modifier.testTag("compare_Before"))
                Box(Modifier.fillMaxWidth().aspectRatio(right.width.toFloat()/right.height).background(Color(0xFF282828))){
                    Image(left.asImageBitmap(),"Before",Modifier.fillMaxSize().drawWithContent{
                        clipRect(right=this.size.width*cut){this@drawWithContent.drawContent()}
                    })
                    Image(right.asImageBitmap(),"After",Modifier.fillMaxSize().drawWithContent{
                        val x=this.size.width*cut
                        clipRect(left=x){this@drawWithContent.drawContent()}
                        drawLine(Color.White,androidx.compose.ui.geometry.Offset(x,0f),androidx.compose.ui.geometry.Offset(x,this.size.height),2.dp.toPx())
                    })
                }
                Slider(value=cut,onValueChange={cut=it},modifier=Modifier.testTag("compare_split"))
                Text("After · "+after.name,Modifier.testTag("compare_After"))
            }else listOf("Before" to before, "After" to after).forEach { (label, preset) ->
                Text(label + " · " + preset.name, modifier = Modifier.testTag("compare_" + label), style = MaterialTheme.typography.titleSmall)
                if (preset.type == "Custom") {
                    val image = liveCanvasImage(preset, size)
                    Image(image.asImageBitmap(), label, Modifier.fillMaxWidth().heightIn(max = 260.dp)
                        .background(Color(0xFF2a2a2a), RoundedCornerShape(18.dp)).padding(12.dp))
                } else Preview(preset, size)
            }
        }
    }, confirmButton = { TextButton(onClick = close) { Text("Done") } })
}

class CanvasTimeline {
    var past by mutableStateOf<List<Pair<Preset,Boolean>>>(emptyList())
    var future by mutableStateOf<List<Pair<Preset,Boolean>>>(emptyList())
    fun clear(){past=emptyList();future=emptyList()}
    fun mark(snapshot:Pair<Preset,Boolean>){
        if(past.lastOrNull()!=snapshot)past=(past+snapshot).takeLast(40)
        future=emptyList()
    }
}

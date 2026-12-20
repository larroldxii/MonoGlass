package com.l4rxi.monoglass

import android.content.Context
import android.os.SystemClock
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
    var recent by mutableStateOf((0..4).mapNotNull { prefs.getString("recent_$it", null) })
        private set

    fun choose(name: String) {
        accent = name
        prefs.edit().putString("accent", name).apply()
    }
    fun favorite(title: String) {
        favorites = if (title in favorites) favorites - title else favorites + title
        prefs.edit().putStringSet("favorites", favorites).apply()
    }
    fun record(id: String) {
        recent = (listOf(id) + recent.filterNot { it == id }).take(5)
        val editor = prefs.edit()
        recent.forEachIndexed { index, value -> editor.putString("recent_$index", value) }
        editor.apply()
    }
}

private val accents = linkedMapOf(
    "Ice" to (0xFF9ACBFF to 0xFF175993),
    "Mint" to (0xFF81DCC1 to 0xFF006B53),
    "Lilac" to (0xFFC5AEFF to 0xFF6342A1),
    "Rose" to (0xFFFFB1C9 to 0xFF963458),
    "Amber" to (0xFFFFCA7B to 0xFF865000),
    "Coral" to (0xFFFFAB92 to 0xFFA03D23)
)

internal fun studioColors(theme: String, accent: String): ColorScheme {
    val base = StudioThemes.scheme(theme)
    val light = theme == "Light"
    val color = accents[accent]?.let { Color(if (light) it.second else it.first) } ?: base.primary
    val panel = androidx.compose.ui.graphics.lerp(base.surface, color, if (light) .12f else .18f)
    return base.copy(primary = color, onPrimary = if (light) Color.White else Color(0xFF111114),
        primaryContainer = panel, onPrimaryContainer = color,
        secondaryContainer = panel, onSecondaryContainer = color,
        onSurfaceVariant = base.secondary, surfaceTint = color)
}

@Composable internal fun AccentChooser(preferences: StudioPreferences, theme: String) {
    val name = preferences.accent
    Text("Accent · $name", style = MaterialTheme.typography.titleMedium)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = (maxWidth / 48.dp).toInt().coerceAtLeast(1)
        Column {
            (listOf("Theme") + accents.keys).chunked(columns).forEach { options ->
                Row {
                    options.forEach { option ->
                        val tint = studioColors(theme, option).primary
                        Box(Modifier.size(48.dp).testTag("accent_$option")
                            .selectable(selected = name == option, role = Role.RadioButton) { preferences.choose(option) }
                            .semantics { contentDescription = "$option accent" }, contentAlignment = Alignment.Center) {
                            if (name == option) Box(Modifier.size(40.dp).border(2.dp, tint, CircleShape))
                            Box(Modifier.size(30.dp).background(tint, CircleShape))
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun TemplateTitle(title: String, prefs: StudioPreferences) {
    val marked = title in prefs.favorites
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
        IconToggleButton(checked = marked, onCheckedChange = { prefs.favorite(title) },
            modifier = Modifier.testTag("favorite_$title").semantics {
                contentDescription = if (marked) "Remove $title from favorites" else "Add $title to favorites"
            }) {
            Text(if (marked) "★" else "☆", fontSize = 23.sp,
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

// Retain the active editor across a display handoff without putting 40 snapshots in the saved-state Bundle.
internal class EditorSession : androidx.lifecycle.ViewModel() {
    // A window change can arrive between an edit and Android's next saved-state snapshot.
    // Prefer the same live state while this activity's ViewModel survives.
    private var current: MutableState<Preset>? = null
    fun draft(initial: () -> Preset): MutableState<Preset> =
        current ?: mutableStateOf(initial()).also { current = it }

    private var history: StudioHistory? = null
    fun historyFor(draft: Preset, editing: Boolean): StudioHistory {
        if (!editing) {
            history = null
            return StudioHistory(draft)
        }
        return history?.takeIf { it.original.id == draft.id }
            ?: StudioHistory(draft).also { history = it }
    }
}

@Composable internal fun liveCanvasImage(p: Preset, size: String, revision: Int = 0): android.graphics.Bitmap {
    val context = LocalContext.current
    val foreground = foregroundPreview()
    val live = p.layers.any { !it.hidden && (it.kind=="HA control" || Expressions.active(it) || it.accent || it.kind in listOf(
        "Clock","Date","Analog clock","Calendar","Countdown","Battery","Ring","Track title","Artist",
        "Album art","Progress","Play / pause","System info","Weather","Slideshow","World clock",
        "Agenda","Screen time","Network","Music bars")) }
    var tick by remember { mutableIntStateOf(0) }
    val interval=if(WidgetHealth.media(p)||WidgetHealth.musicExpression(p))2000L else 15000L
    LaunchedEffect(foreground, live,interval) {
        if (foreground && live) while (true) {
            kotlinx.coroutines.delay(interval)
            tick++
        }
    }
    return remember(p, size, revision, foreground, tick) {
        val ratio = when (size) {
            "Wide" -> 2.2f
            "Small", "Large" -> 1f
            "Custom" -> p.canvasWidth.toFloat() / p.canvasHeight.coerceAtLeast(1)
            else -> 1.5f
        }.coerceIn(.25f, 6f)
        val width = minOf(480, (700 * ratio).toInt())
        CanvasArt.render(context, StudioParts.forWidth(p,when(size){"Wide"->maxOf(440,p.wideAt);"Custom"->p.canvasWidth;else->if(p.wideAt>0)minOf(300,p.wideAt-1)else 300}), width, (width / ratio).toInt().coerceIn(80,700), width / 370f)
    }
}

// Keep history in memory. Group continuous slider movements and typing into a single edit.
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
            listOf("Before" to before, "After" to after).forEach { (label, preset) ->
                Text(label + " · " + preset.name, modifier = Modifier.testTag("compare_" + label), style = MaterialTheme.typography.titleSmall)
                if (preset.type == "Custom") {
                    val image = liveCanvasImage(preset, size)
                    Image(image.asImageBitmap(), label, Modifier.fillMaxWidth().heightIn(max = 260.dp)
                        .background(Color(0xFF29292E), RoundedCornerShape(18.dp)).padding(12.dp))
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

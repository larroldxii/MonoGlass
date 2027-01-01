package com.l4rxi.monoglass

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable internal fun FoldPreviewButton(source: Preset, details: Boolean, change:(Preset)->Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }) { Text("Compare layouts") }
    if (!open) return
    AlertDialog(onDismissRequest = { open = false }, title = { Text("Fold layouts") }, text = {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())){
        val fit=source.kit.home.landscape
        FilterChip(fit,{change(source.copy(kit=source.kit.copy(home=source.kit.home.copy(landscape=!fit))))},
            {Text("Fit short landscape widgets")},modifier=Modifier.testTag("landscape_fit"))
        if(fit)Text("Wide layout and tighter padding from 240 dp when width is at least 1.85× height.")
        val strip=source.kit.home.strip
        FilterChip(strip,{change(source.copy(kit=source.kit.copy(home=source.kit.home.copy(strip=!strip))))},
            {Text("One-row layout")},modifier=Modifier.testTag("strip_fit"))
        if(strip)Text("Rearranges the widget when it is one row tall. Your positions for other sizes stay as they are.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            for (wide in listOf(false,true)) {
                val label = if (wide) "Unfolded" else "Cover"
                val layout = if(wide && fit)StudioParts.forSize(source,300,135,details) else StudioParts.forWidth(source,if (wide) source.wideAt else source.wideAt - 1,details)
                Column(Modifier.weight(1f)) {
                    Text(label)
                    if(wide){
                        Text("Unfolded finish")
                        Options(listOf("Shared")+QuickStyles.presets,source.kit.home.wideStyle.ifBlank{"Shared"}){style->
                            change(source.copy(kit=source.kit.copy(home=source.kit.home.copy(
                                wideStyle=if(style=="Shared")"" else style))))
                        }
                    }else Text("Main finish")
                    val image = liveCanvasImage(layout.copy(wideAt=0,layers=layout.layers.map { it.copy(showWhen="Always") }),
                        if (wide) "Wide" else "Large")
                    Image(image.asImageBitmap(), "$label preview", Modifier.fillMaxWidth())
                    val layers=layout.layers.filterNot{it.hidden||it.locked}
                    var id by rememberSaveable{mutableStateOf("")}
                    val selected=layers.find{it.id==id}?:layers.firstOrNull()
                    if(selected!=null){
                        Row(Modifier.horizontalScroll(rememberScrollState())){
                            layers.forEach { layer ->
                                FilterChip(layer.id==selected.id,{id=layer.id},{Text(layer.label)})
                            }
                        }
                        fun move(dx:Float,dy:Float){
                            val base=StudioParts.freezePositions(source)
                            val view=if(wide)StudioParts.swap(base) else base
                            val next=view.copy(layers=view.layers.map {
                                if(it.id==selected.id)it.copy(x=it.x+dx,y=it.y+dy).fitted() else it
                            })
                            change(if(wide)StudioParts.swap(next) else next)
                        }
                        Row {
                            TextButton({move(-.01f,0f)},Modifier.weight(1f)){Text("←")}
                            TextButton({move(.01f,0f)},Modifier.weight(1f)){Text("→")}
                        }
                        Row {
                            TextButton({move(0f,-.01f)},Modifier.weight(1f)){Text("↑")}
                            TextButton({move(0f,.01f)},Modifier.weight(1f)){Text("↓")}
                        }
                    }
                }
            }
        }
        }
    }, confirmButton = { TextButton(onClick = { open = false }) { Text("Done") } })
}

// Nearly every design is a Custom one, so what it shows has to be searchable too.
private fun searchText(p: Preset) = listOf(p.name,p.folder.ifBlank { "Unfiled" },p.type) +
    p.layers.filterNot { it.hidden }.map { it.kind }.distinct() + listOfNotNull("Music".takeIf { WidgetHealth.media(p) })

internal fun libraryResults(saved: List<Preset>, folder: String?, query: String, sort: String): List<Preset> {
    val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    // Newest first. The other orders keep this one for equal entries.
    val matches = saved.filter { p ->
        (folder == null || p.folder == folder) && (words.isEmpty() || searchText(p).let { text ->
            words.all { word -> text.any { it.contains(word,true) } }
        })
    }.asReversed()
    return when (sort) {
        "Name" -> matches.sortedBy { it.name.lowercase() }
        "Type" -> matches.sortedBy { it.type }
        "Folder" -> matches.sortedWith(compareBy({ it.folder.isBlank() },{ it.folder.lowercase() },{ it.name.lowercase() }))
        else -> matches
    }
}

@Composable private fun Choice(label: String, checked: Boolean, change: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().toggleable(checked,role=Role.Checkbox,onValueChange=change)
        .heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically) {
        Checkbox(checked,null)
        Text(label,Modifier.padding(start=10.dp))
    }
}

@Composable internal fun ImportPreview(preview: StudioArchive.Preview, close: ()->Unit,
    install: (StudioArchive.Selection)->Unit) {
    val all = preview.entries.indices.toSet()
    var chosen by remember(preview) { mutableStateOf(all) }
    val hasSettings = preview.styleCount > 0 || preview.theme != null
    var settings by remember(preview) { mutableStateOf(hasSettings) }
    AlertDialog(onDismissRequest=close,title={ Text("Review import") },text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("${chosen.size} of ${all.size} selected · ${preview.files.size} assets in archive")
            TextButton(onClick={ chosen = if (chosen == all) emptySet() else all }) {
                Text(if (chosen == all) "Clear selection" else "Select all")
            }
            if(remember(preview){runCatching{org.json.JSONObject(preview.manifest).has("setup")}.getOrDefault(false)})Text("Select all designs to restore the home screen mockup in Library.")
            if (hasSettings) Choice("Theme and ${preview.styleCount} personal styles",settings) { settings = it }
            preview.entries.forEachIndexed { index,p ->
                val kind = if (index < preview.savedCount) p.type else "Draft"
                val files = StudioArchive.assets(p)
                val types = files.filter { it in preview.files }.groupingBy { it.substringAfterLast('.') }
                    .eachCount().map { (ext,count) -> "$count ${ext.uppercase()}" }
                val missing = files.count { it !in preview.files }
                val label = listOf(p.name.ifBlank { "Untitled" },kind) + types +
                    if (missing > 0) listOf("$missing missing") else emptyList()
                Choice(label.joinToString(" · "),index in chosen) {
                    chosen = if (it) chosen + index else chosen - index
                }
            }
            Text("Imports create copies. Include linked designs to keep their connections.")
        }
    }, confirmButton={
        TextButton(enabled=chosen.isNotEmpty() || settings,
            onClick={ install(StudioArchive.Selection(chosen,settings,preview.manifest)) }) { Text("Import selected") }
    },dismissButton={ TextButton(onClick=close) { Text("Cancel") } })
}

internal fun updateCopy(design: Preset, installed: Preset): Preset {
    require(design.id == installed.id)
    val merged = DesignSets.reconcile(design,design,installed)
    return merged.copy(
        title=if (installed.type=="Weather") installed.title else merged.title,
        subtitle=if (installed.type=="Weather") installed.subtitle else merged.subtitle,
        kit=installed.kit,smart=installed.smart,layout=installed.layout,
        wideLayout=installed.wideLayout,layers=merged.layers.map { layer ->
            val local = installed.layers.find { it.id == layer.id && it.kind == layer.kind }
            if (local == null) layer else layer.copy(action=local.action,url=local.url,app=local.app,
                latitude=local.latitude,longitude=local.longitude,
                value=if (layer.kind=="HA control") local.value else layer.value)
        })
}

@Composable internal fun UpdateCopies(context: Context, design: Preset, ids: List<Int>, done: (String)->Unit) {
    var open by remember { mutableStateOf(false) }
    TextButton(onClick={ open=true }) { Text(if (ids.size==1) "Update home screen" else "Update home screen (${ids.size})") }
    if (!open) return
    var chosen by remember(ids) { mutableStateOf(ids.toSet()) }
    AlertDialog(onDismissRequest={open=false}, title={ Text("Apply ${design.name.ifBlank { "Untitled" }}?") }, text={
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Text("Replace layers and appearance. Matching layers keep checklist and switch state, tap actions and connections. Each copy keeps its layout settings, stack and rules.")
            ids.forEach { id ->
                Choice("Widget #$id",id in chosen) { chosen = if (it) chosen + id else chosen - id }
            }
        }
    }, confirmButton={
        TextButton(enabled=chosen.isNotEmpty(),onClick={
            val store = Store(context)
            val live = GlassWidget.ids(context).toSet()
            var updated = 0
            for (id in chosen) {
                val previous = store.widget(id) ?: continue
                if (id !in live || previous.id != design.id) continue
                val next = updateCopy(design,previous)
                store.bind(id,next)
                try {
                    GlassWidget.render(context,id)
                    InstalledWidgets.afterEdit(context,id,previous,next)
                    updated++
                } catch (error: Exception) {
                    store.bind(id,previous)
                    StudioDiagnostics.record(context,"Copy update failed",error)
                }
            }
            Weather.schedule(context)
            open=false
            done("Updated $updated of ${chosen.size} widgets")
        }) { Text("Apply to selected") }
    },dismissButton={TextButton(onClick={open=false}) { Text("Cancel") }})
}

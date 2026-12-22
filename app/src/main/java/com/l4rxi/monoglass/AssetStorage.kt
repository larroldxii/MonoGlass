package com.l4rxi.monoglass

import android.content.Context
import android.text.format.Formatter
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import java.io.File

private val assetName=Regex("[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}\\.(jpg|png|gif|font)")
private fun unusedAssets(c:Context,draft:Preset,files:List<File>):List<File> {
    val stores=listOf("monoglass","undo_history","mockups","local_history","quiet_style",
        "appearance_clipboard","personal_styles_v1","local_icon_library","layer_clipboard","named_versions","font_shelf")
    val used=mutableSetOf<String>()
    fun collect(value:String) { assetName.findAll(value).forEach { used.add(it.value) } }
    collect(draft.json().toString())
    stores.forEach { key -> c.getSharedPreferences(key,0).all.values.forEach { collect(it.toString()) } }
    return files.filterNot { it.name in used }
}

@Composable internal fun AssetStorage(draft:Preset) {
    val c=LocalContext.current
    var open by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    OutlinedButton(onClick={open=true}) { Text("Manage imported files") }
    if(result.isNotEmpty()) Text(result)
    if(!open)return
    val files=remember { c.filesDir.listFiles().orEmpty().filter { it.isFile && assetName.matches(it.name) } }
    val unused=remember(draft) { unusedAssets(c,draft,files) }
    fun size(items:List<File>)=Formatter.formatFileSize(c,items.sumOf { it.length() })
    AlertDialog(onDismissRequest={open=false},title={Text("Imported files")},text={Column {
        Text("${files.size} files · ${size(files)}")
        files.groupBy { it.extension }.forEach { (type,items) -> Text("${type.uppercase()} · ${items.size} · ${size(items)}") }
        Text("${unused.size} unused · ${size(unused)}")
        Text("Permanently remove unused copies from MonoGlass? Original files stay on your device.")
    }},confirmButton={TextButton(enabled=unused.isNotEmpty(),onClick={
        val removed=unusedAssets(c,draft,unused).count { it.delete() }
        result="Removed $removed unused files"
        open=false
    }) { Text("Remove unused") }},dismissButton={TextButton(onClick={open=false}) { Text("Close") }})
}

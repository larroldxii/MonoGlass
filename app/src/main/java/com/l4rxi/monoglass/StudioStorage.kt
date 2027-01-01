package com.l4rxi.monoglass

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.work.*
import java.util.concurrent.TimeUnit
import org.json.JSONObject

@Composable internal fun SaverOption(){
    val c=LocalContext.current
    val prefs=remember{c.getSharedPreferences("studio_power",0)}
    var saver by remember{mutableStateOf(manualSaver(c))}
    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
        Text("Battery saver · hourly refresh",Modifier.weight(1f))
        Switch(saver,{enabled->
            saver=enabled
            prefs.edit().putBoolean("save",enabled).apply()
            Weather.schedule(c)
            LiveMotion.refresh(c)
        })
    }
    Text("Slows playback updates and pauses automatic previews. Android Battery Saver also reduces motion automatically.",style=MaterialTheme.typography.bodySmall)
}

@Composable internal fun DailyBackupOption(){
    val c=LocalContext.current
    val prefs=remember{c.getSharedPreferences("studio_power",0)}
    var daily by remember{mutableStateOf(prefs.getBoolean("daily",false))}
    Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
        Text("Daily backup while charging",Modifier.weight(1f))
        Switch(daily,{enabled->
            val wm=WorkManager.getInstance(c)
            if(enabled)wm.enqueueUniquePeriodicWork("daily-studio-pack",ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<PackWorker>(24,TimeUnit.HOURS).setConstraints(
                    Constraints.Builder().setRequiresCharging(true).setRequiresStorageNotLow(true).build()).build())
            else wm.cancelUniqueWork("daily-studio-pack")
            prefs.edit().putBoolean("daily",enabled).apply()
            daily=enabled
        })
    }
    Text("Shares the two local backup slots with automatic saves. Uninstalling removes both. A backup folder keeps its own copies.",style=MaterialTheme.typography.bodySmall)
}

internal fun rememberFont(c:Context,uri:Uri,file:String){
    val label=runCatching{c.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{
        if(it.moveToFirst())it.getString(0).substringBeforeLast('.').take(48) else null
    }}.getOrNull()?:"Font "+file.take(5)
    c.getSharedPreferences("font_shelf",0).edit().putString(file,label).apply()
}

@Composable internal fun FontShelf(layer:CanvasLayer,apply:(String)->Unit){
    val c=LocalContext.current
    val prefs=remember{c.getSharedPreferences("font_shelf",0)}
    var refresh by remember{mutableIntStateOf(0)}
    val fonts=remember(layer.fontFile,refresh){prefs.all.toList().sortedBy{it.second.toString()}}
    if(fonts.isEmpty())return
    Text("My fonts")
    Row(Modifier.horizontalScroll(rememberScrollState())){
        fonts.forEach{(file,label)->
            FilterChip(layer.fontFile==file,{apply(file)},{Text(label.toString())})
        }
    }
    if(prefs.contains(layer.fontFile))TextButton({
        prefs.edit().remove(layer.fontFile).apply()
        refresh++
    }){Text("Remove from font shelf")}
}

@Composable internal fun NamedVersions(p:Preset,restore:(Preset)->Unit){
    val c=LocalContext.current
    val prefs=remember{c.getSharedPreferences("named_versions",0)}
    var name by remember{mutableStateOf("")}
    var remove by remember{mutableStateOf<String?>(null)}
    var revision by remember{mutableIntStateOf(0)}
    val prefix=p.id+"/"
    val keys=remember(prefix,revision){prefs.all.keys.filter{it.startsWith(prefix)}.sorted()}
    OutlinedTextField(name,{name=it.take(48)},singleLine=true,label={Text("Version name")})
    TextButton(enabled=name.isNotBlank() && prefix+name.trim() !in keys,onClick={
        prefs.edit().putString(prefix+name.trim(),p.json().toString()).apply()
        name=""
        revision++
    }){Text("Save named version")}
    keys.forEach{key->
        Row{
            TextButton({restore(Preset.parse(JSONObject(prefs.getString(key,null)!!)))},Modifier.weight(1f)){
                Text(key.removePrefix(prefix))
            }
            TextButton({
                if(remove==key){prefs.edit().remove(key).apply();remove=null;revision++}
                else remove=key
            }){Text(if(remove==key)"Confirm delete" else "Delete")}
        }
    }
}

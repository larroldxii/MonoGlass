package com.l4rxi.monoglass

import android.content.Context
import androidx.work.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.*
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

internal object Vault{
    fun folder(c:Context)=File(c.noBackupFilesDir,"widget_versions").apply{mkdirs()}
    fun archives(c:Context)=folder(c).listFiles().orEmpty().filter{it.extension=="zip"}.sortedByDescending{it.name}
    private fun prefs(c:Context)=c.getSharedPreferences("local_history",0)
    fun versions(c:Context):List<JSONObject>{
        val a=runCatching{JSONArray(prefs(c).getString("versions","[]"))}.getOrNull()?:return emptyList()
        return (0 until a.length()).mapNotNull{a.optJSONObject(it)}
    }
    fun changed(c:Context,old:Preset?=null){
        if(old!=null){
            val item=JSONObject().put("time",System.currentTimeMillis()).put("design",old.json())
            prefs(c).edit().putString("versions",JSONArray((listOf(item)+versions(c)).take(20)).toString()).apply()
        }
        runCatching{WorkManager.getInstance(c).enqueueUniqueWork("local-pack",ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<PackWorker>().setInitialDelay(30,TimeUnit.SECONDS).build())}
            .onFailure{StudioDiagnostics.record(c,"Local backup scheduling failed",it)}
    }
    @Synchronized fun backup(c:Context){
        val all=Store(c).presets()
        if(all.isEmpty() && Store(c).drafts().isEmpty() && c.getSharedPreferences("personal_styles_v1",0).all.isEmpty())return
        val tmp=File(folder(c),"pending.tmp")
        try{
            tmp.outputStream().use{StudioArchive.write(c,it,all,Store(c).theme())}
            check(tmp.renameTo(File(folder(c),System.currentTimeMillis().toString()+".zip")))
            archives(c).drop(2).forEach{it.delete()}
        }finally{tmp.delete()}
    }
}

class PackWorker(context:Context,params:WorkerParameters):Worker(context,params){
    override fun doWork():Result=runCatching{
        Vault.backup(applicationContext)
        FolderBackup.run(applicationContext)
        Result.success()
    }.getOrElse{
        StudioDiagnostics.record(applicationContext,"Automatic backup failed",it);Result.failure()
    }
}

@Composable internal fun RecoveryPanel(refresh:()->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var open by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth()){Text("Local backups and versions")}
    if(open)AlertDialog(onDismissRequest={open=false},title={Text("Restore as copies")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            Text("Two automatic packs and 20 previous saves are kept on this device. Uninstalling removes them. Choose a backup folder or export a ZIP for safekeeping.")
            Text(status)
            val date=java.text.DateFormat.getDateTimeInstance()
            val files=Vault.archives(c)
            if(files.isEmpty())Text("Automatic backup runs after a design or style is saved.")
            files.forEach{file->
                TextButton(enabled=!busy,onClick={
                    busy=true;status="Reading pack…"
                    scope.launch{
                        val result=runCatching{withContext(Dispatchers.IO){StudioArchive.read(c,android.net.Uri.fromFile(file))}}
                        result.onSuccess{val count=it.install(c);refresh();status="Restored "+it.presets.size+" copies and "+count+" new styles"}
                            .onFailure{status="Could not read this backup."}
                        busy=false
                    }
                }){Text("Pack · "+date.format(java.util.Date(file.lastModified())))}
            }
            HorizontalDivider()
            Vault.versions(c).forEach{item->
                val p=Preset.parse(item.getJSONObject("design"))
                TextButton(enabled=!busy,onClick={
                    Store(c).save(StudioParts.duplicate(p));refresh();status="Copy saved in Library"
                }){Text(p.name+" · "+date.format(java.util.Date(item.getLong("time"))))}
            }
        }
    },confirmButton={TextButton(onClick={open=false}){Text("Done")}})
}

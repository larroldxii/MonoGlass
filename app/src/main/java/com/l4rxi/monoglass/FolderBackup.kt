package com.l4rxi.monoglass

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Copies backups to a folder the person picks, so they outlive the app. One file a day, newest three kept. */
internal object FolderBackup {
    const val keep=3
    private const val access=Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private fun prefs(c:Context)=c.getSharedPreferences("folder_backup",0)
    fun folder(c:Context):Uri?=prefs(c).getString("tree",null)?.let(Uri::parse)
    fun failed(c:Context)=prefs(c).getBoolean("failed",false)
    fun last(c:Context)=prefs(c).getLong("last",0L)

    fun label(tree:Uri)=runCatching{DocumentsContract.getTreeDocumentId(tree).substringAfter(':').ifBlank{"Storage"}}.getOrDefault("Chosen folder")

    fun choose(c:Context,tree:Uri){
        c.contentResolver.takePersistableUriPermission(tree,access)
        val old=folder(c)
        if(old!=null && old!=tree)runCatching{c.contentResolver.releasePersistableUriPermission(old,access)}
        // Files left in an earlier folder stay there and are no longer managed.
        if(old!=tree)prefs(c).edit().clear().putString("tree",tree.toString()).apply()
    }
    fun stop(c:Context){
        folder(c)?.let{runCatching{c.contentResolver.releasePersistableUriPermission(it,access)}}
        prefs(c).edit().clear().apply()
    }

    /** Our own files as day to address, newest first. Nothing else in the folder is ever touched. */
    fun plan(files:List<Pair<String,String>>,day:String,written:String):Pair<List<Pair<String,String>>,List<String>>{
        val all=(listOf(day to written)+files.filter{it.first!=day}).sortedByDescending{it.first}
        return all.take(keep) to all.drop(keep).map{it.second}
    }
    private fun files(c:Context)=prefs(c).getString("files","").orEmpty().lines().filter{'|' in it}
        .map{it.substringBefore('|') to it.substringAfter('|')}

    @Synchronized fun run(c:Context):Boolean{
        val tree=folder(c)?:return true
        val store=Store(c)
        val designs=StudioArchive.all(c)
        if(designs.isEmpty() && store.drafts().isEmpty() && c.getSharedPreferences("personal_styles_v1",0).all.isEmpty())return true
        return runCatching{
            val resolver=c.contentResolver
            val day=LocalDate.now().toString()
            val parent=DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree))
            // Finish the new copy before today's earlier one goes, so a failed write never costs a good backup.
            val target=checkNotNull(DocumentsContract.createDocument(resolver,parent,"application/zip","MonoGlass backup $day.zip"))
            try{StudioArchive.write(c,target,designs,store.theme())}catch(e:Exception){
                runCatching{DocumentsContract.deleteDocument(resolver,target)}
                throw e
            }
            val earlier=files(c)
            val (kept,removed)=plan(earlier,day,target.toString())
            prefs(c).edit().putString("files",kept.joinToString("\n"){it.first+"|"+it.second})
                .putLong("last",System.currentTimeMillis()).putBoolean("failed",false).apply()
            (removed+earlier.filter{it.first==day}.map{it.second}).forEach{old->
                runCatching{DocumentsContract.deleteDocument(resolver,Uri.parse(old))}
            }
        }.onFailure{
            prefs(c).edit().putBoolean("failed",true).apply()
            StudioDiagnostics.record(c,"Folder backup failed",it)
        }.isSuccess
    }
}

@Composable internal fun FolderBackupPanel(){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    var folder by remember{mutableStateOf(FolderBackup.folder(c))}
    var busy by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    fun run(){
        busy=true
        status="Saving backup…"
        scope.launch{
            try{
                val ok=withContext(Dispatchers.IO){FolderBackup.run(c.applicationContext)}
                status=if(!ok)"Could not save there. Choose the folder again." else if(FolderBackup.last(c)==0L)"The first backup runs after you save a design." else "Backup saved"
            }catch(e:CancellationException){throw e}
            finally{busy=false}
        }
    }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()){tree->
        if(tree!=null)runCatching{FolderBackup.choose(c,tree)}.onSuccess{folder=tree;run()}
            .onFailure{status="Android did not allow that folder. Choose another one."}
    }
    Text("Backup folder",style=MaterialTheme.typography.titleMedium)
    val current=folder
    if(current==null)Text("Automatic backups are removed with the app. Pick a folder to also keep copies there.",style=MaterialTheme.typography.bodySmall)
    else{
        val last=FolderBackup.last(c)
        Text(FolderBackup.label(current)+if(last>0)" · Last saved "+java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(java.util.Date(last)) else "")
        if(status.isEmpty() && FolderBackup.failed(c))Text("The last backup could not be saved. Choose the folder again.",color=MaterialTheme.colorScheme.error)
        Text("Saves after changes and keeps the last ${FolderBackup.keep} days. To restore on a new phone, open Settings and import the newest file.",style=MaterialTheme.typography.bodySmall)
    }
    if(status.isNotEmpty())Text(status)
    Row(Modifier.fillMaxWidth()){
        TextButton(enabled=!busy,onClick={
            runCatching{pick.launch(null)}.onFailure{status="This phone has no folder picker."}
        },modifier=Modifier.testTag("backup_folder")){Text(if(current==null)"Choose folder" else "Change folder")}
        if(current!=null){
            TextButton(enabled=!busy,onClick={run()}){Text("Back up now")}
            TextButton(enabled=!busy,onClick={FolderBackup.stop(c);folder=null;status="Stopped. Existing files stay in the folder."}){Text("Stop")}
        }
    }
}

package com.l4rxi.monoglass

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import java.io.File

@Composable internal fun automaticUpdate(): String? {
    val context=LocalContext.current
    val settings=remember { context.getSharedPreferences("updates",0) }
    var release by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        if (!settings.getBoolean("auto",false)) return@LaunchedEffect
        val age=System.currentTimeMillis()-settings.getLong("last",0)
        if (age !in 0 until 86400000L) {
            val result=runCatching { AppUpdater.check() }.getOrNull()
            if (result!=null) settings.edit().putLong("last",System.currentTimeMillis())
                .putString("tag",result.tag).putLong("code",result.code).putString("notes",result.notes).apply()
        }
        val code=settings.getLong("code",0)
        if (code>AppUpdater.installedCode(context)) {
            release=settings.getString("tag",null)
        }
    }
    return release
}

@Composable fun UpdatePanel(){
    val c=LocalContext.current;val scope=rememberCoroutineScope()
    var release by remember{mutableStateOf<AppUpdater.Release?>(null)}
    var file by remember{mutableStateOf<File?>(null)}
    var busy by remember{mutableStateOf(false)}
    var progress by remember{mutableFloatStateOf(0f)}
    var downloading by remember{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    val installed=remember{AppUpdater.installedCode(c)}
    Card(Modifier.fillMaxWidth(),shape=androidx.compose.foundation.shape.RoundedCornerShape(20.dp)){
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("Software update",fontSize=20.sp,fontWeight=FontWeight.SemiBold)
            Text("Installed · "+AppUpdater.installedName(c),color=MaterialTheme.colorScheme.secondary)
            OutlinedButton(enabled=!busy,onClick={busy=true;release=null;file=null;status="Checking GitHub…";scope.launch{
                try{val r=AppUpdater.check();release=r;status=if(r.code>installed)"Update available" else "You're up to date"}
                catch(e:CancellationException){throw e}catch(e:Exception){status="Couldn't check for updates. "+(e.message?:"Check your connection.").take(160)}finally{busy=false}
            }},modifier=Modifier.fillMaxWidth()){Text("Check for updates")}
            if(busy){if(downloading)LinearProgressIndicator(progress={progress},modifier=Modifier.fillMaxWidth())else LinearProgressIndicator(Modifier.fillMaxWidth())}
            if(status.isNotBlank())Text(status,fontSize=13.sp)
            release?.takeIf{it.code>installed}?.let{r->
                Text("MonoGlass "+r.tag,fontWeight=FontWeight.SemiBold)
                Text("%.1f MB · official GitHub release".format(r.size/1048576.0),fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                if(r.notes.isNotBlank())Text(r.notes.take(1800),fontSize=12.sp)
                if(file==null)Button(enabled=!busy,onClick={busy=true;downloading=true;progress=0f;status="Downloading verified update…";scope.launch{
                    try{file=AppUpdater.download(c,r){progress=it};status="APK signature verified. Ready to install."}
                    catch(e:CancellationException){throw e}catch(e:Exception){status="Update not downloaded: "+(e.message?:"Verification failed").take(160)}finally{busy=false;downloading=false}
                }},modifier=Modifier.fillMaxWidth()){Text("Download update")}
                else Button(onClick={runCatching{AppUpdater.install(c,file!!,r)}.onSuccess{status=if(c.packageManager.canRequestPackageInstalls())"Confirm the update in Android's installer." else "Allow installs from MonoGlass, return here, then tap Install update again."}.onFailure{status="Cannot install: "+(it.message?:"Verification failed").take(160)}},modifier=Modifier.fillMaxWidth()){Text("Install update")}
            }
            val prefs=remember { c.getSharedPreferences("updates",0) }
            var enabled by remember { mutableStateOf(prefs.getBoolean("auto",false)) }
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                Text("Check GitHub on launch once a day",Modifier.weight(1f))
                Switch(enabled,{enabled=it;prefs.edit().putBoolean("auto",it).apply()})
            }
            ReleaseTools()
            if (release==null && prefs.getLong("code",0)>installed)
                Text(prefs.getString("notes","").orEmpty().take(1800))
            Text("Android asks before installing an update.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
        }
    }
}

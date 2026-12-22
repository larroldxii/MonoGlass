package com.l4rxi.monoglass

import android.Manifest
import android.app.*
import android.content.*
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.work.*
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.*

class ReleaseWorker(c:Context,params:WorkerParameters):CoroutineWorker(c,params){
    override suspend fun doWork():Result{
        val c=applicationContext
        val prefs=c.getSharedPreferences("updates",0)
        if(!prefs.getBoolean("alerts",false))return Result.success()
        val release=try{AppUpdater.check()}catch(e:CancellationException){throw e}catch(e:Exception){
            return if(runAttemptCount<2)Result.retry() else Result.failure()
        }
        if(!prefs.getBoolean("alerts",false) || release.code<=maxOf(AppUpdater.installedCode(c),prefs.getLong("announced",0)))return Result.success()
        val manager=c.getSystemService(NotificationManager::class.java)?:return Result.success()
        if(!manager.areNotificationsEnabled())return Result.success()
        manager.createNotificationChannel(NotificationChannel("releases","Software updates",NotificationManager.IMPORTANCE_DEFAULT))
        val open=PendingIntent.getActivity(c,501,Intent(c,StudioSettingsActivity::class.java),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val notification=Notification.Builder(c,"releases").setContentTitle("MonoGlass "+release.tag+" available")
            .setContentText("View release notes and download in Settings").setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setAutoCancel(true).setContentIntent(open).build()
        try{manager.notify(501,notification)}catch(_:SecurityException){return Result.success()}
        prefs.edit().putLong("announced",release.code).putLong("code",release.code)
            .putString("notes",release.notes).putString("tag",release.tag).apply()
        return Result.success()
    }
}

@Composable internal fun ReleaseTools(){
    val c=LocalContext.current
    val prefs=remember{c.getSharedPreferences("updates",0)}
    var enabled by remember{mutableStateOf(prefs.getBoolean("alerts",false))}
    var error by remember{mutableStateOf("")}
    fun schedule(on:Boolean){
        val wm=WorkManager.getInstance(c)
        prefs.edit().putBoolean("alerts",on).apply()
        enabled=on
        if(on)wm.enqueueUniquePeriodicWork("release-alerts",ExistingPeriodicWorkPolicy.UPDATE,
            PeriodicWorkRequestBuilder<ReleaseWorker>(24,TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build())
        else wm.cancelUniqueWork("release-alerts")
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){
        if(it)schedule(true) else error="Allow notifications in Android settings to receive alerts."
    }
    Row{
        Text("Daily GitHub update notifications",Modifier.weight(1f))
        Switch(enabled,{
            error=""
            if(it && Build.VERSION.SDK_INT>=33)permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else schedule(it)
        })
    }
    if(error.isNotBlank())Text(error)
    var history by remember{mutableStateOf(false)}
    TextButton({history=true}){Text("Release history")}
    if(history){
        var entries by remember{mutableStateOf<List<Pair<String,String>>?>(null)}
        LaunchedEffect(Unit){entries=runCatching{AppUpdater.history()}.getOrDefault(emptyList())}
        AlertDialog(onDismissRequest={history=false},title={Text("Recent releases")},text={
            Column(Modifier.verticalScroll(rememberScrollState())){
                if(entries==null)LinearProgressIndicator()
                if(entries?.isEmpty()==true)Text("Could not load releases. Check your connection and try again.")
                entries.orEmpty().forEach{(tag,body)->
                    var open by remember(tag){mutableStateOf(false)}
                    TextButton({open=!open}){Text(tag+if(open)"  −" else "  +")}
                    if(open)Text(body,style=MaterialTheme.typography.bodySmall)
                }
            }
        },confirmButton={TextButton({history=false}){Text("Done")}})
    }
}

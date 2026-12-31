package com.l4rxi.monoglass

import android.appwidget.AppWidgetManager
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.text.DateFormat
import java.util.Date

@Composable internal fun WidgetManager(onSaved:()->Unit){
    var open by rememberSaveable{mutableStateOf(false)}
    FilledTonalButton({open=true},Modifier.fillMaxWidth().testTag("widget_manager")){
        Text("Manage installed widgets")
    }
    if(!open)return
    val c=LocalContext.current
    val store=remember(c){Store(c)}
    val active=foregroundPreview()
    var revision by remember{mutableIntStateOf(0)}
    var notice by remember{mutableStateOf("")}
    val widgets=remember(active,revision){GlassWidget.ids(c).associateWith{store.widget(it)}}
    val quiet=remember(active,revision){QuietWidget.ids(c).size}
    Dialog({open=false},properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize()){
            Column(Modifier.systemBarsPadding().padding(horizontal=16.dp).testTag("installed_widgets")){
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text("Installed widgets",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge)
                    TextButton({open=false}){Text("Done")}
                }
                if(notice.isNotEmpty())Text(notice,color=MaterialTheme.colorScheme.primary)
                LazyColumn(verticalArrangement=Arrangement.spacedBy(14.dp),contentPadding=PaddingValues(vertical=12.dp)){
                    item{
                        Text(if(widgets.isEmpty())"No home widgets yet. Open a design in Gallery and add it to your home screen."
                        else "Edit a widget and turn on Live on home to try changes for two minutes. Sizes are estimates for your launcher grid.")
                    }
                    items(widgets.keys.toList(),key={it}){id->
                        key(revision,active){
                            InstalledCard(id,widgets[id],widgets){message,duplicated->
                                notice=message
                                revision++
                                if(duplicated)onSaved()
                            }
                        }
                    }
                    if(quiet>0)item{
                        Text("Quiet widgets · $quiet share one lock screen style",style=MaterialTheme.typography.titleMedium)
                        LockPreview(QuietWidget.saved(c),settings=true)
                    }
                }
            }
        }
    }
}

@Composable private fun InstalledCard(id:Int,p:Preset?,widgets:Map<Int,Preset?>,done:(String,Boolean)->Unit){
    val c=LocalContext.current
    var action by remember{mutableStateOf("")}
    val peers=remember{InstalledWidgets.peers(c,id)}
    val size=remember{
        val options=AppWidgetManager.getInstance(c).getAppWidgetOptions(id)
        val w=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val h=options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT)
        if(w>0 && h>0)"Minimum $w × $h dp" else "Launcher size unavailable"
    }
    Card(Modifier.fillMaxWidth().testTag("installed_$id")){
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text((p?.name?:"Unconfigured")+" · #$id",style=MaterialTheme.typography.titleMedium)
            if(p!=null){
                val current=remember{SmartRules.effective(c,StackEngine.resolve(c,id,p).design)}
                if(current.type=="Custom"){
                    val art=remember{runCatching{val (w,h)=HomeSize.box(current,if(HomeSize.placed(c,id)!=null)HomeSize.PLACED else "Wide",HomeSize.placed(c,id));val scale=480f/maxOf(w,h)
                        CanvasArt.render(c,StudioParts.forSize(current,w,h),(w*scale).toInt().coerceAtLeast(1),(h*scale).toInt().coerceAtLeast(1),scale,sample=true)}.getOrNull()}
                    if(art!=null)PreviewScene(Modifier.fillMaxWidth().height(116.dp)){
                        Image(art.asImageBitmap(),"Sample of "+current.name,Modifier.fillMaxSize().padding(8.dp))
                    }
                }
                Text(WidgetHealth.status(c,id,current,System.currentTimeMillis()),color=MaterialTheme.colorScheme.primary)
                Text(size+"\nSuggested grid · "+InstalledWidgets.recommendation(p),style=MaterialTheme.typography.bodySmall)
                if(current!=p)Text("Showing "+current.name+". Changes apply to the base design.")
                if(peers.isNotEmpty())Text("Linked to "+peers.joinToString{"#$it"})
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                Button({c.startActivity(Intent(c,WidgetEditorActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("editing",true))}){Text("Edit")}
                if(p!=null)TextButton({action="Replace"}){Text("Replace")}
                TextButton({action="Health"}){Text("Health")}
            }
            if(p!=null){
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    TextButton({
                        val copy=InstalledWidgets.duplicate(p)
                        Store(c).merge(listOf(copy))
                        Vault.changed(c)
                        done(copy.name+" saved to Library",true)
                    }){Text("Duplicate")}
                    TextButton({action="Link style"}){Text("Link style")}
                    TextButton({action="Restore"}){Text("Restore")}
                }
                if(peers.isNotEmpty())TextButton({InstalledWidgets.unlink(c,id);done("Unlinked #$id",false)}){Text("Unlink #$id")}
            }
        }
    }
    if(action=="Health")WidgetHealthDialog(id){action="";done("",false)}
    else if(action.isNotEmpty() && p!=null)ManagerChoice(action,id,p,widgets,{action=""}){
        action=""
        done(it,false)
    }
}

@Composable private fun ManagerChoice(action:String,id:Int,p:Preset,widgets:Map<Int,Preset?>,close:()->Unit,done:(String)->Unit){
    val c=LocalContext.current
    val linking=action=="Link style"
    val choices=remember{
        when(action){
            "Restore"->InstalledWidgets.history(c,id).map{
                it.preset to DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(it.time))
            }
            "Replace"->Store(c).presets().filter{it!=p}.map{it to it.type}
            else->emptyList()
        }
    }
    val targets=remember{widgets.filter{(other,value)->other!=id && value!=null && InstalledWidgets.peers(c,other).isEmpty()}}
    var selected by remember{mutableIntStateOf(-1)}
    var links by remember{mutableStateOf(emptySet<Int>())}
    AlertDialog(onDismissRequest=close,title={Text("$action · #$id")},text={
        Column(Modifier.verticalScroll(rememberScrollState())){
            if(linking){
                Text(if(targets.isEmpty())"Add another widget or unlink one first."
                    else "Apply this glass and color style now. Future style edits sync both ways. Each widget keeps its content, layout and actions.")
                targets.forEach{(other,value)->
                    FilterChip(other in links,{
                        links=if(other in links)links-other else links+other
                    },{Text(value!!.name+" · #$other")})
                }
            }else{
                Text(when{
                    choices.isNotEmpty()->"Keep this home screen position and disconnect any style link. You can restore the last five layouts."
                    action=="Restore"->"Previous layouts appear after you edit or replace this widget."
                    else->"Save another design to Library first."
                })
                choices.forEachIndexed{i,(design,caption)->
                    FilterChip(selected==i,{selected=i},{Text(design.name+" · "+caption)})
                }
            }
        }
    },confirmButton={
        Button({
            if(linking){
                val count=InstalledWidgets.link(c,id,links)
                done("Linked $count of "+links.size+" widgets to #$id")
            }else{
                val next=choices[selected].first
                done(if(InstalledWidgets.replace(c,id,p,next))"Applied "+next.name+" to #$id" else "Could not update #$id. Check Health.")
            }
        },enabled=if(linking)links.isNotEmpty() else selected>=0){Text(action)}
    },dismissButton={TextButton(close){Text("Cancel")}})
}

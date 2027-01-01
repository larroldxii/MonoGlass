package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.util.UUID

internal object DesignSets{
    fun copies(source:List<Preset>,folder:String,look:String,color:String):List<Preset>{
        val ids=source.associate{it.id to UUID.randomUUID().toString()}
        return source.map{p->
            val styled=QuickStyles.color(QuickStyles.apply(p,look),color)
            styled.copy(id=ids.getValue(p.id),folder=folder.trim().take(60),glowColor=color,
                kit=p.kit.copy(pages=p.kit.pages.mapNotNull{ids[it]}),smart=p.smart.remap(ids))
        }
    }
    // Keep interactions made since opening the editor unless that field was edited here.
    fun reconcile(before:Preset,draft:Preset,installed:Preset?):Preset{
        if(installed==null || installed.id!=before.id || draft.id!=before.id)return draft
        return draft.copy(layers=draft.layers.map{l->
            val original=before.layers.find{it.id==l.id && it.kind==l.kind}
            val now=installed.layers.find{it.id==l.id && it.kind==l.kind}
            if(l.kind in listOf("Checklist","Switch") && l.value==original?.value && now!=null)
                l.copy(value=now.value,habitDay=now.habitDay) else l
        })
    }
}

@Composable internal fun CollectionBuilder(saved:List<Preset>,done:(List<Preset>,String)->Unit){
    var open by rememberSaveable{mutableStateOf(false)}
    OutlinedButton(onClick={open=true},modifier=Modifier.fillMaxWidth().testTag("new_collection")){Text("Create themed collection")}
    if(!open)return
    var folder by rememberSaveable{mutableStateOf("")}
    var selected by rememberSaveable{mutableStateOf(arrayListOf<String>())}
    var look by rememberSaveable{mutableStateOf(QuickStyles.names.first())}
    var color by rememberSaveable{mutableStateOf("#FFFFFF")}
    var matched by rememberSaveable{mutableStateOf("")}
    var starter by rememberSaveable{mutableStateOf(saved.isEmpty())}
    val picked=saved.filter{it.id in selected}
    val taken=saved.any{it.folder.equals(folder.trim(),true)}
    AlertDialog(onDismissRequest={open=false},title={Text("New collection")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(6.dp)){
            OutlinedTextField(folder,{folder=it.take(60)},label={Text("New folder name")},singleLine=true)
            if(taken && folder.isNotBlank())Text("Choose a new folder name.")
            Text("Matching sets",style=MaterialTheme.typography.titleSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                HomeCollection.collections.keys.forEach{name->
                    FilterChip(matched==name,{matched=if(matched==name)"" else name},{Text(name)},Modifier.testTag("set_"+name))
                }
            }
            if(matched.isNotEmpty()){
                val context=LocalContext.current
                val style=HomeCollection.collections.getValue(matched)
                Text(style.finish+" · "+style.density+" · "+style.corner)
                val samples=remember(matched){HomeCollection.matching("",matched).map{model->
                    CanvasArt.render(context,StudioParts.forSize(model,440,200),440,200,1f,sample=true).asImageBitmap()
                }}
                samples.chunked(2).forEach{pair->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        pair.forEach{bitmap->
                            PreviewScene(Modifier.weight(1f).aspectRatio(2f)){
                                Image(bitmap,null,Modifier.fillMaxSize().padding(3.dp))
                            }
                        }
                    }
                }
                Text("Clock, weather, music and battery. Set the weather location after creating the set.")
            }else{
                FilterChip(starter,{starter=!starter},{Text("Home screen set · 5 widgets")},modifier=Modifier.testTag("home_set"))
                if(starter)Text("Clock, weather, music, battery and calendar. Set the weather location after creating the set.")
                else Text("Creates styled copies. Select linked pages and alternate designs to include them.")
                Options(QuickStyles.names,look){look=it}
                Options(BlackStyle.ink,color){color=it}
                if(!starter)saved.forEach{p->
                    val checked=p.id in selected
                    Row(Modifier.fillMaxWidth().clickable{
                        selected=ArrayList(if(checked)selected-p.id else selected+p.id)
                    },verticalAlignment=Alignment.CenterVertically){
                        Checkbox(checked,null)
                        Text(p.name+" · "+p.folder.ifBlank{"Unfiled"})
                    }
                }
            }
        }
    },confirmButton={TextButton(enabled=folder.isNotBlank()&&!taken&&(matched.isNotEmpty() || starter || picked.size in 1..250),onClick={
        val copies=when{
            matched.isNotEmpty()->HomeCollection.matching(folder.trim(),matched)
            starter->HomeCollection.create(folder.trim(),look,color)
            else->DesignSets.copies(picked,folder,look,color)
        }
        done(copies,folder.trim());open=false
    }){Text("Create · "+when{matched.isNotEmpty()->4;starter->5;else->picked.size})}},dismissButton={TextButton(onClick={open=false}){Text("Cancel")}})
}

/** Meant for a row that scrolls sideways, such as [EditTools]. Live preview runs only while this is on screen. */
@Composable internal fun RevisionTools(id:Int,original:Preset,draft:Preset,restore:(Preset)->Unit){
    val c=LocalContext.current
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    var live by rememberSaveable(id){mutableStateOf(false)}
    var versions by rememberSaveable(draft.id){mutableStateOf(false)}
    var failure by remember{mutableStateOf(false)}
    val installed=id>0 && remember(id){Store(c).widget(id)!=null}
    if(installed && live){
        DisposableEffect(id){
            onDispose{runCatching{if(id in GlassWidget.ids(c) && Store(c).widget(id)!=null)GlassWidget.render(c,id)}}
        }
        LaunchedEffect(id,draft){
            delay(400)
            runCatching{
                PreviewExpiry.schedule(c,id)
                GlassWidget.preview(c,id,draft)
            }.onFailure{failure=true;live=false}
            delay(120000)
            live=false
        }
    }
    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
        if(installed){
            FilterChip(selected=live,onClick={failure=false;live=!live},modifier=Modifier.testTag("home_preview"),
                label={Text(if(live)"Live · 2 min" else "Live on home")})
            if(failure)Text("Preview failed")
        }
        TextButton(onClick={versions=true},modifier=Modifier.testTag("versions")){Text("Versions")}
        TextButton(enabled=draft!=original || live,onClick={focus.clearFocus(force=true);live=false;restore(original)}){Text("Revert edits")}
    }
    if(versions){
        var count by remember{mutableIntStateOf(0)}
        val items=remember(count){Vault.versions(c).filter{it.optJSONObject("design")?.optString("id")==draft.id}}
        AlertDialog(onDismissRequest={versions=false},title={Text("Design versions")},text={
            Column(Modifier.verticalScroll(rememberScrollState())){
                Text("Restore into the editor, then save or apply. Quick saves rotate after 20 versions. Named versions stay until deleted.")
                NamedVersions(draft){focus.clearFocus(force=true);restore(it);versions=false}
                TextButton(onClick={Vault.changed(c,draft);count++},modifier=Modifier.testTag("snapshot")){Text("Save version")}
                if(count>0)Text("Version saved")
                items.forEach{item->
                    val version=Preset.parse(item.getJSONObject("design"))
                    TextButton(onClick={focus.clearFocus(force=true);restore(version);versions=false}){
                        Text(version.name+" · "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(item.getLong("time"))))
                    }
                }
            }
        },confirmButton={TextButton(onClick={versions=false}){Text("Done")}})
    }
}

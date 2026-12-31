package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.random.Random

internal fun randomLook(p:Preset,rng:Random=Random.Default):Preset {
    val style=listOf("Crystal","Frost","Smoke","Obsidian","Graphite","Silver")
        .filterNot{it==p.glassStyle}.random(rng)
    val base=QuickStyles.apply(p,style)
    return base.copy(opacity=(base.opacity+rng.nextInt(-9,10)).coerceIn(26,100),
        highlight=rng.nextInt(16,61),innerShade=rng.nextInt(8,39),frost=rng.nextInt(4,33),
        gradientAngle=rng.nextInt(180,316),edgeGlow=rng.nextInt(0,18))
}

// Only the temporary appearance is saved across rotation. The editor owns content and history.
@Composable internal fun StyleStudio(source:Preset,size:String,close:()->Unit,accept:(Preset)->Unit){
    val context=LocalContext.current
    val saver=androidx.compose.runtime.saveable.Saver<Preset,String>(
        save={it.json().toString()},restore={Preset.parse(org.json.JSONObject(it))})
    var look by rememberSaveable(source.id,stateSaver=saver){mutableStateOf(source)}
    var before by rememberSaveable{mutableStateOf(false)}
    var tab by rememberSaveable{mutableStateOf("Glass")}
    var bulk by rememberSaveable{mutableStateOf(false)}
    var notice by rememberSaveable{mutableStateOf("")}
    fun change(next:Preset){
        look=next
        before=false
        notice=""
    }
    var compare by rememberSaveable{mutableStateOf(false)}
    val placed=LocalHomeSize.current
    var screen by rememberSaveable{mutableStateOf(if(HomeSize.wide(source,size,placed))"Unfolded" else "Cover")}
    var selected by rememberSaveable{mutableStateOf(listOf<String>())}
    val wide=look.wideAt>0 && screen=="Unfolded"
    val mode=if(look.wideAt==0)size else if(size==HomeSize.PLACED && wide==HomeSize.wide(look,size,placed))size else if(wide)"Wide" else "Medium"
    val shown=(if(before)source else look).copy(smart=SmartRule())
    val frame=liveCanvasImage(shown,mode)
    Dialog(onDismissRequest=close,properties=DialogProperties(usePlatformDefaultWidth=false)){
        Surface(Modifier.fillMaxSize()){
            Column(Modifier.systemBarsPadding().imePadding().padding(horizontal=14.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
                    horizontalArrangement=Arrangement.SpaceBetween){
                    TextButton(onClick=close){Text("Cancel")}
                    Text("Style studio",style=MaterialTheme.typography.titleMedium)
                    TextButton(onClick={accept(look)},modifier=Modifier.testTag("keep_look")){Text("Done")}
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()){
                    val split=maxWidth>=640.dp || maxWidth>maxHeight*1.35f
                    val previewHeight=if(split)maxHeight*.62f else maxHeight*.29f
                    val preview:@Composable ()->Unit={
                        Column(horizontalAlignment=Alignment.CenterHorizontally){
                            PreviewScene(Modifier.fillMaxWidth().height(previewHeight)){
                                if(compare)CompareFrame(source,mode,frame)
                                else Image(frame.asImageBitmap(),if(before)"Before styling" else "After styling",
                                    Modifier.fillMaxSize().padding(10.dp))
                                if(tab=="Align" && !compare && !before)GuideOverlay(look,mode,selected)
                            }
                            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                FilterChip(before,{before=true;compare=false},{Text("Before")},Modifier.testTag("look_before"))
                                FilterChip(!before && !compare,{before=false;compare=false},{Text("After")},Modifier.testTag("look_after"))
                                FilterChip(compare,{before=false;compare=!compare},{Text("Compare")},Modifier.testTag("compare_looks"))
                                TextButton(onClick={WallpaperPreviewActivity.show(context,frame)}){Text("Wallpaper")}
                            }
                        }
                    }
                    val controls:@Composable ()->Unit={
                        Column(Modifier.fillMaxSize()){
                            listOf("Glass","Layout","Variations","Saved","Type","Align","Screens").chunked(4).forEach{labels->
                              Row(Modifier.fillMaxWidth()){
                                labels.forEach{label->
                                    Tab(tab==label,{tab=label},Modifier.weight(1f).testTag("studio_"+label),
                                        content={
                                            Text(if(label=="Variations")"Looks" else label,Modifier.padding(vertical=9.dp),maxLines=1)
                                            HorizontalDivider(thickness=2.dp,color=if(tab==label)
                                                MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outlineVariant)
                                        })
                                }
                              }
                            }
                            key(tab){
                                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                                    .padding(vertical=8.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                        Text(if(before)"Editing "+look.glassStyle else look.glassStyle,Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                                        TextButton(onClick={change(randomLook(look))},modifier=Modifier.testTag("random_look")){Text("Randomize")}
                                        TextButton(onClick={look=source;before=false;notice=""}){Text("Reset")}
                                    }
                                    if(tab in listOf("Type","Align","Screens") && look.wideAt>0){
                                        Options(listOf("Cover","Unfolded"),screen){screen=it;selected=emptyList()}
                                    }
                                    when(tab){
                                        "Glass"->SurfaceTuning(look,source,::change)
                                        "Type"->TypeTuning(look,source,wide,::change)
                                        "Align"->AlignmentTuning(look,wide,selected,{selected=it;before=false;compare=false},::change)
                                        "Screens"->ScreenTuning(look,source,wide){selected=emptyList();change(it)}
                                        "Layout"->FrameControls(look,::change)
                                        "Variations"->LookVariations(look,size,::change)
                                        else->SavedLooks(look,::change)
                                    }
                                    HorizontalDivider()
                                    OutlinedButton(onClick={bulk=true},modifier=Modifier.fillMaxWidth().testTag("studio_bulk")){
                                        Text("Apply to Library designs")
                                    }
                                    if(notice.isNotEmpty())Text(notice)
                                    Text("Done keeps the After style in the editor. Saving a style or updating the Library takes effect immediately.",style=MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                    if(split)Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        Box(Modifier.weight(1f).verticalScroll(rememberScrollState())){preview()}
                        Box(Modifier.weight(1f)){controls()}
                    }else Column{preview();Box(Modifier.weight(1f)){controls()}}
                }
            }
        }
        if(bulk)LibraryLookDialog(look,{bulk=false}){notice="Updated $it designs";bulk=false}
    }
}

@Composable private fun LookVariations(p:Preset,size:String,change:(Preset)->Unit){
    val context=LocalContext.current
    QuickStyles.presets.chunked(2).forEach{pair->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pair.forEach{name->
                val variant=QuickStyles.apply(p,name)
                val placed=LocalHomeSize.current
                val bitmap=remember(variant,size,placed){
                    val (model,w,h,scale)=previewFrame(variant,size,placed)
                    CanvasArt.render(context,model,w/2,h/2,scale/2).asImageBitmap()
                }
                OutlinedCard(onClick={change(variant)},modifier=Modifier.weight(1f).testTag("variation_"+name)){
                    PreviewScene(Modifier.fillMaxWidth().height(96.dp)){
                        Image(bitmap,null,Modifier.fillMaxSize().padding(6.dp))
                    }
                    Text(name,Modifier.padding(10.dp))
                }
            }
        }
    }
}

@Composable private fun LibraryLookDialog(look:Preset,close:()->Unit,done:(Int)->Unit){
    val c=LocalContext.current
    val store=remember{Store(c)}
    val designs=remember{store.presets().filter{it.id!=look.id}}
    var selected by rememberSaveable{mutableStateOf(listOf<String>())}
    AlertDialog(onDismissRequest=close,title={Text("Apply "+look.glassStyle+" style")},text={
        Column{
            Text("Only selected Library designs will change. Their content and pinned widgets stay as they are.")
            if(designs.isEmpty())Text("Save another design in Library to style it here.")
            else TextButton(onClick={selected=if(selected.size==designs.size)emptyList() else designs.map{it.id}}){
                Text(if(selected.size==designs.size)"Clear selection" else "Select all")
            }
            LazyColumn(Modifier.weight(1f,fill=false).heightIn(max=320.dp).testTag("studio_targets")){
                items(designs,key={it.id}){item->
                    val active=item.id in selected
                    Row(Modifier.fillMaxWidth().toggleable(active,role=Role.Checkbox){
                        selected=if(it)selected+item.id else selected-item.id
                    }.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                        Checkbox(active,null)
                        Text(item.name+" · "+item.folder.ifBlank{"Unfiled"},Modifier.padding(start=10.dp))
                    }
                }
            }
        }
    },confirmButton={
        TextButton(enabled=selected.isNotEmpty(),onClick={
            done(store.bulk(selected.toSet()){PersonalStyle.copy(look,it)})
        }){Text("Apply ("+selected.size+")")}
    },dismissButton={TextButton(onClick=close){Text("Cancel")}})
}

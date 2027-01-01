package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable internal fun ManageLibrary(visible:List<Preset>,saved:List<Preset>,busy:Boolean,refresh:(message:String,undo:LibraryUndo?,restored:Boolean)->Unit){
    val c=LocalContext.current
    val store=remember{Store(c)}
    var revision by remember{mutableIntStateOf(0)}
    val trash=remember(saved,revision){store.deleted()}
    var page by rememberSaveable{mutableStateOf("")}
    var ids by rememberSaveable{mutableStateOf(listOf<String>())}
    var folder by rememberSaveable{mutableStateOf("")}
    var style by rememberSaveable{mutableStateOf("")}
    var erase by remember{mutableStateOf(false)}
    fun done(message:String,undo:LibraryUndo?=null,restored:Boolean=false){
        revision++
        page=if(restored && store.deleted().isNotEmpty())"Trash" else ""
        ids=emptyList()
        refresh(message,undo,restored)
    }
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(enabled=!busy && visible.isNotEmpty(),onClick={
            ids=emptyList();folder="";style="";page="Select"
        },modifier=Modifier.weight(1f).testTag("bulk_edit")){Text("Bulk edit")}
        OutlinedButton(enabled=!busy && trash.isNotEmpty(),onClick={page="Trash"},
            modifier=Modifier.weight(1f).testTag("recently_deleted")){Text("Recently deleted ("+trash.size+")")}
    }
    if(page.isEmpty())return
    if(page=="Trash" && erase){
        AlertDialog(onDismissRequest={erase=false},title={Text("Delete "+designCount(trash.size)+" for good?")},
            text={Text("This can't be undone. Home screen widgets keep working.")},
            confirmButton={TextButton(modifier=Modifier.testTag("erase_trash"),onClick={
                erase=false
                store.emptyTrash()
                done("Recently deleted is empty")
            }){Text("Delete for good")}},
            dismissButton={TextButton(onClick={erase=false}){Text("Cancel")}})
        return
    }
    if(page=="Trash"){
        AlertDialog(onDismissRequest={page=""},title={Text("Recently deleted")},text={
            Column{
                Text("Restore designs to their original folders. Existing designs are kept.")
                LazyColumn(Modifier.heightIn(max=360.dp)){
                    itemsIndexed(trash){index,item->
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(item.name.ifBlank{"Untitled"}+" · "+item.folder.ifBlank{"Unfiled"},Modifier.weight(1f))
                            TextButton(modifier=Modifier.testTag("restore_item_"+index),onClick={store.recover(index);done("Restored "+item.name.ifBlank{"Untitled"},restored=true)}){Text("Restore")}
                        }
                    }
                }
            }
        },confirmButton={TextButton(onClick={val count=store.recover();done("Restored "+designCount(count),restored=true)}){Text("Restore all")}},
            dismissButton={Row{
                TextButton(modifier=Modifier.testTag("empty_trash"),onClick={erase=true}){Text("Delete all")}
                TextButton(onClick={page=""}){Text("Close")}
            }})
        return
    }
    val selected=visible.filter{it.id in ids}.map{it.id}.toSet()
    val styles=remember(page){
        if(page=="Style")c.getSharedPreferences("personal_styles_v1",0).all.mapNotNull{(name,raw)->
            if(raw is String)runCatching{name to Preset.parse(org.json.JSONObject(raw))}.getOrNull() else null
        }.sortedBy{it.first} else emptyList()
    }
    val source=styles.find{it.first==style}?.second
    val count=selected.size
    AlertDialog(onDismissRequest={page=""},title={Text(when(page){
        "Select"->"Selected · "+count
        "Move"->"Move "+designCount(count)
        "Style"->"Style "+designCount(count)
        else->"Move "+count+" to Recently deleted?"
    })},text={
        Column(verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("Changes affect Library designs. Home screen widgets keep their current settings.",style=MaterialTheme.typography.bodySmall)
            when(page){
                "Select"->{
                    TextButton(onClick={ids=if(count==visible.size)emptyList() else visible.map{it.id}}){
                        Text(if(count==visible.size)"Clear selection" else "Select all in view")
                    }
                    LazyColumn(Modifier.heightIn(max=300.dp)){
                        itemsIndexed(visible){_,item->
                            val checked=item.id in selected
                            Row(Modifier.fillMaxWidth().testTag("bulk_item_"+item.id).clickable{ids=if(checked)ids-item.id else ids+item.id}.padding(vertical=10.dp),
                                verticalAlignment=Alignment.CenterVertically){
                                Checkbox(checked,null)
                                Spacer(Modifier.width(10.dp))
                                Text(item.name.ifBlank{"Untitled"}+" · "+item.folder.ifBlank{"Unfiled"})
                            }
                        }
                    }
                }
                "Move"->{
                    OutlinedTextField(folder,{folder=it.take(60)},label={Text("New or existing folder")},singleLine=true)
                    Text("Leave blank to move to Unfiled.")
                    Row(Modifier.horizontalScroll(rememberScrollState())){
                        saved.map{it.folder}.filter{it.isNotBlank()}.distinct().sorted().forEach{f->
                            TextButton(onClick={folder=f}){Text(f)}
                        }
                    }
                }
                "Style"->{
                    Text("Replaces appearance and spacing. Text, actions and photos stay in place.")
                    if(styles.isEmpty())Text("Save a style in Personal styles first.")
                    LazyColumn(Modifier.heightIn(max=280.dp)){
                        itemsIndexed(styles){_,item->
                            FilterChip(selected=item.first==style,onClick={style=item.first},label={Text(item.first)})
                        }
                    }
                }
                else->Text("You can recover these designs from Recently deleted on this device.")
            }
        }
    },confirmButton={
        if(page=="Select"){
            Row(Modifier.horizontalScroll(rememberScrollState())){
                listOf("Move","Style","Delete").forEach{op->
                    TextButton(enabled=count>0,onClick={page=op}){Text(op)}
                }
            }
        }else TextButton(enabled=count>0 && (page!="Style" || source!=null),onClick={
            val before=store.presets()
            val target=folderNamed(folder,before)
            val result=when(page){
                "Move"->store.move(selected,target)
                "Style"->store.bulk(selected){PersonalStyle.copy(requireNotNull(source),it)}
                else->store.moveToTrash(selected)
            }
            val message=when(page){
                "Delete"->"Moved "+designCount(result)+" to Recently deleted"
                "Move"->"Moved "+designCount(result)+" to "+target.ifBlank{"Unfiled"}
                else->"Updated "+designCount(result)
            }
            done(message,if(result>0)LibraryUndo(message,before,selected) else null)
        }){Text(when(page){"Delete"->"Move to trash";"Style"->"Apply style";else->"Move"})}
    },dismissButton={TextButton(onClick={page=if(page=="Select")"" else "Select"}){Text(if(page=="Select")"Cancel" else "Back")}})
}

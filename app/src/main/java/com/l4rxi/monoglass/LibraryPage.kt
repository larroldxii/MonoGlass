package com.l4rxi.monoglass

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The designs as they were before a change, so the notice about it can offer Undo. */
internal class LibraryUndo(val message:String,val before:List<Preset>,val ids:Set<String>)

/** What the page shows. It is kept outside the page, so leaving and coming back keeps it. */
internal data class LibraryFilter(val folder:String?=null,val query:String="",val sort:String="Recent",val page:Int=0){
    val active get()=folder!=null || query.isNotBlank()
    /** A folder disappears with its last design. The filter must not stay on it. */
    fun within(saved:List<Preset>)=if(folder==null || saved.any{it.folder==folder})this else copy(folder=null,page=0)
    fun results(saved:List<Preset>)=libraryResults(saved,folder,query,sort)
    companion object{
        const val SIZE=12
        val sorts=listOf("Recent","Name","Folder","Type")
        val saver=androidx.compose.runtime.saveable.listSaver<LibraryFilter,Any?>(
            save={listOf(it.folder,it.query,it.sort,it.page)},
            restore={LibraryFilter(it[0] as String?,it[1] as String,it[2] as String,it[3] as Int)})
    }
}

/** Typing "home" finds the folder "Home" instead of starting a second one. */
internal fun folderNamed(name:String,saved:List<Preset>):String{
    val clean=name.trim().take(60)
    val folders=saved.map{it.folder}
    return if(clean in folders)clean else folders.firstOrNull{it.equals(clean,true)}?:clean
}

internal fun designCount(n:Int)=if(n==1)"1 design" else "$n designs"

@Composable internal fun LibraryPage(saved:List<Preset>,drafts:List<WidgetDraft>,installed:Map<Int,Preset?>,columns:Int,busy:Boolean,
        filter:LibraryFilter,setFilter:(LibraryFilter)->Unit,open:(Preset)->Unit,place:(Preset)->Unit,share:(Preset)->Unit,
        export:()->Unit,importZip:()->Unit,importJson:()->Unit,browse:(String)->Unit,top:()->Unit,
        changed:(String,LibraryUndo?)->Unit,widgetsChanged:()->Unit){
    val context=LocalContext.current
    val store=remember{Store(context)}
    val quiet=MaterialTheme.colorScheme.secondary
    var moving by remember{mutableStateOf<Preset?>(null)}
    // New designs must not be hidden by an earlier search or folder.
    fun added(message:String,folder:String?=null){
        setFilter(LibraryFilter(folder=folder,sort=filter.sort))
        changed(message,null)
    }

    Row(verticalAlignment=Alignment.CenterVertically){
        Text("On your home screen",Modifier.weight(1f),fontSize=21.sp,fontWeight=FontWeight.SemiBold)
        WidgetManager{duplicated->
            if(duplicated)setFilter(LibraryFilter(sort=filter.sort))
            widgetsChanged()
        }
    }
    if(installed.isEmpty())Text("No MonoGlass widgets added yet.",color=quiet,fontSize=13.sp)
    else LazyRow(Modifier.fillMaxWidth().testTag("home_widgets"),horizontalArrangement=Arrangement.spacedBy(10.dp)){
        items(installed.toList(),key={it.first}){(id,design)->HomeWidgetCard(id,design)}
    }

    Row(Modifier.padding(top=8.dp),verticalAlignment=Alignment.CenterVertically){
        Text("My designs",Modifier.weight(1f),fontSize=21.sp,fontWeight=FontWeight.SemiBold)
        Box{
            var menu by remember{mutableStateOf(false)}
            TextButton(onClick={menu=true},modifier=Modifier.testTag("library_import")){Text("Import")}
            DropdownMenu(menu,{menu=false}){
                DropdownMenuItem({Text("Pack or backup · ZIP")},enabled=!busy,onClick={menu=false;importZip()})
                DropdownMenuItem({Text("Single design · JSON")},onClick={menu=false;importJson()})
            }
        }
    }
    if(saved.isEmpty()){
        Text("Designs you save or add to your home screen are kept here.",color=quiet)
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
            Button({browse("Create")},Modifier.weight(1f)){Text("Create a widget")}
            OutlinedButton({browse("Gallery")},Modifier.weight(1f)){Text("Browse Gallery")}
        }
    }else{
        OutlinedTextField(filter.query,{setFilter(filter.copy(query=it.take(80),page=0))},label={Text("Search designs")},
            placeholder={Text("Name, folder or content")},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("library_search"),
            trailingIcon=if(filter.query.isEmpty())null else ({TextButton({setFilter(filter.copy(query="",page=0))}){Text("Clear")}}))
        val folders=remember(saved){saved.map{it.folder}.filter{it.isNotBlank()}.distinct().sortedBy{it.lowercase()}}
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                if(folders.isNotEmpty()){
                    FilterChip(filter.folder==null,{setFilter(filter.copy(folder=null,page=0))},{Text("All")})
                    for(f in folders+listOfNotNull("".takeIf{saved.any{it.folder.isBlank()}}))
                        FilterChip(filter.folder==f,{setFilter(filter.copy(folder=f,page=0))},{Text(f.ifBlank{"Unfiled"})},Modifier.testTag("folder_"+f))
                }
            }
            Box{
                var menu by remember{mutableStateOf(false)}
                TextButton(onClick={menu=true},modifier=Modifier.testTag("library_sort")){Text("Sort · "+filter.sort)}
                DropdownMenu(menu,{menu=false}){
                    LibraryFilter.sorts.forEach{order->DropdownMenuItem({Text(order)},onClick={menu=false;setFilter(filter.copy(sort=order,page=0))})}
                }
            }
        }
    }
    val visible=remember(saved,filter){filter.results(saved)}
    val pages=((visible.size+LibraryFilter.SIZE-1)/LibraryFilter.SIZE).coerceAtLeast(1)
    val current=filter.page.coerceIn(0,pages-1)
    if(saved.isNotEmpty() && visible.isEmpty()){
        Text("No designs match your search.",color=quiet)
        OutlinedButton({setFilter(LibraryFilter(sort=filter.sort))},Modifier.testTag("clear_library_filter")){Text("Show all designs")}
    }
    visible.drop(current*LibraryFilter.SIZE).take(LibraryFilter.SIZE).chunked(columns).forEach{row->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            row.forEach{p->key(p.id){
                val placed=installed.filterValues{it?.id==p.id}
                DesignCard(p,Modifier.weight(1f).fillMaxHeight(),busy,
                    unsaved=drafts.any{it.preset.id==p.id && it.preset!=p},placed=placed.size,
                    outdated=placed.filterValues{it!=null && updateCopy(p,it)!=it}.keys.toList(),
                    open={open(p)},place={place(p)},share={share(p)},move={moving=p},
                    duplicate={
                        val copy=StudioParts.duplicate(p)
                        store.save(copy)
                        changed("Saved “"+copy.name+"”",null)
                    },
                    delete={
                        val before=store.presets()
                        store.delete(p.id)
                        val message="Moved “"+p.name.ifBlank{"Untitled"}+"” to Recently deleted"
                        changed(message,LibraryUndo(message,before,setOf(p.id)))
                    },
                    updated={changed(it,null);widgetsChanged()})
            }}
            repeat(columns-row.size){Spacer(Modifier.weight(1f))}
        }
    }
    if(pages>1)Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
        TextButton({setFilter(filter.copy(page=current-1));top()},Modifier.testTag("library_previous"),enabled=current>0){Text("‹ Previous")}
        Text("${current+1} / $pages")
        TextButton({setFilter(filter.copy(page=current+1));top()},Modifier.testTag("library_next"),enabled=current+1<pages){Text("Next ›")}
    }
    ManageLibrary(visible,saved,busy){message,undo,restored->
        if(restored)added(message) else changed(message,undo)
    }

    Text("Tools",Modifier.padding(top=8.dp),fontSize=21.sp,fontWeight=FontWeight.SemiBold)
    if(saved.isNotEmpty())OutlinedButton(enabled=!busy && visible.size in 1..250,onClick=export,modifier=Modifier.fillMaxWidth().testTag("export_pack")){
        Text(if(visible.size>250)"Export pack · choose a folder of up to 250" else "Export pack · "+designCount(visible.size))
    }
    LauncherStudio(saved)
    CollectionBuilder(saved){copies,folder->
        store.merge(copies)
        Vault.changed(context)
        added("Collection saved. Export this folder as a pack.",folder)
    }
    CodeTools(saved){p->
        store.save(p)
        added("Design added to Library")
    }

    moving?.let{p->
        MoveDialog(p,saved,{moving=null}){name->
            moving=null
            val before=store.presets()
            val folder=folderNamed(name,before)
            if(store.move(setOf(p.id),folder)>0){
                val message="Moved “"+p.name.ifBlank{"Untitled"}+"” to "+folder.ifBlank{"Unfiled"}
                changed(message,LibraryUndo(message,before,setOf(p.id)))
            }
        }
    }
}

@Composable private fun DesignCard(p:Preset,modifier:Modifier,busy:Boolean,unsaved:Boolean,placed:Int,outdated:List<Int>,
        open:()->Unit,place:()->Unit,share:()->Unit,move:()->Unit,duplicate:()->Unit,delete:()->Unit,updated:(String)->Unit){
    val name=p.name.ifBlank{"Untitled"}
    Card(onClick=open,modifier=modifier.testTag("design_"+p.id),shape=RoundedCornerShape(22.dp),
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        DesignArt(p,240,220,Modifier.fillMaxWidth().aspectRatio(1.04f))
        Row(Modifier.padding(start=14.dp,top=8.dp,bottom=10.dp)){
            Column(Modifier.weight(1f).padding(top=4.dp)){
                Text(name,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(p.folder.ifBlank{"Unfiled"},fontSize=12.sp,lineHeight=16.sp,color=MaterialTheme.colorScheme.secondary,
                    maxLines=1,overflow=TextOverflow.Ellipsis)
                val status=listOfNotNull("Unsaved changes".takeIf{unsaved},if(placed>0)"On home screen" else null)
                status.forEach{Text(it,fontSize=12.sp,lineHeight=16.sp,color=MaterialTheme.colorScheme.onSurface)}
            }
            Box{
                var menu by remember{mutableStateOf(false)}
                IconButton({menu=true},Modifier.testTag("design_menu_"+p.id).semantics{contentDescription="Options for $name"}){
                    Text("⋯",Modifier.clearAndSetSemantics{},fontSize=20.sp)
                }
                DropdownMenu(menu,{menu=false}){
                    @Composable fun item(label:String,tag:String,enabled:Boolean=true,action:()->Unit)=
                        DropdownMenuItem({Text(label)},enabled=enabled,modifier=Modifier.testTag(tag),onClick={menu=false;action()})
                    item("Edit","edit_design",action=open)
                    item("Add to home screen","place_design",action=place)
                    item("Duplicate","duplicate_design",action=duplicate)
                    item("Move to folder","move_design",action=move)
                    item("Share design","share_design",!busy,share)
                    item("Move to Recently deleted","delete_design",action=delete)
                }
            }
        }
        // Only offered while a widget on the home screen differs from this design.
        if(outdated.isNotEmpty())UpdateCopies(LocalContext.current,p,outdated,updated)
    }
}

@Composable private fun HomeWidgetCard(id:Int,design:Preset?){
    val c=LocalContext.current
    val active=foregroundPreview()
    Card(onClick={c.startActivity(Intent(c,WidgetEditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id).putExtra("editing",true))},
        modifier=Modifier.width(168.dp).testTag("home_widget_$id"),shape=RoundedCornerShape(22.dp),
        colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
        val art=Modifier.fillMaxWidth().height(112.dp)
        if(design==null)PreviewScene(art){}
        else{
            // The page or rule showing now, in the size the launcher gives it.
            val (shown,size)=remember(id,design,active){
                val shown=runCatching{SmartRules.effective(c,StackEngine.resolve(c,id,design).design)}.getOrDefault(design)
                val space=HomeSize.placed(c,id)
                shown to HomeSize.box(shown,if(space!=null)HomeSize.PLACED else "Small",space)
            }
            DesignArt(shown,size.first,size.second,art)
        }
        Column(Modifier.padding(horizontal=14.dp,vertical=10.dp)){
            Text(design?.name?.ifBlank{"Untitled"}?:"Widget $id",fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
            Text(if(design==null)"Not set up yet" else "Tap to edit",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
        }
    }
}

/** A design with its own content, at the given widget size in dp. */
@Composable private fun DesignArt(p:Preset,width:Int,height:Int,modifier:Modifier){
    val image=savedImage(LocalContext.current,p,width,height)
    PreviewScene(modifier.clearAndSetSemantics{}){
        if(image!=null)Image(image.asImageBitmap(),null,Modifier.fillMaxSize().padding(14.dp),contentScale=ContentScale.Fit)
    }
}

@Composable private fun savedImage(c:Context,p:Preset,width:Int,height:Int):Bitmap?{
    if(p.type=="Custom")return StudioThumbnails.sized(c,remember(p,width,height){StudioParts.forSize(p,width,height)},width,height)
    // Classic widgets are ordinary views, which have to be drawn on the main thread.
    val active=foregroundPreview()
    val image=remember(p,width,height){mutableStateOf<Bitmap?>(null)}
    LaunchedEffect(p,width,height,active){
        if(active)image.value=runCatching{snapshot(c,p,width,height)}
            .onFailure{StudioDiagnostics.record(c,"Library preview failed",it)}.getOrNull()
    }
    return image.value
}

@Composable private fun MoveDialog(p:Preset,saved:List<Preset>,close:()->Unit,move:(String)->Unit){
    var name by remember{mutableStateOf(p.folder)}
    AlertDialog(onDismissRequest=close,title={Text("Move to folder")},text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedTextField(name,{name=it.take(60)},label={Text("New or existing folder")},singleLine=true,modifier=Modifier.testTag("folder_name"))
        Text("Leave blank to move to Unfiled.",style=MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            saved.map{it.folder}.filter{it.isNotBlank()}.distinct().sortedBy{it.lowercase()}.forEach{f->
                FilterChip(name==f,{name=f},{Text(f)})
            }
        }
    }},confirmButton={TextButton({move(name)}){Text("Move")}},dismissButton={TextButton(close){Text("Cancel")}})
}

/** Stays above the navigation bar, so a message is visible wherever the page is scrolled. */
@Composable internal fun NoticeBar(message:String,undo:(()->Unit)?,close:()->Unit){
    Row(Modifier.fillMaxWidth().padding(bottom=4.dp).background(MaterialTheme.colorScheme.surface,RoundedCornerShape(12.dp))
        .padding(start=14.dp,end=4.dp).testTag("studio_notice").semantics{liveRegion=LiveRegionMode.Polite},verticalAlignment=Alignment.CenterVertically){
        Text(message,Modifier.weight(1f).padding(vertical=12.dp),fontSize=13.sp)
        if(undo!=null)TextButton(undo,Modifier.testTag("library_undo")){Text("Undo")}
        TextButton(close){Text("Close")}
    }
}

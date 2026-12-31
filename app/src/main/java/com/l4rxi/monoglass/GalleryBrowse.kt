package com.l4rxi.monoglass

import android.content.Context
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import org.json.JSONArray
import org.json.JSONObject

internal data class GalleryQuery(val size:String="",val look:String="",val function:String="",val opacity:String=""){
    fun accepts(wide:Boolean,p:Preset):Boolean{
        if(size.isNotEmpty() && wide!=(size=="Wide"))return false
        val kinds=p.layers.filterNot{it.hidden}.map{it.kind}
        val ability=when(function){
            "Time"->kinds.any{it in listOf("Clock","Analog clock","World clock")}
            "Music"->WidgetHealth.media(p)
            "Weather"->"Weather" in kinds
            "Calendar"->kinds.any{it in listOf("Calendar","Agenda","Countdown")}
            "Power"->"Battery" in kinds || p.layers.any{!it.hidden && (it.meter.contains("battery",true) || it.option.contains("Battery",true))}
            "Interactive"->p.layers.any{!it.hidden && it.action!="None" && it.action!="Edit widget"}
            else->true
        }
        val finish=when(look){
            "OLED"->p.glassStyle=="Pure OLED" || p.glassStyle=="Solid" && p.opacity==100
            "Light"->QuickStyles.light(p.glassStyle)
            "Textured"->p.finish.material!="Plain" || p.frost>0
            "Reflective"->p.highlight>0
            else->true
        }
        val alpha=when{
            p.glassStyle=="Clear"->0
            p.glassStyle=="Gradient"->p.opacity*p.finish.intensity*minOf(p.finish.start,p.finish.end)/10000
            else->p.opacity*p.finish.intensity/100
        }
        return ability && finish && when(opacity){
            "Transparent"->alpha==0
            "Translucent"->alpha in 1..99
            "Opaque"->alpha==100
            else->true
        }
    }
    val active get()=listOf(size,look,function,opacity).filter{it.isNotEmpty()}
}

internal class GallerySession(context:Context){
    private val prefs=context.getSharedPreferences("gallery_groups",0)
    val index=GalleryIndex.Cache()
    var live by mutableStateOf(false)
    var query by mutableStateOf(GalleryQuery())
    var selected by mutableStateOf("")
    var groups by mutableStateOf(runCatching{
        val json=JSONObject(prefs.getString("groups","{}")?:"{}")
        json.keys().asSequence().associateWith{name->
            val a=json.getJSONArray(name)
            List(a.length()){a.getString(it)}.toSet()
        }
    }.getOrDefault(emptyMap()))
        private set
    fun save(old:String,name:String,members:Set<String>){
        val next=(groups-old).toMutableMap()
        if(name.isNotBlank())next[name]=members
        val json=JSONObject()
        next.forEach{(k,v)->json.put(k,JSONArray(v))}
        prefs.edit().putString("groups",json.toString()).apply()
        groups=next
        selected=name
    }
}

@Composable internal fun GalleryRefine(session:GallerySession,open:Boolean,count:Int,close:()->Unit){
    val q=session.query
    if(open){
        val appearance=LocalAppearance.current
        val choices=remember(appearance.style,appearance.contrast){
            val all=session.index.entries(appearance).values
            GalleryIndex.looks.filter{tag->all.any{tag in it.tags}} to
                GalleryIndex.backgrounds.filter{tag->all.any{tag in it.tags}}
        }
        @Composable fun line(label:String,items:List<String>,value:String,set:(String)->Unit){
            Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,
                horizontalArrangement=Arrangement.spacedBy(6.dp)){
                Text(label,style=MaterialTheme.typography.labelMedium)
                items.forEach{name->FilterChip(value==name,{set(if(value==name)"" else name)},{Text(name)},
                    Modifier.testTag("filter_"+name))}
            }
        }
        line("Default layout",listOf("Square","Wide"),q.size){session.query=q.copy(size=it)}
        line("Appearance",choices.first,q.look){session.query=q.copy(look=it)}
        line("Function",listOf("Time","Music","Weather","Calendar","Power","Interactive"),q.function){session.query=q.copy(function=it)}
        line("Background",choices.second,q.opacity){session.query=q.copy(opacity=it)}
        Row(verticalAlignment=Alignment.CenterVertically){
            Text("Live previews",Modifier.weight(1f))
            Switch(session.live,{session.live=it},Modifier.testTag("gallery_live"))
        }
        Text("Use current device data where available, including media and calendar details with existing permissions. Some designs need setup.",style=MaterialTheme.typography.bodySmall)
    }
    if(session.live || q.active.isNotEmpty() || open){
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
            if(open)FilledTonalButton(close,Modifier.testTag("show_results")){Text("Show $count designs")}
            else Text("$count designs",style=MaterialTheme.typography.labelLarge)
            if(session.live)TextButton({session.live=false}){Text("Live · Turn off")}
            if(q.active.isNotEmpty())TextButton({session.query=GalleryQuery()},Modifier.testTag("reset_filters")){
                Text("Clear · "+q.active.joinToString(" / "))
            }
        }
    }
}

@Composable internal fun CategoryJump(categories:List<String>,selected:String,pick:(String)->Unit){
    var open by rememberSaveable{mutableStateOf(false)}
    FilledTonalIconButton({open=true},Modifier.testTag("browse_categories")){
        StudioIcon("Grid","Browse categories")
    }
    if(!open)return
    var query by rememberSaveable{mutableStateOf("")}
    AlertDialog(onDismissRequest={open=false},title={Text("Categories")},text={
        Column{
            OutlinedTextField(query,{query=it},singleLine=true,label={Text("Find category")},modifier=Modifier.fillMaxWidth())
            val results=categories.filter{it.contains(query.trim(),true)}
            if(results.isEmpty())Text("No matching categories")
            LazyColumn(Modifier.heightIn(max=360.dp)){
                items(results){name->
                    Row(Modifier.fillMaxWidth().clickable{pick(name);open=false}.padding(vertical=14.dp)){
                        Text(name,Modifier.weight(1f))
                        if(name==selected)Text("Selected")
                    }
                }
            }
        }
    },confirmButton={TextButton({open=false}){Text("Close")}})
}

@Composable internal fun FavoriteGroups(session:GallerySession,prefs:StudioPreferences){
    var editing by rememberSaveable{mutableStateOf<String?>(null)}
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        TextButton({editing=""},Modifier.testTag("new_group"),enabled=prefs.favorites.isNotEmpty()){Text("New group")}
        if(session.selected.isNotBlank())TextButton({editing=session.selected}){Text("Edit group")}
        if(session.groups.isNotEmpty())FilterChip(session.selected=="",{session.selected=""},{Text("All favorites")})
        session.groups.keys.sorted().forEach{name->
            FilterChip(session.selected==name,{session.selected=name},{Text(name)})
        }
    }
    val old=editing?:return
    var name by rememberSaveable(old){mutableStateOf(old)}
    var members by rememberSaveable(old){mutableStateOf(session.groups[old].orEmpty().intersect(prefs.favorites).toList())}
    val taken=session.groups.keys.any{it!=old && it.equals(name.trim(),true)}
    var removing by rememberSaveable(old){mutableStateOf(false)}
    AlertDialog(onDismissRequest={editing=null},title={Text(if(removing)"Remove group?" else if(old=="")"New group" else "Edit group")},text={
        if(removing)Text("All favorites will be kept.") else Column{
            OutlinedTextField(name,{name=it.take(36)},label={Text("Group name")},singleLine=true,modifier=Modifier.testTag("group_name"))
            if(taken)Text("Choose a different name.")
            LazyColumn(Modifier.weight(1f,fill=false).heightIn(max=310.dp)){
                items(prefs.favoriteOrder){title->
                    val checked=title in members
                    Row(Modifier.fillMaxWidth().toggleable(checked,role=Role.Checkbox){
                        members=if(it)members+title else members-title
                    }.padding(vertical=12.dp).testTag("member_"+title)){
                        Checkbox(checked,null)
                        Text(title,Modifier.padding(start=12.dp))
                    }
                }
            }
            if(old!="")TextButton({removing=true}){Text("Remove group")}
        }
    },confirmButton={
        TextButton({
            session.save(old,if(removing)"" else name.trim(),members.toSet())
            editing=null
        },enabled=removing || name.isNotBlank() && !taken && members.isNotEmpty(),modifier=Modifier.testTag("save_group")){
            Text(if(removing)"Remove" else "Save group")
        }
    },dismissButton={TextButton({editing=null}){Text("Cancel")}})
}

@Composable internal fun galleryMatches(galleryCategory:String,gallerySearch:String,preferences:StudioPreferences,
    recentTitles:List<String>,browse:GallerySession):List<StudioLibrary.Design>{
    val appearance=LocalAppearance.current
    val indexed=browse.query!=GalleryQuery() || gallerySearch.isNotBlank() || galleryCategory in GalleryIndex.groups
    val templates=if(indexed)browse.index.entries(appearance) else emptyMap()
    return remember(galleryCategory,gallerySearch,preferences.favorites,preferences.favoriteOrder,recentTitles,
        browse.query,browse.selected,browse.groups,appearance.style,appearance.contrast){
        val catalog=if (galleryCategory=="Favorites") {
            val byTitle = StudioLibrary.designs.associateBy { it.title }
            preferences.favoriteOrder.filter{browse.selected=="" || it in browse.groups[browse.selected].orEmpty()}.mapNotNull { byTitle[it] }
        } else if(galleryCategory=="Recent" || galleryCategory=="Recent favorites")recentTitles.filter{galleryCategory=="Recent" || it in preferences.favorites}.mapNotNull{key->StudioLibrary.designs.find{it.title==key}} else if(galleryCategory=="All"){
            val featured=listOf("Time / mono","Turntable","Weather station")
            StudioLibrary.designs.sortedBy{featured.indexOf(it.title).let{index->if(index<0)featured.size else index}}
        }else StudioLibrary.designs
        val terms=GalleryIndex.normalize(gallerySearch).split(Regex("""\s+"""))
        catalog.filter{design->
            val inCategory=when(galleryCategory){
                "All","Favorites","Recent","Recent favorites"->true
                "Classic"->design.title in Lumen.classics
                in GalleryIndex.groups->galleryCategory in templates.getValue(design).tags
                else->design.category==galleryCategory
            }
            inCategory && (!indexed || templates.getValue(design).matches(terms,browse.query))
        }
    }
}

@Composable internal fun GalleryCategories(galleryCategory:String,pick:(String)->Unit){
    val categories=(listOf("All",Nocturne.group,"Signature","Favorites","Recent","Recent favorites","Live","Lumen","Classic")+GalleryIndex.groups+listOf("Clock","Hi-Fi","OLED")+BlackEdition.groups+PremiumGallery.groups+listOf("Carbon","Mist","Ember")+StudioLibrary.designs.map{it.category}).distinct()
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        CategoryJump(categories,galleryCategory){pick(it)}
        key(galleryCategory){
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                val pinned=if(galleryCategory=="All")categories else listOf(galleryCategory)+(categories-galleryCategory)
                pinned.forEach{category->
                    FilterChip(modifier=Modifier.testTag("category_"+category),selected=galleryCategory==category,onClick={pick(category)},
                        shape=RoundedCornerShape(24.dp),colors=FilterChipDefaults.filterChipColors(containerColor=MaterialTheme.colorScheme.surface,
                            selectedContainerColor=MaterialTheme.colorScheme.primary,selectedLabelColor=MaterialTheme.colorScheme.onPrimary),
                        label={Text(category)})
                }
            }
        }
    }
}

@Composable internal fun GalleryRows(cards:List<StudioLibrary.Design>,galleryColumns:Int,galleryFormat:String,
    splitGallery:Boolean,preferences:StudioPreferences,browse:GallerySession,compareFirst:String?,
    currentPage:Int,galleryCategory:String,gallerySearch:String,useTemplate:(String,Preset,String)->Unit,
    details:(String)->Unit,inspect:(String)->Unit,category:(String)->Unit,compare:(String)->Unit){
    val appearance=LocalAppearance.current
    fun wideFor(d:StudioLibrary.Design)=galleryFormat=="Unfolded" || galleryFormat=="Auto" && d.wide
    val hero=galleryColumns==2 && appearance.density=="Comfortable" && cards.isNotEmpty()
    val rows=if(hero)listOf(cards.take(1))+cards.drop(1).chunked(2) else cards.chunked(galleryColumns)
    rows.forEachIndexed{index,row->
        val leading=hero && index==0
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
            row.forEach{design->
                val template=remember(design.title,appearance.style,appearance.contrast){appearance.template(design.build())}
                val wide=if(template.wideAt>0)wideFor(design) else design.wide
                Column(Modifier.weight(1f)){
                    GalleryBoard(template,wide,galleryFormat=="Both",Modifier.testTag("template_"+design.title)
                        .clickable{useTemplate(design.title,appearance.template(design.build()),if(wide)"Wide" else "Large")},live=browse.live,paired=row.size>1)
                    TemplateTitle(design.title,preferences,design.category)
                    Row(Modifier.fillMaxWidth()){
                        TextButton(onClick={details(design.title)},modifier=Modifier.weight(1f).testTag("detail_"+design.title),contentPadding=PaddingValues(5.dp)){Text("Preview",fontSize=12.sp)}
                        TextButton(onClick={
                            compare(design.title)
                        },modifier=Modifier.weight(1f).testTag("compare_card_"+design.title),contentPadding=PaddingValues(5.dp)){
                            Text(if(compareFirst==design.title)"Cancel" else if(compareFirst==null)"Compare" else "Pair",fontSize=12.sp)
                        }
                        if(splitGallery)TextButton(onClick={inspect(design.title)},modifier=Modifier.weight(1f).testTag("stage_"+design.title)){Text("Inspect")}
                    }
                }
            }
            if(!leading)repeat(galleryColumns-row.size){Spacer(Modifier.weight(1f))}
        }
        if(index==minOf(1,rows.lastIndex) && currentPage==0 && galleryCategory=="All" && gallerySearch.isBlank() && browse.query==GalleryQuery()){
            Column(Modifier.testTag("collection_strip")){FeaturedCollections{group->category(group)}}
        }
    }
}

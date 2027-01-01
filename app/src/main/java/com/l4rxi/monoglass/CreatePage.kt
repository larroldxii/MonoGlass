package com.l4rxi.monoglass

import android.text.format.DateUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** One flat design for each kind of widget. They open in the quick editor, like gallery templates. */
internal object Starters {
    class Starter(val name:String,val hint:String,private val create:()->Preset){
        fun build()=GalleryFinish.apply(create(),"Gallery").copy(name=name,folder="")
    }
    val all=listOf(
        Starter("Clock","Time, day and date"){FirstPage.time()},
        Starter("Weather","Temperature and conditions"){FirstPage.weather()},
        Starter("Battery","Charge level"){FirstPage.battery()},
        Starter("Music","Artwork and controls"){FirstPage.playing()},
        Starter("Calendar","This month"){FirstPage.month()},
        Starter("Agenda","Your next events"){FirstPage.agenda()},
        Starter("Photo","A picture with a caption"){FirstPage.photo()},
        Starter("Text","A few words of your own"){FirstPage.note()},
        Starter("App list","Four apps with names"){FirstPage.appList()},
        Starter("App grid","Nine app icons"){FirstPage.appGrid()},
        Starter("Checklist","Tap tasks to finish them"){FirstPage.checklist()},
        Starter("Countdown","Days until a date"){FirstPage.countdown()}
    )

    /** An empty canvas with the same card and font as the starters. */
    fun blank()=WidgetFonts.apply(QuickStyles.apply(Preset(name="Untitled widget",type="Custom"),FlatArt.surface).copy(radius=FlatArt.radius))

    /** The earlier single-purpose widgets. Weather has no location until one is chosen. */
    fun classic(type:String,place:Pair<String,String>?=null)=
        if(type=="Weather")Preset(name="Black weather",type=type,title=place?.first.orEmpty(),subtitle=place?.second.orEmpty())
        else Preset(name="Black ${type.lowercase()}",type=type)

    /** Whether two designs are equal apart from the ids each copy gets. */
    fun same(a:Preset,b:Preset):Boolean {
        fun plain(p:Preset)=p.copy(id="",layers=p.layers.map{it.copy(id="")})
        return plain(a)==plain(b)
    }
}

/** A discarded draft with its undo history, kept until the page changes. */
internal class DiscardedDraft(val draft:WidgetDraft,val history:String?)

@Composable internal fun CreatePage(columns:Int,drafts:List<WidgetDraft>,discarded:DiscardedDraft?,resume:(Preset)->Unit,
        discard:(WidgetDraft)->Unit,undo:()->Unit,start:(Preset)->Unit,blank:()->Unit,classic:(String)->Unit,gallery:()->Unit){
    val appearance=LocalAppearance.current
    Text("Start with a widget",modifier=Modifier.testTag("create_page"),fontSize=23.sp,fontWeight=FontWeight.SemiBold)
    DraftsPanel(drafts,resume,discard)
    if(discarded!=null)Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface,RoundedCornerShape(12.dp))
        .padding(start=14.dp,end=4.dp).semantics{liveRegion=LiveRegionMode.Polite},verticalAlignment=Alignment.CenterVertically){
        Text("Discarded "+discarded.draft.preset.name.ifBlank{"Untitled"},Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=14.sp)
        TextButton(onClick=undo,modifier=Modifier.testTag("undo_discard")){Text("Undo")}
    }
    Text("Pick a type, then change its look and content. Previews use sample content.",color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
    Starters.all.chunked(columns).forEach{row->
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            row.forEach{item->
                val design=remember(item,appearance.style,appearance.contrast){appearance.template(item.build())}
                Card(onClick={start(appearance.template(item.build()))},modifier=Modifier.weight(1f).fillMaxHeight().testTag("start_"+item.name),
                    shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){
                    // The name below already says what this is.
                    StarterPreview(design)
                    Column(Modifier.padding(start=14.dp,end=14.dp,top=10.dp,bottom=14.dp)){
                        Text(item.name,fontWeight=FontWeight.Medium)
                        Text(item.hint,fontSize=12.sp,lineHeight=16.sp,color=MaterialTheme.colorScheme.secondary)
                    }
                }
            }
            repeat(columns-row.size){Spacer(Modifier.weight(1f))}
        }
    }
    OutlinedButton(onClick=blank,modifier=Modifier.fillMaxWidth()){Text("Start from scratch · Advanced canvas")}
    TextButton(onClick=gallery,modifier=Modifier.fillMaxWidth().testTag("create_gallery")){Text("Browse more designs in Gallery")}
    var open by rememberSaveable{mutableStateOf(false)}
    TextButton(onClick={open=!open},modifier=Modifier.fillMaxWidth().testTag("classic_types")){Text(if(open)"Hide classic widgets" else "Classic widgets")}
    if(open){
        Text("The earlier glass widgets with simple settings. App grid holds up to 12 apps.",color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
        Preset.types.filter{it!="Custom"}.chunked(columns).forEach{row->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                row.forEach{type->
                    OutlinedButton(onClick={classic(type)},modifier=Modifier.weight(1f).testTag("create_"+type)){Text(type,maxLines=1,overflow=TextOverflow.Ellipsis)}
                }
                repeat(columns-row.size){Spacer(Modifier.weight(1f))}
            }
        }
    }
}

/** Drawn at the square size a new 2 by 2 widget gets. */
@Composable private fun StarterPreview(p:Preset){
    val context=LocalContext.current
    val appearance=LocalAppearance.current
    val model=remember(p){StudioParts.forSize(p,240,220)}
    val image=StudioThumbnails.preview(context,"start|"+StudioThumbnails.sampleKey(p,false,appearance.style,appearance.contrast),model,false)
    PreviewScene(Modifier.fillMaxWidth().clearAndSetSemantics{}){
        Box(Modifier.padding(14.dp).fillMaxWidth().aspectRatio(240f/220),contentAlignment=Alignment.Center){
            if(image!=null)Image(image.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
        }
    }
}

@Composable internal fun DraftsPanel(drafts:List<WidgetDraft>,resume:(Preset)->Unit,discard:(WidgetDraft)->Unit){
    if(drafts.isEmpty())return
    val context=LocalContext.current
    Text("Drafts",style=MaterialTheme.typography.titleMedium)
    LazyRow(Modifier.fillMaxWidth().testTag("drafts"),horizontalArrangement=Arrangement.spacedBy(10.dp)){
        items(drafts,key={it.preset.id}){draft->
            val preset=draft.preset
            OutlinedCard(Modifier.width(252.dp)){
                Row(Modifier.padding(start=12.dp,end=12.dp,top=12.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically){
                    if(preset.type=="Custom" && preset.layers.isNotEmpty()){
                        val image=StudioThumbnails.device(context,remember(preset){StudioParts.forSize(preset,240,220)},false)
                        Box(Modifier.size(62.dp,57.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)){
                            if(image!=null)Image(image.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Fit)
                        }
                    }
                    Column(Modifier.weight(1f)){
                        Text(preset.name.ifBlank{"Untitled"},maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.titleSmall)
                        Text(edited(draft,System.currentTimeMillis()),maxLines=1,overflow=TextOverflow.Ellipsis,
                            style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)
                    }
                }
                Row(Modifier.padding(horizontal=4.dp)){
                    TextButton(onClick={resume(preset)},modifier=Modifier.testTag("resume_draft_"+preset.id)){Text("Resume")}
                    TextButton(onClick={discard(draft)},modifier=Modifier.testTag("discard_draft_"+preset.id)){Text("Discard draft")}
                }
            }
        }
    }
}

/** Drafts from older versions have no time, so they show their type. */
private fun edited(draft:WidgetDraft,now:Long)=when{
    draft.updatedAt<=0L->draft.preset.type
    now-draft.updatedAt<DateUtils.MINUTE_IN_MILLIS->"Edited just now"
    else->"Edited "+DateUtils.getRelativeTimeSpanString(draft.updatedAt,now,DateUtils.MINUTE_IN_MILLIS,DateUtils.FORMAT_ABBREV_RELATIVE)
}

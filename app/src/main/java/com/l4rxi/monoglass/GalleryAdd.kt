package com.l4rxi.monoglass

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Decides whether a gallery design can go straight to the home screen or has something to fill in first. */
internal object GalleryAdd {
    class Access(val calendar:Boolean=true,val music:Boolean=true,val usage:Boolean=true)
    private val media=setOf("Track title","Artist","Album art","Play / pause","Music bars")
    private val plain=setOf("Text","Shape","Icon")

    /** What the design still needs, or null when it is ready. */
    fun missing(p:Preset,access:Access=Access()):String?{
        val layers=p.layers.filter{!it.hidden}
        fun any(test:(CanvasLayer)->Boolean)=layers.any(test)
        return when{
            any{it.kind=="Photo" && it.photo.isBlank()}->"Choose a photo"
            any{it.kind in setOf("Photo collage","Slideshow") && it.photos.isEmpty()}->"Choose your photos"
            any{it.kind=="GIF" && it.gifFile.isBlank()}->"Choose a GIF"
            any{it.kind=="App shortcut" && it.app.isBlank()}->"Choose your apps"
            any{it.kind=="HA control"}->"Choose what to control"
            any{it.kind=="Weather" && (it.latitude.isBlank() || it.longitude.isBlank())}->"Choose your weather location"
            any{it.kind=="Countdown"}->"Choose your date"
            any{it.kind=="Checklist"}->"Write your list"
            layers.all{it.kind in plain} && any{it.kind=="Text"}->"Write your text"
            !access.calendar && any(TapTargets::needsCalendar)->"Connect your calendar"
            !access.music && any{it.kind in media}->"Connect your music player"
            !access.usage && any{it.kind=="Screen time"}->"Allow usage access"
            else->null
        }
    }
    fun access(c:Context)=Access(TapTargets.calendarAllowed(c),Music.allowed(c),UtilityElements.hasUsage(c))
}

/** One clear button per card. Everything else is in the menu. */
@Composable internal fun CardActions(title:String,comparing:String?,add:()->Unit,details:()->Unit,compare:()->Unit,inspect:(()->Unit)?){
    var menu by remember{mutableStateOf(false)}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        if(comparing!=null)OutlinedButton(compare,Modifier.weight(1f).testTag("compare_card_$title"),contentPadding=PaddingValues(6.dp)){
            Text(if(comparing==title)"Cancel comparison" else "Compare with this",fontSize=12.sp,textAlign=TextAlign.Center)
        }else FilledTonalButton(add,Modifier.weight(1f).testTag("add_$title"),contentPadding=PaddingValues(6.dp)){
            Text("Add to home screen",fontSize=12.sp,textAlign=TextAlign.Center)
        }
        Box{
            IconButton({menu=true},Modifier.testTag("more_$title").semantics{contentDescription="More options for $title"}){Text("⋯",fontSize=20.sp)}
            DropdownMenu(menu,{menu=false}){
                DropdownMenuItem({Text("Preview")},{menu=false;details()},Modifier.testTag("detail_$title"))
                if(comparing==null)DropdownMenuItem({Text("Compare")},{menu=false;compare()},Modifier.testTag("compare_card_$title"))
                if(inspect!=null)DropdownMenuItem({Text("Show beside gallery")},{menu=false;inspect()},Modifier.testTag("stage_$title"))
            }
        }
    }
}

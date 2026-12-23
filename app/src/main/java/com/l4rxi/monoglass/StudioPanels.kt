package com.l4rxi.monoglass

import android.content.Context
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

@Composable internal fun Options(items:List<String>,current:String,choose:(String)->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        items.forEach{v->FilterChip(selected=current==v,onClick={choose(v)},label={Text(v)})}
    }
}

@Composable internal fun KitPanel(p:Preset,change:(Preset)->Unit){
    val c=LocalContext.current
    val k=p.kit
    fun update(next:Kit)=change(p.copy(kit=next))
    var open by rememberSaveable(p.id){mutableStateOf(false)}
    OutlinedButton(onClick={open=!open},modifier=Modifier.fillMaxWidth().testTag("stack_controls")){
        Text(if(open)"Close stack and variables" else "Widget stack · "+(1+k.pages.size)+" pages")
    }
    if(!open)return
    val items=remember(p.id){Store(c).presets().filter{it.id!=p.id&&StackEngine.allowed(it)}}
    Text("Page one is this design. Tap up to five saved designs in order. Nested stacks and secondary home controls are excluded.",fontSize=13.sp)
    k.pages.forEachIndexed{i,id->
        val role=when(k.mode){
            "Adaptive"->listOf("Charging","Low battery","Playing").getOrNull(i)
            "Daily modes"->listOf("Work","Evening","Bedtime").getOrNull(i)
            else->null
        }
        if(role!=null)Text(role,style=MaterialTheme.typography.labelLarge)
        Row(Modifier.fillMaxWidth()){
            TextButton(onClick={update(k.copy(pages=k.pages-id))},modifier=Modifier.weight(1f)){
                Text("Remove "+(i+2)+" · "+(items.find{it.id==id}?.name?:"Missing page"))
            }
            fun move(to:Int){
                val pages=k.pages.toMutableList()
                java.util.Collections.swap(pages,i,to)
                update(k.copy(pages=pages))
            }
            TextButton(enabled=i>0,onClick={move(i-1)}){Text("Up")}
            TextButton(enabled=i<k.pages.lastIndex,onClick={move(i+1)}){Text("Down")}
        }
    }
    if(k.pages.size<5)Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())){
        items.filter{it.id !in k.pages}.forEach{item->TextButton(onClick={update(k.copy(pages=k.pages+item.id))}){Text("+ "+item.name)}}
    }
    if(items.isEmpty())Text("Save a second design in Library to add it here.")
    Text("Switch pages",style=MaterialTheme.typography.titleMedium)
    Kit.modes.chunked(2).forEach{pair->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pair.forEach{mode->
                FilterChip(k.mode==mode,{update(k.copy(mode=mode))},{Text(mode)},
                    modifier=Modifier.weight(1f).testTag("stack_mode_"+mode))
            }
        }
    }
    if(k.mode=="Interval"){
        Options(listOf("15","30","60","120","240"),k.minutes.toString()){update(k.copy(minutes=it.toInt()))}
        var minutes by rememberSaveable(k.minutes){mutableStateOf(k.minutes.toString())}
        Row(Modifier.fillMaxWidth()){
            OutlinedTextField(minutes,{minutes=it.filter(Char::isDigit).take(4)},singleLine=true,
                label={Text("Minutes · 15–1440")},modifier=Modifier.weight(1f))
            TextButton(enabled=minutes.toIntOrNull() in 15..1440,onClick={update(k.copy(minutes=minutes.toInt()))}){Text("Set interval")}
        }
    }
    if(k.mode=="Daily modes"){
        val times=k.home.hours
        listOf("Morning","Work","Evening","Bedtime").forEachIndexed{i,label->
            val start=times.getOrNull(i-1)?.plus(1)?:0
            val end=times.getOrNull(i+1)?.minus(1)?:23
            Text("${i+1} · $label · "+times[i].toString().padStart(2,'0')+":00")
            if(start<end)Slider(times[i].toFloat(),{v->
                val next=times.toMutableList()
                next[i]=kotlin.math.round(v).toInt().coerceIn(start,end)
                update(k.copy(home=k.home.copy(hours=next)))
            },valueRange=start.toFloat()..end.toFloat(),steps=end-start-1)
        }
    }
    if(k.mode in listOf("Adaptive","Low battery")){
        Text("Low battery · ${k.home.threshold}%")
        Slider(k.home.threshold.toFloat(),{update(k.copy(home=k.home.copy(threshold=it.toInt())))},valueRange=5f..50f)
    }
    Text(when(k.mode){
        "Daily modes"->"Pages 1–4 follow the times above. Android may delay refreshes."
        "Interval"->"Minutes per page. Android can delay refreshes."
        "Day / night"->"Page two from 6 PM to 7 AM."
        "Low battery"->"Page two at ${k.home.threshold}% battery or below."
        "Charging"->"Page two while charging."
        "Adaptive"->"Page 1 is the default. Charging selects page 2, low battery selects page 3 and playback selects page 4, in that order. Add three saved designs for all triggers."
        "Playing"->"Page two during music playback."
        else->"Tap the indicator to cycle."
    }+" Manual choices override automatic rules for 15 minutes.",fontSize=12.sp)
    Options(Kit.indicators,k.indicator){update(k.copy(indicator=it))}
    if(p.type=="Custom"){
        Text("Shared style · link layers in Edit element")
        Options(Kit.fonts,k.face){update(k.copy(face=it))}
        Options(BlackStyle.ink,k.ink){update(k.copy(ink=it))}
        OutlinedTextField(k.vars,{update(k.copy(vars=it.take(480)))},label={Text("Variables · one per line")},modifier=Modifier.fillMaxWidth())
        Text("Example   free = 100 - storage\nUse {free:1}% in a text layer. Up to 16 variables.",fontSize=12.sp)
    }
}

@Composable internal fun FormulaPanel(l:CanvasLayer,update:(CanvasLayer)->Unit){
    var open by rememberSaveable(l.id){mutableStateOf(false)}
    TextButton(onClick={open=!open},modifier=Modifier.testTag("formula_controls")){Text(if(open)"Hide formulas" else "Formulas and visibility")}
    if(!open)return
    FilterChip(selected=l.linked,onClick={update(l.copy(linked=!l.linked))},label={Text("Use shared color and font")})
    OutlinedTextField(l.condition,{update(l.copy(condition=it.take(120)))},label={Text("Show when · battery <= 20")},modifier=Modifier.fillMaxWidth())
    if(l.kind in listOf("Shape","Progress","Ring"))OutlinedTextField(l.meter,{update(l.copy(meter=it.take(120)))},label={Text("Fill % · 100 - storage")},modifier=Modifier.fillMaxWidth())
    Text("Use battery, storage, ram, playing, progress, hour, minute or your own variables. Text accepts {network}, {elapsed}, {remaining}, {battery}% and {ram:1}%. Blank conditions always show. Invalid conditions hide the layer.",fontSize=12.sp)
}

@Composable internal fun PlayerPanel(){
    val c=LocalContext.current
    val prefs=remember{c.getSharedPreferences("player",0)}
    var current by remember{mutableStateOf(prefs.getString("package","").orEmpty())}
    var open by rememberSaveable{mutableStateOf(false)}
    OutlinedButton(onClick={open=!open},modifier=Modifier.fillMaxWidth()){Text("Preferred music player")}
    if(open){
        val packages=(listOf("",current,"tv.plex.labs.plexamp")+Music.sessions(c).map{it.packageName}).distinct()
        Text("Start playback to list other players. Active playback wins over a paused favorite.",fontSize=13.sp)
        packages.forEach{pkg->
            val label=when(pkg){
                ""->"Automatic"
                "tv.plex.labs.plexamp"->"Plexamp"
                else->runCatching{c.packageManager.getApplicationLabel(c.packageManager.getApplicationInfo(pkg,0)).toString()}.getOrDefault(pkg)
            }
            FilterChip(selected=current==pkg,onClick={current=pkg;prefs.edit().putString("package",pkg).apply();Weather.refreshAll(c)},label={Text(label)})
        }
        TextButton(onClick={c.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Notification access")}
    }
}

internal object StudioChecks {
    fun issues(c:Context,p:Preset)=buildList<String>{
        if(p.kit.pages.isNotEmpty()){
            val ids=Store(c).presets().filter{StackEngine.allowed(it)}.map{it.id}
            if(p.kit.pages.any{it !in ids})add("A stack page is missing or unavailable. Edit the widget stack.")
        }
        if(p.type=="Custom"&&p.layers.none{!it.hidden})add("No visible layers. Unhide a layer in the editor.")
        if(p.type=="Custom"){
            val layouts=if(p.wideAt>0)listOf("Cover" to 1,"Unfolded" to p.wideAt) else listOf("Widget" to 1)
            layouts.forEach{(name,width)->
                val closed=StudioParts.forWidth(p,width,false).layers.filterNot{it.hidden}
                val open=StudioParts.forWidth(p,width,true).layers.filterNot{it.hidden}
                if(closed.isEmpty() && p.layers.any{!it.hidden})add("$name · No visible layers when collapsed.")
                if(open!=closed && (closed.none{it.action=="Toggle details"} || open.none{it.action=="Toggle details"}))
                    add("$name · Add a Details button visible in both states.")
            }
        }
        if(p.type=="Photo" && (p.photo.isBlank()||!File(c.filesDir,p.photo).isFile))add("Choose a photo.")
        p.layers.filterNot{it.hidden}.forEach{l->
            if(l.action=="Open app"&&c.packageManager.getLaunchIntentForPackage(l.app)==null)add("Choose an installed app for "+l.label)
            if(l.action=="Open URL"){
                val uri=android.net.Uri.parse(l.url)
                if(uri.scheme !in listOf("https","http") || uri.host.isNullOrBlank())add("Check link for "+l.label)
            }
            if(l.kind=="Checklist" && UtilityElements.tasks(l.value).isEmpty())add("Add a task to "+l.label)
            if(l.kind=="Button" && l.action=="None")add("Choose a tap action for "+l.label)
            if(l.kind=="HA control" && l.action!="Home Assistant")add("Restore the Home Assistant tap action for "+l.label)
            if((l.kind=="Photo"&&l.photo.isBlank())||listOf(l.photo,l.iconFile,l.fontFile,l.gifFile).any{it.isNotEmpty()&&!File(c.filesDir,it).isFile})add("Replace missing file for "+l.label)
        }
    }.distinct()
}

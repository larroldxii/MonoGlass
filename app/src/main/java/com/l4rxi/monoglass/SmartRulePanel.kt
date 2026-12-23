package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun SmartRulePanel(p:Preset,onChange:(Preset)->Unit){
    val context=LocalContext.current;val rule=p.smart
    var expanded by remember(p.id){mutableStateOf(rule.mode!="Off")}
    TextButton(onClick={expanded=!expanded}){Text(if(expanded)"Hide smart appearance" else "Smart appearance · "+rule.mode)}
    if(!expanded)return
    Card(Modifier.fillMaxWidth()){Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Automatically change this widget",fontWeight=FontWeight.SemiBold)
        val labels=SmartRule.modes
        labels.chunked(2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){row.forEach{m->FilterChip(selected=rule.mode==m,onClick={onChange(p.copy(smart=if(m=="Home / work / night" && rule.mode!=m)rule.copy(mode=m,start=9,end=17) else rule.copy(mode=m)))},label={Text(m)},modifier=Modifier.weight(1f))};repeat(2-row.size){Spacer(Modifier.weight(1f))}}}
        val profiles=rule.mode=="Home / work / night"
        if(profiles)Text("Home uses this widget. Set weekday work hours below. Night takes priority every day.")
        if(profiles || rule.mode in listOf("Time range","Scheduled design","Day and night","Dawn / dusk","Saved styles")){
            Text("Start hour: "+rule.start.toString().padStart(2,'0')+":00")
            Slider(value=rule.start.toFloat(),onValueChange={onChange(p.copy(smart=rule.copy(start=it.toInt())))},valueRange=0f..23f,steps=22)
            Text("End hour: "+rule.end.toString().padStart(2,'0')+":00")
            Slider(value=rule.end.toFloat(),onValueChange={onChange(p.copy(smart=rule.copy(end=it.toInt())))},valueRange=0f..23f,steps=22)
            if(rule.start==rule.end)Text("Choose different start and end hours.")
        }
        when(rule.mode){
            "Wallpaper"->Text("Glass follows the primary wallpaper color on Android 8.1 and newer. Smoke is used if colors are unavailable.")
            "Saved styles"->{
                val names=context.getSharedPreferences("personal_styles_v1",0).all.keys.sorted()
                Text("Night runs from the start hour until the end hour. Missing styles use the original look.")
                if(names.isEmpty())Text("Save a look in Style studio first.")
                for(night in listOf(false,true)){
                    val selected=if(night)rule.nightLook else rule.dayLook
                    Text(if(night)"Night style" else "Day style",fontWeight=FontWeight.Medium)
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        (listOf("")+names).forEach{name->
                            FilterChip(selected==name,{onChange(p.copy(smart=if(night)rule.copy(nightLook=name) else rule.copy(dayLook=name)))},
                                {Text(name.ifEmpty{"Original"})})
                        }
                    }
                }
            }
            "Dawn / dusk"->Text("Obsidian during these hours, Frost for the rest of the day.")
            "Day and night"->Text("Use solid black during these hours and frosted black otherwise.")
            "Album artwork"->Text("Artwork brightness controls the glass and player ink.")
            "Weather finish"->Text("Use the first Weather layer’s forecast to switch between frost, matte, rim and pure black.")
            "Daily light"->Text("Frost at 06:00, matte at 09:00, rim at 17:00 and pure black at 22:00.")
            "Battery colors"->Text("Text gets brighter as the battery falls below 50% and 20%.")
            else->Unit
        }
        if(rule.mode=="Low battery"){Text("At or below "+rule.threshold+"%");Slider(value=rule.threshold.toFloat(),onValueChange={onChange(p.copy(smart=rule.copy(threshold=it.toInt())))},valueRange=5f..100f)}
        if(rule.mode in listOf("Time range","Low battery"))Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){QuickStyles.names.forEach{s->FilterChip(selected=rule.style==s,onClick={onChange(p.copy(smart=rule.copy(style=s)))},label={Text(s)})}}
        if(rule.mode in SmartRule.switches){
            val items=remember(p.id){Store(context).presets().filter{it.id!=p.id&&it.layers.none{l->l.kind in listOf("Checklist","Switch","HA control")}}}
            Text(when(rule.mode){
                "Headphones"->"While a wired, USB or Bluetooth audio output is connected"
                "Rain or snow","Clear skies" -> "Switch based on the first weather location in this design. Set coordinates and fetch weather first."
                "Wi-Fi" -> "Use the selected design while the active network is Wi-Fi."
                "Charging"->"While the battery is charging"
                "Playing music"->"While playing · select a saved music widget"
                "Home / work / night"->"Work design"
                else->"Switch to a saved design during this time"
            })
            if(items.isEmpty())Text("Save another design first. Checklists, switches and smart-home controls cannot be alternate designs.",fontSize=12.sp)
            items.forEach{s->FilterChip(selected=rule.alternate==s.id,onClick={onChange(p.copy(smart=rule.copy(alternate=s.id)))},label={Text(s.name)})}
            if(profiles){
                Text("Night starts · "+rule.nightStart+":00")
                Slider(rule.nightStart.toFloat(),{onChange(p.copy(smart=rule.copy(nightStart=it.toInt())))},valueRange=0f..23f,steps=22)
                Text("Night ends · "+rule.nightEnd+":00")
                Slider(rule.nightEnd.toFloat(),{onChange(p.copy(smart=rule.copy(nightEnd=it.toInt())))},valueRange=0f..23f,steps=22)
                Text("Night design")
                items.forEach{s->FilterChip(selected=rule.night==s.id,onClick={onChange(p.copy(smart=rule.copy(night=s.id)))},label={Text(s.name)})}
            }
        }
        if(rule.mode=="Album artwork" || rule.mode=="Playing music")TextButton(onClick={context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Enable music access")}
        Text("Rules change the installed widget on periodic refresh (roughly every 15 minutes, sometimes later). Wallpaper and saved styles preview the current look.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
    }}
}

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
        labels.chunked(2).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){row.forEach{m->FilterChip(selected=rule.mode==m,onClick={onChange(p.copy(smart=rule.copy(mode=m)))},label={Text(m)},modifier=Modifier.weight(1f))};repeat(2-row.size){Spacer(Modifier.weight(1f))}}}
        if(rule.mode in listOf("Time range","Scheduled design","Day and night")){
            Text("Start hour: "+rule.start.toString().padStart(2,'0')+":00")
            Slider(value=rule.start.toFloat(),onValueChange={onChange(p.copy(smart=rule.copy(start=it.toInt())))},valueRange=0f..23f,steps=22)
            Text("End hour: "+rule.end.toString().padStart(2,'0')+":00")
            Slider(value=rule.end.toFloat(),onValueChange={onChange(p.copy(smart=rule.copy(end=it.toInt())))},valueRange=0f..23f,steps=22)
            if(rule.start==rule.end)Text("Choose different start and end hours.")
        }
        when(rule.mode){
            "Day and night"->Text("Use warm black during these hours and cool frosted glass otherwise.")
            "Wallpaper"->Text("Uses Android’s system accent. Choose wallpaper colors in your phone’s color palette settings.")
            "Battery colors"->Text("Mint above 50%, amber at 21–50%, coral at 20% or below.")
            else->Unit
        }
        if(rule.mode=="Low battery"){Text("At or below "+rule.threshold+"%");Slider(value=rule.threshold.toFloat(),onValueChange={onChange(p.copy(smart=rule.copy(threshold=it.toInt())))},valueRange=5f..100f)}
        if(rule.mode in listOf("Time range","Low battery"))Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){QuickStyles.names.forEach{s->FilterChip(selected=rule.style==s,onClick={onChange(p.copy(smart=rule.copy(style=s)))},label={Text(s)})}}
        if(rule.mode=="Scheduled design"){
            val items=remember(p.id){Store(context).presets().filter{it.id!=p.id&&it.layers.none{l->l.kind in listOf("Checklist","Switch","HA control")}}}
            Text("Switch to a saved design during this time")
            if(items.isEmpty())Text("Save another design first. Checklists, switches and smart-home controls cannot be alternate designs.",fontSize=12.sp)
            items.forEach{s->FilterChip(selected=rule.alternate==s.id,onClick={onChange(p.copy(smart=rule.copy(alternate=s.id)))},label={Text(s.name)})}
        }
        if(rule.mode=="Album artwork")TextButton(onClick={context.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}){Text("Enable music access")}
        Text("Rules change the installed widget on periodic refresh (roughly every 15 minutes, sometimes later). The editor keeps the original design.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
    }}
}

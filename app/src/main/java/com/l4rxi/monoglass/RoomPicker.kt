package com.l4rxi.monoglass

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONArray

internal data class RoomEntity(val id:String,val name:String,val room:String,val device:String,val status:String,val options:List<String>){
    fun bind(layer:CanvasLayer)=layer.copy(value=id,action="Home Assistant",
        option=layer.option.takeIf{it in options}?:options.first())
    companion object{
        // Fixed read-only projection. No user input or entity names are interpolated into the template.
        const val query="""[
{% for s in states if s.domain in ['light','switch','scene','script','sensor'] %}
{% set d = device_id(s.entity_id) %}
{{ dict(entity_id=s.entity_id, state=s.state, room=area_name(s.entity_id) or '',
device=(device_attr(d,'name_by_user') or device_attr(d,'name') or '') if d else '',
attributes=dict(friendly_name=s.name, device_class=s.attributes.get('device_class',''),
supported_color_modes=s.attributes.get('supported_color_modes',[]))) | to_json }}{% if not loop.last %},{% endif %}
{% endfor %}]"""
        fun parse(raw:String):List<RoomEntity>{
            val rows=JSONArray(raw)
            return buildList<RoomEntity>{
                for(i in 0 until rows.length()){
                    val o=rows.optJSONObject(i)?:continue
                    val id=o.optString("entity_id")
                    if(id.length>160 || !id.matches(Regex("[a-z_]+\\.[a-z0-9_]+")))continue
                    val a=o.optJSONObject("attributes")
                    val options:List<String> =when(id.substringBefore('.')){
                        "light"->buildList{
                            add("Toggle light")
                            val modes=a?.optJSONArray("supported_color_modes")
                            val list=(0 until (modes?.length()?:0)).map{modes?.optString(it)}
                            if(list.isEmpty() || list.any{it!="onoff"})add("Brightness")
                            if(list.any{it in listOf("hs","xy","rgb","rgbw","rgbww")})add("Light color")
                        }
                        "switch"->listOf("Toggle switch")
                        "scene"->listOf("Activate scene")
                        "script"->listOf("Run script")
                        "sensor"->when(a?.optString("device_class")){
                            "temperature"->listOf("Temperature","Sensor")
                            "humidity"->listOf("Humidity","Sensor")
                            else->listOf("Sensor")
                        }
                        else->continue
                    }
                    add(RoomEntity(id,a?.optString("friendly_name").orEmpty().take(90).ifBlank{id},
                        o.optString("room").take(90).ifBlank{"Unassigned"},o.optString("device").take(90),
                        o.optString("state").take(40),options))
                }
            }.distinctBy{it.id}.sortedWith(compareBy({it.room},{it.device},{it.name}))
        }
    }
}

@Composable internal fun RoomPicker(layer:CanvasLayer,update:(CanvasLayer)->Unit){
    val c=LocalContext.current
    var open by remember(layer.id){mutableStateOf(false)}
    OutlinedButton(onClick={open=true},modifier=Modifier.testTag("browse_entities")){Text("Browse rooms and devices")}
    if(!open)return
    var rows by remember{mutableStateOf(emptyList<RoomEntity>())}
    var room by remember{mutableStateOf("All rooms")}
    var device by remember{mutableStateOf("All devices")}
    var search by remember{mutableStateOf("")}
    var status by remember{mutableStateOf("Loading…")}
    var attempt by remember{mutableIntStateOf(0)}
    val active=foregroundPreview()
    LaunchedEffect(attempt,active){
        if(!active)return@LaunchedEffect
        if(!HomeAssistant.configured(c)){status="Save a Home Assistant connection first.";return@LaunchedEffect}
        while(true){
            val result=withContext(Dispatchers.IO){runCatching{HomeAssistant.discover(c)}}
            rows=result.getOrDefault(emptyList())
            status=when{
                result.isFailure->"Couldn’t load devices. Test your connection."
                rows.isEmpty()->"No supported entities found."
                rows.all{it.room=="Unassigned"}->"No room information. Search by name or ID."
                else->"Live · updates every 30 seconds"
            }
            if(result.isFailure)break
            delay(30000)
        }
    }
    val matches=remember(rows,room){rows.filter{room=="All rooms" || it.room==room}}
    val visible=remember(matches,search,device){matches.filter{
        (device=="All devices" || device==it.device) &&
            listOf(it.id,it.name,it.room,it.device).any{v->v.contains(search.trim(),true)}
    }}
    AlertDialog(onDismissRequest={open=false},title={Text("Choose an entity")},text={
        LazyColumn(Modifier.fillMaxWidth().heightIn(max=460.dp)){
            item{
                OutlinedTextField(search,{search=it},label={Text("Search rooms, devices or IDs")},singleLine=true)
                Text(status,style=MaterialTheme.typography.bodySmall)
                Options(listOf("All rooms")+rows.map{it.room}.distinct(),room){room=it;device="All devices"}
                val devices=matches.map{it.device}.filter{it.isNotBlank()}.distinct()
                if(devices.isNotEmpty())Options(listOf("All devices")+devices,device){device=it}
                if(rows.isNotEmpty() && visible.isEmpty())Text("No matches")
            }
            items(visible,key={it.id}){item->
                Column(Modifier.fillMaxWidth().clickable{update(item.bind(layer));open=false}.padding(vertical=10.dp)){
                    Text(item.name+" · "+item.status,style=MaterialTheme.typography.titleSmall)
                    Text(listOf(item.room,item.device,item.id).filter{it.isNotBlank()}.joinToString(" · "),style=MaterialTheme.typography.bodySmall)
                }
                HorizontalDivider()
            }
        }
    },confirmButton={TextButton(onClick={open=false}){Text("Close")}},
        dismissButton={TextButton(onClick={attempt++;status="Loading…"}){Text("Refresh")}})
}

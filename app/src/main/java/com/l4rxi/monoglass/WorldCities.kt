package com.l4rxi.monoglass

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Cities for world clocks. A clock keeps its time zone in option and, for other cities in that zone, a name in value. */
internal object WorldCities {
    private val region=Regex("(Africa|America|Antarctica|Arctic|Asia|Atlantic|Australia|Europe|Indian|Pacific)/.+")
    private val zones by lazy{ZoneId.getAvailableZoneIds().filter{region.matches(it)}.sortedBy{zoneCity(it)}}
    fun zoneCity(zone:String)=zone.substringAfterLast('/').replace('_',' ')
    fun name(l:CanvasLayer)=l.value.takeIf{it.isNotBlank() && it!="Your text"}?:zoneCity(l.option)
    /** Cities that name a time zone. These need no connection. */
    fun matches(query:String,limit:Int=6):List<String>{
        val text=query.trim()
        if(text.length<2)return emptyList()
        val found=zones.filter{zoneCity(it).contains(text,true)}
        return (found.filter{zoneCity(it).startsWith(text,true)}+found).distinct().take(limit)
    }
    /** Also renames a separate text label that still shows the earlier city. */
    fun set(p:Preset,id:String,zone:String,city:String):Preset{
        val old=p.layers.find{it.id==id && it.kind=="World clock"}?:return p
        val before=name(old)
        val next=old.copy(option=zone,value=if(city.isBlank() || city==zoneCity(zone))"" else city.take(60))
        val only=p.layers.count{it.kind=="World clock" && name(it)==before}==1
        return p.copy(layers=p.layers.map{l->
            when{
                l.id==id->next
                only && l.kind=="Text" && l.value.equals(before,true)->l.copy(value=name(next).let{if(l.value==before.uppercase())it.uppercase() else it})
                else->l
            }
        })
    }
}

@Composable internal fun CityPicker(layer:CanvasLayer,set:(zone:String,city:String)->Unit){
    val scope=rememberCoroutineScope()
    val focus=LocalFocusManager.current
    val apply by rememberUpdatedState(set)
    var query by rememberSaveable(layer.id){mutableStateOf("")}
    var found by remember(layer.id){mutableStateOf<List<Place>>(emptyList())}
    var message by remember(layer.id){mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    fun pick(zone:String,city:String){
        focus.clearFocus()
        query="";found=emptyList();message=""
        apply(zone,city)
    }
    fun search(){
        if(busy || query.trim().length<2)return
        focus.clearFocus()
        busy=true
        message="Searching…"
        scope.launch{
            try{
                found=withContext(Dispatchers.IO){Places.search(query)}.filter{it.zone.isNotBlank()}
                message=if(found.isEmpty())"No matching cities. Check the spelling." else ""
            }catch(e:CancellationException){throw e}
            catch(_:Exception){found=emptyList();message="Could not search. Check your connection and try again."}
            finally{busy=false}
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("Showing "+WorldCities.name(layer),style=MaterialTheme.typography.bodyMedium,modifier=Modifier.testTag("clock_city"))
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(query,{query=it.take(80);found=emptyList();message=""},label={Text("Find a city")},singleLine=true,
                keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={search()}),
                modifier=Modifier.weight(1f).testTag("city_search"))
            Button(enabled=!busy && query.trim().length>=2,onClick={search()}){Text("Search")}
        }
        if(found.isNotEmpty())found.forEach{place->
            TextButton({pick(place.zone,place.name.substringBefore(','))},Modifier.fillMaxWidth()){Text(place.name,Modifier.fillMaxWidth())}
        }else WorldCities.matches(query).forEach{zone->
            TextButton({pick(zone,"")},Modifier.fillMaxWidth().testTag("city_$zone")){
                Text(WorldCities.zoneCity(zone)+" · "+UtilityElements.time(zone,Instant.now(),HourStyle.is24(androidx.compose.ui.platform.LocalContext.current)),Modifier.fillMaxWidth())
            }
        }
        if(message.isNotEmpty())Text(message,style=MaterialTheme.typography.bodySmall)
        if(query.isBlank())Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            UtilityElements.zones.forEach{zone->
                FilterChip(layer.option==zone && WorldCities.name(layer)==WorldCities.zoneCity(zone),{pick(zone,"")},{Text(WorldCities.zoneCity(zone))})
            }
        }else Text("Search looks up cities worldwide with Open-Meteo.",style=MaterialTheme.typography.bodySmall)
    }
}

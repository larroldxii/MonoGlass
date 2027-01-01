package com.l4rxi.monoglass

import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

internal data class Place(val name:String,val latitude:String,val longitude:String,val zone:String="")

internal object Places {
    private fun prefs(c:Context)=c.getSharedPreferences("weather_places",0)
    private fun key(lat:String,lon:String)="name:${lat.trim()},${lon.trim()}"
    /** Names stay on this device. Designs only store coordinates, and shared copies drop those too. */
    fun remember(c:Context,place:Place){
        prefs(c).edit().putString(key(place.latitude,place.longitude),place.name)
            .putString("latitude",place.latitude).putString("longitude",place.longitude).apply()
    }
    fun name(c:Context,lat:String,lon:String)=prefs(c).getString(key(lat,lon),null)
    fun last(c:Context):Pair<String,String>?{
        val lat=prefs(c).getString("latitude",null)?:return null
        return lat to (prefs(c).getString("longitude",null)?:return null)
    }
    fun fill(p:Preset,place:Pair<String,String>?):Preset=if(place==null)p else p.copy(layers=p.layers.map{
        if(it.kind=="Weather" && it.latitude.isBlank() && it.longitude.isBlank())it.copy(latitude=place.first,longitude=place.second) else it
    })
    fun parse(root:JSONObject):List<Place>{
        val rows=root.optJSONArray("results")?:return emptyList()
        return (0 until rows.length()).mapNotNull{i->
            val row=rows.optJSONObject(i)?:return@mapNotNull null
            val lat=row.optDouble("latitude")
            val lon=row.optDouble("longitude")
            if(lat !in -90.0..90.0 || lon !in -180.0..180.0)return@mapNotNull null
            val name=listOf("name","admin1","country").map{row.optString(it)}.filter{it.isNotBlank()}.distinct().joinToString()
            if(name.isBlank())null
            else Place(name.take(120),String.format(Locale.ROOT,"%.4f",lat),String.format(Locale.ROOT,"%.4f",lon),row.optString("timezone"))
        }.distinct()
    }
    fun search(query:String):List<Place>{
        val url="https://geocoding-api.open-meteo.com/v1/search?count=6&format=json&language="+
            URLEncoder.encode(Locale.getDefault().language,"UTF-8")+"&name="+URLEncoder.encode(query.trim(),"UTF-8")
        val conn=URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout=6000
        conn.readTimeout=6000
        try{
            check(conn.responseCode==200)
            return parse(JSONObject(conn.inputStream.bufferedReader().use{it.readText()}))
        }finally{conn.disconnect()}
    }
}

@Composable internal fun WeatherPlaceFields(latitude:String,longitude:String,set:(String,String)->Unit){
    val c=LocalContext.current
    val scope=rememberCoroutineScope()
    val focus=LocalFocusManager.current
    val apply by rememberUpdatedState(set)
    var query by rememberSaveable{mutableStateOf("")}
    var results by remember{mutableStateOf<List<Place>>(emptyList())}
    var message by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var manual by rememberSaveable{mutableStateOf(false)}
    val name=remember(latitude,longitude){Places.name(c,latitude,longitude)}
    fun search(){
        if(busy || query.trim().length<2)return
        focus.clearFocus()
        busy=true
        message="Searching…"
        scope.launch{
            try{
                results=withContext(Dispatchers.IO){Places.search(query)}
                message=if(results.isEmpty())"No matching places. Check the spelling." else ""
            }catch(e:CancellationException){throw e}
            catch(_:Exception){
                results=emptyList()
                message="Could not search. Check your connection and try again."
            }finally{busy=false}
        }
    }
    fun fetch(lat:String,lon:String,place:Place?){
        message="Fetching weather…"
        Weather.request(c,CanvasLayer.create("Weather").copy(latitude=lat,longitude=lon)){ok->
            if(ok && place==null)Places.remember(c,Place(Places.name(c,lat,lon)?:"$lat, $lon",lat,lon))
            message=if(ok)"Weather updated" else "Weather unavailable. Check the location and your connection."
        }
    }
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text(if(latitude.isBlank() || longitude.isBlank())"No location set" else "Showing "+(name?:"$latitude, $longitude"),
            style=MaterialTheme.typography.bodyMedium,modifier=Modifier.testTag("weather_place"))
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedTextField(query,{query=it.take(80)},label={Text("City or postal code")},singleLine=true,
                keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={search()}),
                modifier=Modifier.weight(1f).testTag("weather_city"))
            Button(enabled=!busy && query.trim().length>=2,onClick={search()}){Text("Search")}
        }
        results.forEach{place->
            TextButton(onClick={
                Places.remember(c,place)
                apply(place.latitude,place.longitude)
                results=emptyList()
                query=""
                fetch(place.latitude,place.longitude,place)
            },modifier=Modifier.fillMaxWidth()){Text(place.name,Modifier.fillMaxWidth())}
        }
        if(message.isNotEmpty())Text(message,style=MaterialTheme.typography.bodySmall)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            OutlinedButton(enabled=latitude.isNotBlank() && longitude.isNotBlank(),onClick={fetch(latitude,longitude,null)}){Text("Update weather")}
            TextButton(onClick={manual=!manual},modifier=Modifier.testTag("weather_manual")){Text(if(manual)"Hide coordinates" else "Enter coordinates")}
        }
        if(manual){
            OutlinedTextField(latitude,{apply(it.take(24),longitude)},label={Text("Latitude")},singleLine=true,modifier=Modifier.fillMaxWidth())
            OutlinedTextField(longitude,{apply(latitude,it.take(24))},label={Text("Longitude")},singleLine=true,modifier=Modifier.fillMaxWidth())
        }
        var unit by remember{mutableStateOf(Units.choice(c))}
        Text("Units for all weather widgets",style=MaterialTheme.typography.bodyMedium)
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Units.choices.forEach{choice->
                FilterChip(unit==choice,{
                    unit=choice
                    Units.choose(c,choice)
                    Weather.redraw(c)
                },{Text(choice)},modifier=Modifier.testTag("units_$choice"))
            }
        }
        Text("New weather widgets start with your last location. Searches and coordinates are sent to Open-Meteo.",
            style=MaterialTheme.typography.bodySmall)
    }
}

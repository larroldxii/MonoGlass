package com.l4rxi.monoglass

import android.content.Context
import android.provider.CalendarContract
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Which calendars widgets read and the day weeks start on. Shared by every widget on this phone. */
internal object CalendarOptions {
    class Source(val id:Long,val name:String,val account:String)
    val starts=listOf("Automatic","Sunday","Monday","Saturday")
    private fun prefs(c:Context)=c.getSharedPreferences("calendar_options",0)

    fun start(choice:String,locale:Locale=Locale.getDefault()):DayOfWeek=
        runCatching{DayOfWeek.valueOf(choice.uppercase(Locale.ROOT))}.getOrElse{WeekFields.of(locale).firstDayOfWeek}
    fun startChoice(c:Context)=prefs(c).getString("start",null)?.takeIf{it in starts}?:starts.first()
    fun start(c:Context)=start(startChoice(c))
    fun chooseStart(c:Context,choice:String)=prefs(c).edit().putString("start",choice).apply()

    /** Left-out calendars are stored, so a calendar added later shows up without another visit here. */
    fun hidden(c:Context):Set<Long> = prefs(c).getStringSet("hidden",null).orEmpty().mapNotNull{it.toLongOrNull()}.toSet()
    fun hide(c:Context,ids:Set<Long>)=prefs(c).edit().putStringSet("hidden",ids.map{it.toString()}.toSet()).apply()
    /** A query condition that keeps calendars turned off in the calendar app, or here, out of the result. */
    fun filter(hidden:Set<Long>)="visible=1"+if(hidden.isEmpty())"" else
        " AND ${CalendarContract.Instances.CALENDAR_ID} NOT IN (${hidden.sorted().joinToString(",")})"
    fun filter(c:Context)=filter(hidden(c))

    fun sources(c:Context):List<Source>{
        if(!TapTargets.calendarAllowed(c))return emptyList()
        val columns=arrayOf(CalendarContract.Calendars._ID,CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,CalendarContract.Calendars.ACCOUNT_NAME)
        return runCatching{
            buildList{
                c.contentResolver.query(CalendarContract.Calendars.CONTENT_URI,columns,"visible=1",null,
                    CalendarContract.Calendars.ACCOUNT_NAME+","+CalendarContract.Calendars.CALENDAR_DISPLAY_NAME)?.use{
                    while(it.moveToNext())add(Source(it.getLong(0),it.getString(1)?:"Calendar",it.getString(2).orEmpty()))
                }
            }
        }.getOrDefault(emptyList())
    }
}

@Composable internal fun WeekStartPicker(){
    val c=LocalContext.current
    var start by remember{mutableStateOf(CalendarOptions.startChoice(c))}
    Text("Week starts on",style=MaterialTheme.typography.bodyMedium)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        CalendarOptions.starts.forEach{choice->
            FilterChip(start==choice,{
                start=choice
                CalendarOptions.chooseStart(c,choice)
                Weather.redraw(c)
            },{Text(choice)},modifier=Modifier.testTag("week_$choice"))
        }
    }
}

/** [refresh] changes after the permission answer, so the list loads as soon as access is allowed. */
@Composable internal fun CalendarChoices(refresh:Int=0){
    val c=LocalContext.current
    val active=foregroundPreview()
    var sources by remember{mutableStateOf<List<CalendarOptions.Source>>(emptyList())}
    var hidden by remember{mutableStateOf(CalendarOptions.hidden(c))}
    val allowed=remember(active,refresh){TapTargets.calendarAllowed(c)}
    LaunchedEffect(active,allowed,refresh){
        if(active)sources=withContext(Dispatchers.IO){CalendarOptions.sources(c)}
    }
    if(!allowed)return
    Text("Calendars shown",style=MaterialTheme.typography.bodyMedium)
    if(sources.isEmpty())Text("No calendars are turned on in your calendar app.",style=MaterialTheme.typography.bodySmall)
    sources.forEach{source->
        val shown=source.id !in hidden
        Row(Modifier.fillMaxWidth().toggleable(shown,role=Role.Checkbox){on->
            hidden=if(on)hidden-source.id else hidden+source.id
            CalendarOptions.hide(c,hidden)
            Weather.redraw(c)
        }.heightIn(min=48.dp).testTag("calendar_${source.id}"),verticalAlignment=Alignment.CenterVertically){
            Checkbox(shown,null)
            Column(Modifier.padding(start=12.dp)){
                Text(source.name,maxLines=1,overflow=TextOverflow.Ellipsis)
                if(source.account.isNotBlank() && source.account!=source.name)Text(source.account,maxLines=1,
                    overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)
            }
        }
    }
    Text("Applies to every MonoGlass widget. Calendars turned off in your calendar app stay hidden.",style=MaterialTheme.typography.bodySmall)
}

/** The calendar settings that matter for one layer. */
@Composable internal fun CalendarFields(layer:CanvasLayer,refresh:Int=0){
    if(layer.kind=="Calendar" && layer.option!="Week")WeekStartPicker()
    if(layer.kind=="Agenda" || layer.option in listOf("Week agenda","Agenda switch"))CalendarChoices(refresh)
}

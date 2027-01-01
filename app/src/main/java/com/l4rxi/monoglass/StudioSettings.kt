package com.l4rxi.monoglass

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** The Settings page: a short list of sections, each opening a page of its own. Search looks through all of them. */
internal object SettingsIndex {
    class Section(val name:String,val icon:String,val about:String)
    val sections=listOf(
        Section("Appearance","Moon","Theme, accent, gallery and motion"),
        Section("Widgets","Grid","Fold display, lock screen and battery"),
        Section("Calendar","Calendar","Calendars shown and week start"),
        Section("Music and home","Music","Preferred player and Home Assistant"),
        Section("Backups","Cloud","Back up, restore and import"),
        Section("Updates","Arrow","Version, release notes and alerts"),
        Section("Help","Heart","Getting started and widget health"),
        Section("Advanced","Settings","Files, performance and diagnostics")
    )
    /** Each setting and the words that find it, in the order they are shown. */
    val items=listOf(
        "theme" to "Appearance theme amoled graphite obsidian dark black",
        "accent" to "Appearance theme accent gray color",
        "look" to "Appearance preview wallpaper default style gallery density adaptive contrast reduce motion animation",
        "display" to "Widgets fold display cover unfolded",
        "lock" to "Widgets lock screen preview setup quiet lockstar",
        "saver" to "Widgets battery saver charging power refresh",
        "accessory" to "Widgets bluetooth accessory battery devices headphones",
        "calendar" to "Calendar calendars shown events agenda week start starts sunday monday saturday",
        "player" to "Music and home music player spotify plexamp media access",
        "home" to "Music and home home assistant lights switches",
        "archive" to "Backups backup & restore export zip import archive",
        "daily" to "Backups daily backup charging",
        "folder" to "Backups local backup folder recovery restore versions",
        "update" to "Updates software update notifications alerts github release history install download version",
        "tutorial" to "Help tutorial getting started",
        "health" to "Help widget health repair",
        "files" to "Advanced storage imports files delete cleanup photos",
        "performance" to "Advanced widget performance metrics rendering failures",
        "diagnostics" to "Advanced widget placement diagnostics log"
    )
    fun section(words:String)=sections.first{words.startsWith(it.name)}.name
    fun inside(name:String)=items.filter{section(it.second)==name}.map{it.first}
    fun find(query:String):List<String>{
        val words=query.lowercase().split(" ").filter{it.isNotBlank()}
        if(words.isEmpty())return emptyList()
        return items.filter{(_,text)->words.all{it in text.lowercase()}}.map{it.first}
    }
}

internal class SettingsActions(
    val theme:(String)->Unit,val tutorial:()->Unit,val health:()->Unit,val diagnostics:()->Unit,
    val backup:()->Unit,val restore:()->Unit,val recovered:()->Unit
)

@Composable internal fun SettingsPage(section:String,draft:Preset,theme:String,preferences:StudioPreferences,busy:Boolean,
    actions:SettingsActions,open:(String)->Unit){
    if(section.isNotEmpty()){
        SettingsIndex.inside(section).forEach{SettingsItem(it,draft,theme,preferences,busy,actions)}
        return
    }
    var query by rememberSaveable{mutableStateOf("")}
    OutlinedTextField(query,{query=it.take(64)},label={Text("Search settings")},singleLine=true,
        modifier=Modifier.fillMaxWidth().testTag("settings_search"),trailingIcon={if(query.isNotEmpty())TextButton({query=""}){Text("Clear")}})
    if(query.isBlank()){
        Surface(shape=RoundedCornerShape(22.dp)){
            Column{SettingsIndex.sections.forEach{SettingsRow(it){open(it.name)}}}
        }
        return
    }
    val found=SettingsIndex.find(query)
    if(found.isEmpty())Text("No matching settings")
    SettingsIndex.sections.forEach{group->
        val items=SettingsIndex.inside(group.name).filter{it in found}
        if(items.isNotEmpty()){
            Text(group.name,color=MaterialTheme.colorScheme.secondary)
            items.forEach{SettingsItem(it,draft,theme,preferences,busy,actions)}
        }
    }
}

@Composable private fun SettingsRow(section:SettingsIndex.Section,open:()->Unit){
    Row(Modifier.fillMaxWidth().clickable(role=Role.Button,onClick=open).heightIn(min=64.dp).padding(horizontal=16.dp,vertical=10.dp)
        .testTag("settings_"+section.name),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalAlignment=Alignment.CenterVertically){
        StudioIcon(section.icon)
        Column(Modifier.weight(1f)){
            Text(section.name)
            Text(section.about,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary,
                maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Text("›")
    }
}

@Composable private fun SettingsItem(name:String,draft:Preset,theme:String,preferences:StudioPreferences,busy:Boolean,actions:SettingsActions){
    when(name){
        "theme"->ThemeChoices(theme,actions.theme)
        "accent"->{
            AccentChooser(preferences,if(theme=="Follow system"){if(isSystemInDarkTheme())"Obsidian" else "Light"}else theme)
            Note("Choose a gray tone for app controls. Saved widgets keep their appearance.")
        }
        "look"->AppearancePanel()
        "display"->DisplayChoice()
        "lock"->LockPreview(Preset(),settings=true)
        "saver"->SaverOption()
        "accessory"->AccessoryPicker()
        "calendar"->CalendarSettings()
        "player"->PlayerPanel()
        "home"->HomeAssistantButton()
        "archive"->{
            Text("Backup and restore",style=MaterialTheme.typography.titleMedium)
            Note("Back up designs, drafts, folders, personal styles, theme and imported assets. Restore adds copies. Recently deleted designs, home screen placement and Home Assistant credentials stay on this phone.")
            Button(enabled=!busy,onClick=actions.backup,modifier=Modifier.fillMaxWidth()){Text("Create backup")}
            OutlinedButton(enabled=!busy,onClick=actions.restore,modifier=Modifier.fillMaxWidth()){Text("Restore / import archive")}
        }
        "daily"->DailyBackupOption()
        "folder"->{FolderBackupPanel();RecoveryPanel(actions.recovered)}
        "update"->UpdatePanel()
        "tutorial"->OutlinedButton(onClick=actions.tutorial,modifier=Modifier.fillMaxWidth()){Text("Getting started")}
        "health"->OutlinedButton(onClick=actions.health,modifier=Modifier.fillMaxWidth().testTag("open_health")){Text("Widget health")}
        "files"->AssetStorage(draft)
        "performance"->WidgetHealth.performance(LocalContext.current)
        "diagnostics"->OutlinedButton(onClick=actions.diagnostics,modifier=Modifier.fillMaxWidth()){Text("Widget placement diagnostics")}
    }
}

@Composable private fun Note(text:String)=Text(text,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.secondary)

@Composable private fun ThemeChoices(theme:String,choose:(String)->Unit){
    Text("Studio theme",style=MaterialTheme.typography.titleMedium)
    listOf("Obsidian","Graphite","AMOLED").forEach{t->
        val selected=t==theme || t=="Obsidian" && theme !in listOf("Graphite","AMOLED")
        Row(Modifier.fillMaxWidth().selectable(selected,role=Role.RadioButton){choose(t)}.heightIn(min=48.dp),
            verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(32.dp).background(studioColors(t,"Theme").background,RoundedCornerShape(9.dp))
                .border(1.dp,MaterialTheme.colorScheme.outlineVariant,RoundedCornerShape(9.dp)))
            Text(if(t=="Obsidian")"Dark · Obsidian" else t,Modifier.weight(1f).padding(start=12.dp))
            RadioButton(selected,null)
        }
    }
}

@Composable private fun CalendarSettings(){
    val c=LocalContext.current
    var refresh by remember{mutableIntStateOf(0)}
    val active=foregroundPreview()
    val allowed=remember(refresh,active){TapTargets.calendarAllowed(c)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){refresh++;Weather.refreshAll(c)}
    WeekStartPicker()
    if(!allowed){
        Note("Connect your calendar to choose which calendars widgets show. Events stay on this device.")
        OutlinedButton({permission.launch(Manifest.permission.READ_CALENDAR)}){Text("Connect calendar")}
    }
    CalendarChoices(refresh)
}

@Composable private fun HomeAssistantButton(){
    val c=LocalContext.current
    OutlinedButton({c.startActivity(Intent(c,HomeAssistantActivity::class.java).putExtra("settings",true))},
        Modifier.fillMaxWidth()){Text("Home Assistant connection")}
}

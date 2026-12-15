package com.l4rxi.monoglass

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.*
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.BitmapFactory
import android.media.MediaMetadata
import org.json.JSONObject
import java.io.File
import java.util.UUID
import kotlinx.coroutines.delay

private val Ink=Color(0xFF101012)
private val Panel=Color(0xFF1C1C20)
private val Soft=Color(0xFF9C9CA4)
private val White=Color(0xFFF0F0F2)
private val palette=darkColorScheme(primary=White,onPrimary=Ink,background=Ink,onBackground=White,surface=Panel,onSurface=White,secondary=Soft,outline=Color(0xFF55555C))

class MainActivity:ComponentActivity(){
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);val id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID); val configuring=intent.action==AppWidgetManager.ACTION_APPWIDGET_CONFIGURE; if(configuring)setResult(Activity.RESULT_CANCELED); if(configuring&&id==AppWidgetManager.INVALID_APPWIDGET_ID){finish();return};setContent{MaterialTheme(colorScheme=palette){Surface(color=Ink,modifier=Modifier.fillMaxSize()){Studio(id,configuring)}}}}
    @Composable private fun Studio(widgetId:Int,configuring:Boolean){
        val store=remember{Store(this)}; var saved by remember{mutableStateOf(store.presets())}; var draft by remember{mutableStateOf(if(widgetId>=0)store.widget(widgetId)?:Preset() else Preset())}; var screen by remember{mutableStateOf(if(widgetId>=0)"editor" else "home")};var chooseApps by remember{mutableStateOf(false)}; var notice by remember{mutableStateOf("")}
        fun save(){store.save(draft); saved=store.presets(); if(widgetId>=0){store.bind(widgetId,draft); GlassWidget.render(this,widgetId); Weather.refreshAll(this);if(configuring){setResult(Activity.RESULT_OK,Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId));finish()}else notice="Home widget updated"} else notice="Preset saved"}
        fun pin(){store.save(draft);saved=store.presets(); val m=AppWidgetManager.getInstance(this); if(!m.isRequestPinAppWidgetSupported){notice="Long-press your home screen → Widgets → MonoGlass";return};val i=Intent(this,WidgetActions::class.java).putExtra("action","pin").putExtra("preset",draft.id).setData(Uri.parse("monoglass://pin/${draft.id}")); val callback=PendingIntent.getBroadcast(this,0,i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE); val extras=Bundle().apply{putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW,GlassWidget.views(this@MainActivity,-1,draft))}; if(!m.requestPinAppWidget(ComponentName(this,GlassWidget::class.java),extras,callback))notice="Launcher declined the request" else notice="Confirm on your launcher"}
        val photo=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)runCatching{store.copyPhoto(uri)}.onSuccess{draft=draft.copy(photo=it)}.onFailure{notice="Could not load photo"}}
        val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->if(uri!=null)runCatching{contentResolver.openOutputStream(uri)?.use{it.write(draft.json().toString(2).toByteArray())}?:error("No output")}.onSuccess{notice="Preset exported (photo file not included)"}.onFailure{notice="Export failed"}}
        val import=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)runCatching{val raw=contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()}?:error("No input");require(raw.length<100000);Preset.parse(JSONObject(raw)).copy(id=UUID.randomUUID().toString(),photo="")}.onSuccess{draft=it;screen="editor";notice="Imported; select any photo again"}.onFailure{notice="Invalid preset JSON"}}
        val scroll=rememberScrollState()
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().verticalScroll(scroll).padding(horizontal=20.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
                if(screen=="editor"&&widgetId<0)TextButton(onClick={screen="home"}){Text("‹ Home")}
                Column(Modifier.weight(1f)){Text("MonoGlass",fontSize=28.sp,fontWeight=FontWeight.SemiBold);Text(if(screen=="editor")"WIDGET STUDIO" else "YOUR HOME, YOUR STYLE",fontSize=10.sp,letterSpacing=2.sp,color=Soft)}
                Text("0.1",color=Soft,fontSize=12.sp)
            }
            if(screen=="home"){
                Text("Create",fontSize=21.sp,fontWeight=FontWeight.Medium)
                Preset.types.chunked(2).forEach{ row->Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth()){row.forEach{type->Card(onClick={draft=newPreset(type);screen="editor"},modifier=Modifier.weight(1f),colors=CardDefaults.cardColors(containerColor=Panel)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text(symbol(type),fontSize=26.sp);Text(type,fontWeight=FontWeight.Medium);Text("Customize",fontSize=12.sp,color=Soft)}}};if(row.size==1)Spacer(Modifier.weight(1f))}}
                HorizontalDivider(color=Color(0xFF303034));Row(verticalAlignment=Alignment.CenterVertically){Text("My presets",fontSize=21.sp,modifier=Modifier.weight(1f));TextButton(onClick={import.launch(arrayOf("application/json","text/plain","application/octet-stream"))}){Text("Import")}}
                if(saved.isEmpty())Text("Your saved widgets will appear here.",color=Soft)
                saved.forEach{p->Card(colors=CardDefaults.cardColors(containerColor=Panel)){Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f).clickable{draft=p;screen="editor"}){Text(p.name,fontWeight=FontWeight.Medium);Text(p.type,color=Soft,fontSize=12.sp)};TextButton(onClick={draft=p;screen="editor"}){Text("Edit")};TextButton(onClick={store.delete(p.id);saved=store.presets()}){Text("Delete")}}}}
            }else{
                if(configuring&&saved.isNotEmpty()){Text("Use a saved preset",color=Soft);Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){saved.forEach{p->AssistChip(onClick={draft=p},label={Text(p.name)})}}}
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){Preset.types.forEach{t->FilterChip(selected=draft.type==t,onClick={draft=if(t=="Weather")draft.copy(type=t,title="41.8781",subtitle="-87.6298")else draft.copy(type=t)},label={Text(t)})}}
                Text("LIVE PREVIEW",fontSize=11.sp,letterSpacing=2.sp,color=Soft);Preview(draft)
                OutlinedTextField(draft.name,{draft=draft.copy(name=it.take(80))},label={Text("Preset name")},singleLine=true,modifier=Modifier.fillMaxWidth())
                when(draft.type){
                    "Photo"->OutlinedButton(onClick={photo.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text("Choose photo")}
                    "Apps"->{OutlinedButton(onClick={chooseApps=true},modifier=Modifier.fillMaxWidth()){Text("Choose apps (${draft.apps.size}/4)")};Text("Resize taller to reveal more rows. Icons are monochrome.",color=Soft,fontSize=12.sp)}
                    "Music"->{OutlinedButton(onClick={startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},modifier=Modifier.fillMaxWidth()){Text("Enable notification access")};Text("Uses active media sessions; controls depend on the player.",color=Soft,fontSize=12.sp)}
                    "Text","Weather"->{val weather=draft.type=="Weather";OutlinedTextField(draft.title,{draft=draft.copy(title=it.take(160))},label={Text(if(weather)"Latitude" else "Title")},modifier=Modifier.fillMaxWidth());OutlinedTextField(draft.subtitle,{draft=draft.copy(subtitle=it.take(200))},label={Text(if(weather)"Longitude" else "Subtitle")},modifier=Modifier.fillMaxWidth());if(weather)Text("Open-Meteo · °F · coordinates are sent to the weather service when refreshed.",color=Soft,fontSize=12.sp)}
                }
                Text("Appearance",fontSize=21.sp,fontWeight=FontWeight.Medium)
                Setting("Glass opacity",draft.opacity,0..100,"%",{draft=draft.copy(opacity=it)})
                Setting("Corner radius",draft.radius,0..40," dp",{draft=draft.copy(radius=it)})
                Setting("Border opacity",draft.border,0..100,"%",{draft=draft.copy(border=it)})
                Setting("Padding",draft.padding,4..32," dp",{draft=draft.copy(padding=it)})
                Setting("Text scale",draft.font,70..140,"%",{draft=draft.copy(font=it)})
                Text("Text color",color=Soft);Row(horizontalArrangement=Arrangement.spacedBy(12.dp)){listOf("#FFFFFF","#D0D0D0","#9A9A9A","#FFDCC7","#C6D9FF").forEach{hex->Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(android.graphics.Color.parseColor(hex))).border(if(draft.color==hex)3.dp else 1.dp,if(draft.color==hex)Color(0xFF79A6FF)else Color(0xFF55555C),RoundedCornerShape(12.dp)).clickable{draft=draft.copy(color=hex)})}}
                Button(onClick={save()},modifier=Modifier.fillMaxWidth()){Text(if(widgetId>=0)"Apply to home screen" else "Save preset")}
                if(widgetId<0)OutlinedButton(onClick={pin()},modifier=Modifier.fillMaxWidth()){Text("Add to home screen")}
                OutlinedButton(onClick={export.launch("MonoGlass-${draft.type}.json")},modifier=Modifier.fillMaxWidth()){Text("Export preset")}
            }
            if(notice.isNotEmpty())Text(notice,color=Soft,fontSize=13.sp,modifier=Modifier.clickable{notice=""})
            Spacer(Modifier.height(14.dp))
        }
        if(chooseApps){val apps=remember{val i=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);packageManager.queryIntentActivities(i,0).distinctBy{it.activityInfo.packageName}.sortedBy{it.loadLabel(packageManager).toString().lowercase()}};AlertDialog(onDismissRequest={chooseApps=false},title={Text("Choose up to four apps")},text={Column(Modifier.heightIn(max=350.dp).verticalScroll(rememberScrollState())){apps.forEach{a->val pkg=a.activityInfo.packageName;Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=pkg in draft.apps,onCheckedChange={checked->if(!checked)draft=draft.copy(apps=draft.apps-pkg)else if(draft.apps.size<4)draft=draft.copy(apps=draft.apps+pkg)});Text(a.loadLabel(packageManager).toString())}}}},confirmButton={TextButton(onClick={chooseApps=false}){Text("Done")}})}
    }
}
private fun newPreset(t:String)=if(t=="Weather")Preset(name="Black weather",type=t,title="41.8781",subtitle="-87.6298")else Preset(name="Black ${t.lowercase()}",type=t)
private fun symbol(t:String)=when(t){"Clock"->"◷";"Photo"->"▧";"Apps"->"▦";"Music"->"♫";"Weather"->"☁";"Battery"->"▰";else->"Aa"}
@Composable private fun Setting(label:String,value:Int,range:IntRange,unit:String,onChange:(Int)->Unit){Column{Row(Modifier.fillMaxWidth()){Text(label,modifier=Modifier.weight(1f));Text("$value$unit",color=Soft,fontSize=13.sp)};Slider(value=value.toFloat(),onValueChange={onChange(it.toInt())},valueRange=range.first.toFloat()..range.last.toFloat())}}
@Composable private fun Preview(p:Preset){val c=LocalContext.current;val color=Color(android.graphics.Color.parseColor(p.color));val alpha=p.opacity/100f; val shape=RoundedCornerShape(p.radius.dp);var time by remember{mutableStateOf(java.util.Date())};LaunchedEffect(Unit){while(true){time=java.util.Date();delay(1000)}};val bitmap=remember(p.photo){if(p.photo.isNotBlank())BitmapFactory.decodeFile(File(c.filesDir,p.photo).path)else null}; val music=remember(time,p.type){if(p.type=="Music")Music.controller(c)?.metadata else null}
    Box(Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Color(0xFF777780),Color(0xFF24242A),Color(0xFFA8A8AB),Color(0xFF16161B)))).padding(16.dp),contentAlignment=Alignment.Center){
        Box(Modifier.fillMaxWidth().height(170.dp).clip(shape).background(Brush.linearGradient(listOf(Color(0xFF1C1C1E).copy(alpha=alpha),Color(0xFF070709).copy(alpha=alpha)))).border(1.dp,Color.White.copy(alpha=p.border/100f),shape)){
            if(p.type=="Photo"&&bitmap!=null){Image(bitmap.asImageBitmap(),contentDescription="Photo preview",contentScale=ContentScale.Crop,modifier=Modifier.fillMaxSize())}else Column(Modifier.fillMaxSize().padding(p.padding.dp),verticalArrangement=Arrangement.Center){Text(p.type.uppercase(),fontSize=11.sp,color=color.copy(alpha=.7f),letterSpacing=1.8.sp);Spacer(Modifier.height(5.dp));when(p.type){
                "Clock"->{Text(android.text.format.DateFormat.getTimeFormat(c).format(time),fontSize=(40*p.font/100).sp,color=color,fontWeight=FontWeight.Bold);Text(java.text.SimpleDateFormat("EEE, MMM d",java.util.Locale.getDefault()).format(time),color=color.copy(alpha=.75f))}
                "Apps"->{if(p.apps.isEmpty())Text("Choose apps",color=color)else p.apps.take(3).forEach{pkg->val data=remember(pkg){runCatching{val pm=c.packageManager;val i=pm.getApplicationInfo(pkg,0);pm.getApplicationLabel(i).toString() to GlassArt.icon(pm.getApplicationIcon(i))}.getOrNull()};if(data!=null)Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(vertical=2.dp)){Image(data.second.asImageBitmap(),null,modifier=Modifier.size(24.dp));Spacer(Modifier.width(8.dp));Text(data.first,color=color,maxLines=1,overflow=TextOverflow.Ellipsis)}}}
                "Music"->{Text(music?.getString(MediaMetadata.METADATA_KEY_TITLE)?:"Nothing playing",fontSize=(19*p.font/100).sp,color=color,maxLines=1,overflow=TextOverflow.Ellipsis);Text(music?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:"Media controls",color=color.copy(alpha=.75f),fontSize=13.sp);Row(Modifier.fillMaxWidth().padding(top=10.dp),horizontalArrangement=Arrangement.SpaceEvenly){Text("◀",color=color);Text("▶",color=color);Text("▶▶",color=color)}}
                else->{val pair=when(p.type){"Weather"->Weather.cached(c,p)?: ("—°" to "Weather loads after adding widget");"Battery"->"${(c.getSystemService(android.os.BatteryManager::class.java)?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1)}%" to "Battery level";"Photo"->"Choose photo" to "From your gallery";else->p.title to p.subtitle};Text(pair.first,fontSize=(26*p.font/100).sp,color=color,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis);Text(pair.second,color=color.copy(alpha=.75f),fontSize=(13*p.font/100).sp,maxLines=2,overflow=TextOverflow.Ellipsis)}
            }}
        }
    }
}

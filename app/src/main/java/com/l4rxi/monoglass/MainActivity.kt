package com.l4rxi.monoglass

import androidx.compose.runtime.key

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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private val Ink=Color(0xFF101010)
private val Panel=Color(0xFF1c1c1c)
private val Soft=Color(0xFF9d9d9d)
private val White=Color(0xFFf0f0f0)
private val palette=darkColorScheme(primary=White,onPrimary=Ink,background=Ink,onBackground=White,surface=Panel,onSurface=White,secondary=Soft,outline=Color(0xFF565656))

open class MainActivity:ComponentActivity(){
    private var canvasFocused by mutableStateOf(false)
    private var launcherRequest by mutableIntStateOf(0)
    override fun onNewIntent(intent:Intent){
        super.onNewIntent(intent);setIntent(intent)
        // A normal launcher/display resume must not navigate away from an active draft.
        // Only explicit studio shortcut destinations request a new route.
        if(intent.action==Intent.ACTION_MAIN&&intent.getStringExtra("studio_destination")?.let{it in listOf("Gallery","Library","Create")}==true)launcherRequest++
    }
    private val editorSession by lazy { androidx.lifecycle.ViewModelProvider(this)[EditorSession::class.java] }
    override fun onCreate(savedInstanceState:Bundle?){super.onCreate(savedInstanceState);StudioDiagnostics.install(applicationContext);val requestedId=if(this is StudioHomeActivity||this is StudioSettingsActivity||intent.action==Intent.ACTION_MAIN)AppWidgetManager.INVALID_APPWIDGET_ID else intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,AppWidgetManager.INVALID_APPWIDGET_ID);val id=if(requestedId>AppWidgetManager.INVALID_APPWIDGET_ID&&AppWidgetManager.getInstance(this).getAppWidgetInfo(requestedId)?.provider==ComponentName(this,GlassWidget::class.java))requestedId else AppWidgetManager.INVALID_APPWIDGET_ID; val configuring=intent.action==AppWidgetManager.ACTION_APPWIDGET_CONFIGURE; if(configuring)setResult(Activity.RESULT_CANCELED); if(configuring&&id==AppWidgetManager.INVALID_APPWIDGET_ID){finish();return};setContent{val store=remember{Store(this)};var theme by remember{mutableStateOf(store.theme())};val preferences=remember{StudioPreferences(this)};val resolved=if(theme=="Follow system"){if(androidx.compose.foundation.isSystemInDarkTheme())"Obsidian" else "Light"}else theme;MaterialTheme(colorScheme=studioColors(resolved,preferences.accent)){Surface(color=MaterialTheme.colorScheme.background,modifier=Modifier.fillMaxSize()){val appearance=remember{StudioAppearance(getSharedPreferences("studio_appearance",0))}
            CompositionLocalProvider(LocalAppearance provides appearance, LocalBackdrop provides rememberBackdrop(appearance.wallpaper)){
                Studio(id,configuring,theme,preferences){theme=it;store.setTheme(it)}
            }}}}}
    @Composable private fun Studio(initialWidgetId:Int,initialConfiguring:Boolean,theme:String,preferences:StudioPreferences,onTheme:(String)->Unit){
        var widgetId by rememberSaveable(initialWidgetId){mutableIntStateOf(initialWidgetId)}
        val configuring=initialConfiguring&&widgetId>AppWidgetManager.INVALID_APPWIDGET_ID
        val store=remember{Store(this)}; var saved by remember{mutableStateOf(store.presets())}; var draft by rememberSaveable(
            saver = androidx.compose.runtime.saveable.Saver<MutableState<Preset>,String>(
                save = { it.value.json().toString() },
                restore = { json -> editorSession.draft { Preset.parse(JSONObject(json)) } }
            )
        ) {
            editorSession.draft {
                if(widgetId>AppWidgetManager.INVALID_APPWIDGET_ID) store.widget(widgetId)
                    ?: (if(configuring) store.pendingForNew(widgetId) else null) ?: Preset()
                else Preset()
            }
        }
        var screen by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(if(widgetId>AppWidgetManager.INVALID_APPWIDGET_ID)"editor" else "home")};var chooseApps by remember{mutableStateOf(false)}; var appSearch by remember{mutableStateOf("")};var previewSize by rememberSaveable{mutableStateOf("Medium")}; var notice by remember{mutableStateOf("")};val scope=rememberCoroutineScope();var busy by remember{mutableStateOf(false)};var folderFilter by rememberSaveable{mutableStateOf<String?>(null)};var folderTarget by remember{mutableStateOf<Preset?>(null)};var folderName by remember{mutableStateOf("")};var galleryCategory by rememberSaveable{mutableStateOf("All")};var libraryTab by androidx.compose.runtime.saveable.rememberSaveable{mutableStateOf(intent.getStringExtra("studio_destination")?.takeIf{it in listOf("Gallery","Library","Create")}?: "Gallery")}
        var advancedMode by rememberSaveable { mutableStateOf(draft.type == "Custom" && draft.layers.isEmpty()) }
        var simpleMore by androidx.compose.runtime.saveable.rememberSaveable(draft.id){mutableStateOf(false)};var helpAdd by rememberSaveable{mutableStateOf(false)};var leaveEditor by remember{mutableStateOf(false)};var leaveDestination by rememberSaveable{mutableStateOf("Gallery")};var settingsOpen by rememberSaveable{mutableStateOf(this is StudioSettingsActivity)};var cardMenu by remember{mutableStateOf<String?>(null)};var gallerySearch by rememberSaveable{mutableStateOf("")};var tutorial by remember{mutableStateOf(widgetId<=AppWidgetManager.INVALID_APPWIDGET_ID&&this !is StudioSettingsActivity&&!store.hasSeenTutorial())};var diagnostics by remember{mutableStateOf(false)};var choosePreset by remember{mutableStateOf(configuring&&store.pendingForNew(widgetId)==null&&saved.isNotEmpty())};val displayWidth=LocalConfiguration.current.screenWidthDp;val columns=StudioLayout.columns(displayWidth);val editorStates=rememberSaveableStateHolder()
        var libraryQuery by rememberSaveable { mutableStateOf("") }
        var librarySort by rememberSaveable { mutableStateOf("Recent") }
        val availableUpdate = if (this is StudioHomeActivity) automaticUpdate() else null
        val initialPendingToken by rememberSaveable(widgetId){mutableStateOf(store.pendingToken())}
        val initialPendingId by rememberSaveable(widgetId){mutableStateOf(if(configuring)store.pendingForNew(widgetId)?.id else null)}
        var healthOpen by rememberSaveable{mutableStateOf(false)}
        val history=remember(draft.id,screen,widgetId){editorSession.historyFor(draft,screen=="editor",if(widgetId<=0)this@MainActivity else null)}
        var comparing by rememberSaveable(draft.id,screen){mutableStateOf(false)}
        var drafts by remember { mutableStateOf(store.drafts()) }
        fun openDesign(preset: Preset, size: String = "Medium") {
            val unfinished = drafts.firstOrNull {
                widgetId <= AppWidgetManager.INVALID_APPWIDGET_ID && it.preset.id == preset.id
            }
            val design = unfinished?.preset ?: preset
            draft = design
            previewSize = unfinished?.previewSize ?: size
            advancedMode = unfinished?.advanced ?: (design.type == "Custom" && design.layers.isEmpty())
            screen = "editor"
        }
        fun discardDraft(id: String) {
            getSharedPreferences("undo_history",0).edit().remove(id).apply()
            store.discardDraft(id)
            drafts = store.drafts()
        }
        fun edit(next:Preset,key:String=""){
            history.record(draft,next,key)
            draft=next
        }
        if(comparing) CompareDesigns(history.original,draft,previewSize){comparing=false}
        val editTools:@Composable ()->Unit = { EditTools(history,draft,{draft=it},{comparing=true}) }
        fun persistDraft(){
            if(screen=="editor"&&widgetId<=AppWidgetManager.INVALID_APPWIDGET_ID){
                history.persist(this@MainActivity,draft)
                if (store.presets().any { it == draft }) store.discardDraft(draft.id)
                else store.saveDraft(WidgetDraft(draft, previewSize, advancedMode))
            }
        }
        LaunchedEffect(draft, screen, widgetId, previewSize, advancedMode) {
            if (screen == "editor" && widgetId <= AppWidgetManager.INVALID_APPWIDGET_ID) {
                delay(650)
                persistDraft()
            }
        }
        // Flush an edit if the cover display handoff or backgrounding occurs before the debounce.
        val flushDraft by rememberUpdatedState(newValue={persistDraft()})
        DisposableEffect(lifecycle){
            val observer=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_STOP)flushDraft() else if(event==Lifecycle.Event.ON_RESUME)WidgetHealth.refreshBatteryIfNeeded(this@MainActivity)}
            lifecycle.addObserver(observer)
            onDispose{lifecycle.removeObserver(observer)}
        }
        fun save(){
            if(!configuring && widgetId>0)draft=DesignSets.reconcile(history.original,draft,store.widget(widgetId))
            store.save(draft);preferences.record(draft.id);if(widgetId<=AppWidgetManager.INVALID_APPWIDGET_ID)store.discardDraft(draft.id);saved=store.presets(); if(widgetId>AppWidgetManager.INVALID_APPWIDGET_ID){val previous=store.widget(widgetId)
                val rendered=runCatching{
                    check(AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider==ComponentName(this,GlassWidget::class.java))
                    store.bind(widgetId,draft)
                    GlassWidget.render(this,widgetId)
                }
                if(rendered.isFailure){
                    if(previous==null)store.remove(widgetId) else store.bind(widgetId,previous)
                    StudioDiagnostics.record(this,"Apply failed",rendered.exceptionOrNull());notice="Could not update this widget. Try Apply again or check widget placement diagnostics in Settings.";Toast.makeText(this,notice,Toast.LENGTH_LONG).show();return};StudioDiagnostics.record(this,"Widget update submitted");if(configuring && initialPendingId!=null && initialPendingId==store.pending()?.id && initialPendingToken==store.pendingToken())store.clearPending();Weather.schedule(this);if(HomeAssistant.needsRefresh(SmartRules.effective(this,draft)))Weather.refreshOne(this,widgetId);setResult(Activity.RESULT_OK,Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,widgetId));Toast.makeText(this,"Widget applied to home screen",Toast.LENGTH_SHORT).show();finish()} else notice="Preset saved"}
        fun pin(){
            if(configuring||widgetId>AppWidgetManager.INVALID_APPWIDGET_ID){save();return}
            store.save(draft);preferences.record(draft.id);store.discardDraft(draft.id);saved=store.presets();val token=UUID.randomUUID().toString();store.setPending(draft,token)
            val m=AppWidgetManager.getInstance(this)
            if(!runCatching{m.isRequestPinAppWidgetSupported}.getOrDefault(false)){store.setPending(draft);StudioDiagnostics.record(this,"Launcher does not support pinning");notice="Your launcher requires manual widget placement.";helpAdd=true;return}
            val i=Intent(this,WidgetActions::class.java).putExtra("action","pin").putExtra("preset",draft.id).putExtra("token",token).setData(Uri.parse("monoglass://pin/$token"))
            val callback=PendingIntent.getBroadcast(this,0,i,PendingIntent.FLAG_UPDATE_CURRENT or (if(android.os.Build.VERSION.SDK_INT>=31)PendingIntent.FLAG_MUTABLE else 0))
            val result=runCatching{m.requestPinAppWidget(ComponentName(this,GlassWidget::class.java),null,callback)}
            StudioDiagnostics.record(this,if(result.getOrDefault(false))"Pin request accepted by launcher" else "Pin request declined",result.exceptionOrNull())
            if(!result.getOrDefault(false))store.setPending(draft)
            notice=if(result.getOrDefault(false))"Confirm Add on your home screen. If no prompt appears, use manual placement." else "Your design is saved. Use the home-screen widget picker.";helpAdd=!result.getOrDefault(false)
        }
        val photo=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri->if(uri!=null)runCatching{store.copyPhoto(uri)}.onSuccess{edit(draft.copy(photo=it))}.onFailure{notice="Could not load photo"}}
        val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->if(uri!=null)runCatching{contentResolver.openOutputStream(uri)?.use{it.write(draft.json().toString(2).toByteArray())}?:error("No output")}.onSuccess{notice="Preset exported (local images and fonts not included)"}.onFailure{notice="Export failed"}}
        val import=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)runCatching{val raw=contentResolver.openInputStream(uri)?.bufferedReader()?.use{it.readText()}?:error("No input");require(raw.length<100000);Preset.parse(JSONObject(raw)).let{p->p.copy(id=UUID.randomUUID().toString(),photo="",layers=p.layers.map{it.copy(photo="",fontFile="",iconFile="",gifFile="",photos=emptyList())})}}.onSuccess{openDesign(it);notice="Imported; select local images and fonts again"}.onFailure{notice="Invalid preset JSON"}}
        val appearance=LocalAppearance.current
        var galleryFormat by rememberSaveable(appearance.display){mutableStateOf(appearance.display)}
        var searchVisible by rememberSaveable { mutableStateOf(false) }
        var filtersVisible by rememberSaveable { mutableStateOf(false) }
        fun wideFor(d:StudioLibrary.Design)=galleryFormat=="Unfolded" || galleryFormat=="Auto" && d.wide
        var bundle by rememberSaveable{mutableStateOf<String?>(null)}
        val recentPrefs=remember{getSharedPreferences("template_history",0)}
        var recentTitles by remember{mutableStateOf(recentPrefs.getString("titles","").orEmpty().lines().filter{it.isNotBlank()})}
        fun useTemplate(title:String,item:Preset,size:String){
            recentTitles=(listOf(title)+recentTitles).distinct().take(12)
            recentPrefs.edit().putString("titles",recentTitles.joinToString("\n")).apply()
            openDesign(item, size)
        }
        var compareFirst by rememberSaveable{mutableStateOf<String?>(null)}
        var compareSecond by rememberSaveable{mutableStateOf<String?>(null)}
        val pair=listOfNotNull(compareFirst,compareSecond).mapNotNull{key->StudioLibrary.designs.find{it.title==key}}
        if(pair.size==2)TemplatePair(pair,galleryFormat=="Unfolded",{compareSecond=null}){design,wide->
            compareFirst=null
            compareSecond=null
            useTemplate(design.title,appearance.template(design.build()),if(wide)"Wide" else "Large")
        }
        var selectedTemplate by rememberSaveable{mutableStateOf("Time / mono")}
        fun saveSet(items:List<Preset>) {
                libraryQuery=""
                store.merge(items)
                Vault.changed(this@MainActivity)
                saved=store.presets()
                folderFilter=items.first().folder
                bundle=null
                libraryTab="Library"
                notice=if(items.first().kit.pages.isEmpty())"Set saved in Library" else "Stack saved. Edit the first design to add it to your home screen."
        }
        bundle?.let{group->
            BundlePreview(group,galleryFormat=="Unfolded",{bundle=null},::saveSet)
        }
        var detail by rememberSaveable{mutableStateOf<String?>(null)}
        var packFolder by rememberSaveable{mutableStateOf<String?>(null)}
        var confirmPack by rememberSaveable{mutableStateOf(false)}
        detail?.let{key->StudioLibrary.designs.find{it.title==key}?.let{design->
            TemplatePage(design,{detail=null;saved=store.presets()},wideFor(design)){item,size->detail=null;useTemplate(design.title,item,size)}
        }}
        val packExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
            if(uri!=null&&!busy){
                busy=true
                val items=libraryResults(saved,packFolder,libraryQuery,librarySort)
                scope.launch{
                    val result=runCatching{withContext(Dispatchers.IO){
                        val ids=items.map{it.id}.toSet()
                        val pack=items.map{p->StudioArchive.shareCopy(p).copy(folder=p.folder,kit=p.kit.copy(pages=p.kit.pages.filter{it in ids}),
                            smart=p.smart.remap(ids.associateWith{it}))}
                        StudioArchive.write(this@MainActivity,uri,pack,previews=true)
                    }}
                    busy=false;notice=if(result.isSuccess)"Widget pack saved" else "Could not save pack. Check storage and archive size."
                }
            }
        }
        if(confirmPack)AlertDialog(onDismissRequest={confirmPack=false},title={Text("Export widget pack?")},
            text={Text("Includes designs, text, checklists, assets, previews, 24 monochrome PNG icons styled to the first design, and the first paired wallpaper sample if present. Extract the ZIP to use icons or wallpaper manually. Location fields, URL actions and Home Assistant targets are removed. Review your content before sharing.")},
            confirmButton={TextButton(onClick={confirmPack=false;packFolder=folderFilter;packExport.launch("MonoGlass-pack.zip")}){Text("Export")}},
            dismissButton={TextButton(onClick={confirmPack=false}){Text("Cancel")}})
        val archiveExport=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->if(uri!=null&&!busy){busy=true;scope.launch{val result=runCatching{withContext(Dispatchers.IO){StudioArchive.write(this@MainActivity,uri,StudioArchive.all(this@MainActivity),theme)}};busy=false;notice=if(result.isSuccess)"Backup saved with imported assets" else "Backup failed: "+(result.exceptionOrNull()?.message?:"unknown error")}}}
        var review by remember { mutableStateOf<Pair<Uri,StudioArchive.Preview>?>(null) }
        fun loadArchive(uri: Uri, selection: StudioArchive.Selection? = null) {
            if (busy) return
            busy = true
            scope.launch {
                try {
                    if (selection == null) {
                        val preview = withContext(Dispatchers.IO) {
                            var result: StudioArchive.Preview? = null
                            StudioArchive.read(this@MainActivity,uri) { result = it }
                            checkNotNull(result)
                        }
                        review = uri to preview
                    } else {
                        val restored = withContext(Dispatchers.IO) {
                            StudioArchive.read(this@MainActivity,uri,selection)
                        }
                        val added = restored.install(this@MainActivity)
                        saved = store.presets()
                        drafts = store.drafts()
                        restored.theme?.let(onTheme)
                        notice = "Imported ${restored.presets.size} designs, ${restored.drafts.size} drafts and $added new styles."
                        folderFilter = null
                        if (!settingsOpen) libraryTab = "Library"
                    }
                } catch (error: Exception) {
                    notice = "Import failed · " + (error.message ?: "invalid archive")
                } finally {
                    busy = false
                }
            }
        }
        val archiveImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) loadArchive(uri)
        }
        review?.let { (uri,preview) ->
            ImportPreview(preview,{ review=null }) { selection ->
                review=null
                loadArchive(uri,selection)
            }
        }
        fun shareDesign(p:Preset){if(busy)return;busy=true;scope.launch{
            val result=runCatching{withContext(Dispatchers.IO){val dir=File(cacheDir,"shared-designs").apply{mkdirs()};dir.listFiles()?.filter{System.currentTimeMillis()-it.lastModified()>86400000L}?.forEach{it.delete()};val file=File(dir,"MonoGlass-"+UUID.randomUUID()+".zip");file.outputStream().use{StudioArchive.write(this@MainActivity,it,listOf(StudioArchive.shareCopy(p)))};androidx.core.content.FileProvider.getUriForFile(this@MainActivity,packageName+".designs",file)}}
            busy=false;result.onSuccess{uri->val send=Intent(Intent.ACTION_SEND).apply{type="application/zip";putExtra(Intent.EXTRA_STREAM,uri);clipData=android.content.ClipData.newRawUri("MonoGlass design",uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)};startActivity(Intent.createChooser(send,"Share widget design"))}.onFailure{notice="Share failed: "+(it.message?:"unknown error")}
        }}
        if(choosePreset){
            AlertDialog(onDismissRequest={choosePreset=false},title={Text("Choose widget design")},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState())){saved.forEach{p->TextButton(onClick={openDesign(p);choosePreset=false},modifier=Modifier.fillMaxWidth()){Text(p.name)}}}},confirmButton={TextButton(onClick={choosePreset=false}){Text("Create new")}})
        }
        fun manual(){store.save(draft);preferences.record(draft.id);store.discardDraft(draft.id);saved=store.presets();store.setPending(draft);notice="Design saved for manual placement.";helpAdd=true}
        if(helpAdd)AlertDialog(onDismissRequest={helpAdd=false},title={Text("Add to your home screen")},text={Text("If Android shows an Add widget prompt, confirm it.\n\nIf there is no prompt: return to your home screen, press and hold an empty area, choose Widgets, then MonoGlass. Select your saved design and tap Apply.")},confirmButton={TextButton(onClick={helpAdd=false}){Text("Got it")}},dismissButton={TextButton(onClick={helpAdd=false;store.setPending(draft);startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}){Text("Go to home screen")}})
        // Route changes are local Compose state, never another Settings activity.
        // A detached installed widget must not retain its id in the creation flow.
        fun openStudio(destination:String){
            if(configuring){
                startActivity(Intent(this@MainActivity,StudioHomeActivity::class.java).setAction(Intent.ACTION_MAIN).putExtra("studio_destination",destination).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                finish()
                return
            }
            persistDraft()
            drafts = store.drafts()
            editorStates.removeState("simple:"+draft.id);editorStates.removeState("canvas:"+draft.id)
            if(widgetId>AppWidgetManager.INVALID_APPWIDGET_ID){widgetId=AppWidgetManager.INVALID_APPWIDGET_ID;draft=Preset();advancedMode=false}
            saved=store.presets();screen="home";settingsOpen=false;libraryTab=destination;notice="";choosePreset=false
        }
        fun openSettings(){settingsOpen=true}
        fun requestStudio(destination:String="Gallery"){
            if(screen=="editor"&&widgetId>AppWidgetManager.INVALID_APPWIDGET_ID&&(configuring||store.widget(widgetId)!=draft)){
                leaveDestination=destination;leaveEditor=true
            }else openStudio(destination)
        }
        fun navigate(destination:String){if(destination=="Settings")openSettings() else requestStudio(destination)}
        if(leaveEditor)AlertDialog(onDismissRequest={leaveEditor=false},title={Text("Leave widget editor?")},text={Text("Unapplied changes will be discarded. To keep them, cancel and tap Apply changes first.")},confirmButton={TextButton(onClick={leaveEditor=false;openStudio(leaveDestination)}){Text("Continue")}},dismissButton={TextButton(onClick={leaveEditor=false}){Text("Cancel")}})
        BackHandler(settingsOpen||screen=="editor"){if(settingsOpen)settingsOpen=false else requestStudio()}
        LaunchedEffect(launcherRequest){if(launcherRequest>0&&this@MainActivity is StudioHomeActivity){requestStudio(intent.getStringExtra("studio_destination")?.takeIf{it in listOf("Gallery","Library","Create")}?: "Gallery")}}
        val editing=screen=="editor"&&!settingsOpen
        val page=if(settingsOpen)"Settings" else libraryTab
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()){
            val transitionKey=if(editing) "editor:"+draft.type+advancedMode else page
            val entrance=remember(transitionKey){androidx.compose.animation.core.Animatable(0f)}
            LaunchedEffect(entrance,appearance.reduced){if(appearance.reduced)entrance.snapTo(1f) else entrance.animateTo(1f,tween(230))}
            Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer{
                alpha=.82f+.18f*entrance.value
                translationY=5.dp.toPx()*(1f-entrance.value)
            }){
        if(editing&&draft.type=="Custom"&&!advancedMode){
            editorStates.SaveableStateProvider("simple:"+draft.id){QuickEditor(p=draft,previewSize=previewSize,onSettings={openSettings()},onChange={edit(it,if(it.glassStyle!=draft.glassStyle)"" else "simple")},editTools=editTools,revisions={RevisionTools(if(configuring)0 else widgetId,history.original,draft){edit(it)}},onBack={requestStudio()},onAdvanced={advancedMode=true},onSize={previewSize=it},onSave={save()},onApply={pin()},onManual={manual()},installed=widgetId>AppWidgetManager.INVALID_APPWIDGET_ID,notice=notice)}
        }else if(editing&&draft.type=="Custom"){
            editorStates.SaveableStateProvider("canvas:"+draft.id){CanvasEditor(p=draft,onFocusChanged={canvasFocused=it},timeline=history.canvas,previewSize=previewSize,onSettings={openSettings()},onSimple={advancedMode=false},onChange={edit(it,"canvas")},onCompare={comparing=true},onBack={requestStudio()},onSave={save()},onApply={pin()},onExport={export.launch("MonoGlass-Custom.json")},onShare={shareDesign(draft)},onManual={manual()},onSize={previewSize=it},installed=widgetId>AppWidgetManager.INVALID_APPWIDGET_ID,notice=if(busy)"Working with design archive…" else notice)}
        }else{
        val scroll=rememberScrollState()
        LaunchedEffect(page,editing){scroll.scrollTo(0)}


        Column(Modifier.fillMaxSize().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.fillMaxWidth()){
                if(editing)TextButton(onClick={requestStudio()}){Text("‹ Studio")}
                if(settingsOpen && screen=="editor")TextButton(onClick={settingsOpen=false}){Text("‹ Back")}
                val gallery=page=="Gallery" && !editing
                Text(when{settingsOpen->"Settings";editing->"Customize";gallery->"Gallery";else->"MonoGlass"},
                    Modifier.weight(1f).padding(vertical=10.dp).then(when{gallery->Modifier.testTag("gallery_page");settingsOpen->Modifier.testTag("settings_page");else->Modifier}),
                    fontSize=if(editing)22.sp else 32.sp,fontWeight=FontWeight.SemiBold)
                if(gallery){
                    FilledTonalIconButton(onClick={searchVisible=!searchVisible;if(!searchVisible)gallerySearch=""}){
                        StudioIcon("Search","Search templates")
                    }
                    FilledTonalIconButton(onClick={filtersVisible=!filtersVisible},modifier=Modifier.testTag("gallery_filters")){
                        StudioIcon("Filters","Gallery filters")
                    }
                }
                if(!settingsOpen)IconButton(onClick={openSettings()},modifier=Modifier.testTag("header_settings")){StudioIcon("Settings","Settings")}
            }
            if(!editing){
                val splitGallery=page=="Gallery" && displayWidth>=600
                val galleryColumns=if(galleryFormat=="Both")1 else if(splitGallery)if(displayWidth>=1080)2 else 1 else if(displayWidth<340 || appearance.density=="Immersive")1 else 2
                val matches=remember(galleryCategory,gallerySearch,preferences.favorites,preferences.favoriteOrder,recentTitles){
                    val catalog=if (galleryCategory=="Favorites") {
                        val byTitle = StudioLibrary.designs.associateBy { it.title }
                        preferences.favoriteOrder.mapNotNull { byTitle[it] }
                    } else if(galleryCategory=="Recent")recentTitles.mapNotNull{key->StudioLibrary.designs.find{it.title==key}} else if(galleryCategory=="All"){
                        val featured=listOf("Time / mono","Turntable","Weather station")
                        StudioLibrary.designs.sortedBy{featured.indexOf(it.title).let{index->if(index<0)featured.size else index}}
                    }else StudioLibrary.designs
                    catalog.filter{(galleryCategory=="Recent"||galleryCategory=="All"||(galleryCategory=="Favorites"&&it.title in preferences.favorites)||it.category==galleryCategory)&&(it.title+" "+it.description+" "+it.category).contains(gallerySearch.trim(),true)}
                }
                var catalogPage by rememberSaveable(galleryCategory,gallerySearch){mutableIntStateOf(0)}
                val limit=if(galleryCategory=="Favorites")matches.size.coerceAtLeast(1) else 12
                val pages=((matches.size+limit-1)/limit).coerceAtLeast(1)
                val currentPage=catalogPage.coerceIn(0,pages-1)
                val cards=matches.drop(currentPage*limit).take(limit)
                StudioThumbnails.warmNext(this@MainActivity,matches.drop((currentPage+1)*limit).take(3),galleryFormat)
                val stage=cards.find{it.title==selectedTemplate}?:cards.firstOrNull()
                Row(Modifier.weight(1f).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Column(Modifier.weight(1f).fillMaxHeight().verticalScroll(scroll),verticalArrangement=Arrangement.spacedBy(12.dp)){
                if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
                if(page=="Create"){
                    Text("Start with a widget",modifier=Modifier.testTag("create_page"),fontSize=23.sp,fontWeight=FontWeight.SemiBold)
                    Text("Choose a widget type. You can change the look without building layers.",color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
                    DraftsPanel(drafts, resume = { openDesign(it) }, discard = { discardDraft(it) })
                    Preset.types.filter{it!="Custom"}.chunked(columns).forEach{ row->Row(horizontalArrangement=Arrangement.spacedBy(10.dp),modifier=Modifier.fillMaxWidth()){row.forEach{type->Card(onClick={openDesign(StudioThemes.apply(newPreset(type),theme))},modifier=Modifier.weight(1f).testTag("create_"+type),colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Column(Modifier.padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){Text(symbol(type),fontSize=26.sp);Text(type,fontWeight=FontWeight.Medium);Text("Customize",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)}}};repeat(columns-row.size){Spacer(Modifier.weight(1f))}}}
                    OutlinedButton(onClick={openDesign(newPreset("Custom"))},modifier=Modifier.fillMaxWidth()){Text("Start from scratch · Advanced canvas")}
                }
                if(page=="Gallery"){
                    if (availableUpdate!=null) TextButton(onClick={openSettings()}) {
                        Text("MonoGlass ${availableUpdate} available · Release notes")
                    }
                    if(filtersVisible){
                        Text("Preview format",fontWeight=FontWeight.Medium)
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        appearance.displays.forEach{f->FilterChip(selected=galleryFormat==f,onClick={galleryFormat=f},label={Text(f)},modifier=Modifier.testTag("gallery_"+f))}
                    }
                        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            appearance.densities.forEach{mode->FilterChip(selected=appearance.density==mode,onClick={appearance.choose("density",mode)},label={Text(mode)})}
                        }
                    }
                    if(searchVisible)OutlinedTextField(gallerySearch,{gallerySearch=it},label={Text("Search templates")},singleLine=true,modifier=Modifier.fillMaxWidth())
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                        (listOf("All","Favorites","Clock","Hi-Fi","Recent","OLED")+BlackEdition.groups+PremiumGallery.groups+listOf("Carbon","Mist","Ember")+StudioLibrary.designs.map{it.category}).distinct().forEach{category->
                            FilterChip(modifier=Modifier.testTag("category_"+category),selected=galleryCategory==category,onClick={galleryCategory=category},
                                shape=RoundedCornerShape(24.dp),colors=FilterChipDefaults.filterChipColors(containerColor=MaterialTheme.colorScheme.surface,
                                    selectedContainerColor=MaterialTheme.colorScheme.primary,selectedLabelColor=MaterialTheme.colorScheme.onPrimary),
                                label={Text(category)})
                        }
                    }
                    val latestDraft = drafts.firstOrNull()?.preset
                    latestDraft?.let { preset ->
                        OutlinedButton(onClick = { openDesign(preset) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Continue editing · " + preset.name.ifBlank { "Untitled" })
                        }
                    }
                    if(galleryCategory=="All"&&gallerySearch.isBlank()){
                        val recents=preferences.recent.mapNotNull{id->saved.firstOrNull{it.id==id&&it.id!=latestDraft?.id}}
                        RecentDesigns(recents) { openDesign(it) }
                    }
                    if(galleryCategory=="Favorites") FavoriteOrder(preferences)
                if(galleryCategory=="Recent" && recentTitles.isNotEmpty())TextButton(onClick={
                        recentTitles=emptyList()
                        recentPrefs.edit().remove("titles").apply()
                    }){Text("Clear recent templates")}
                    if(matches.isEmpty()) Text(if(galleryCategory=="Recent" && recentTitles.isEmpty())"Templates you open for editing appear here." else if(galleryCategory=="Favorites"&&preferences.favorites.isEmpty()) "Tap the heart on a template to save it here." else "No matching templates.",color=MaterialTheme.colorScheme.secondary)
                    if(galleryCategory in PremiumGallery.collections)OutlinedButton(onClick={bundle=galleryCategory},
                        modifier=Modifier.fillMaxWidth().testTag("open_bundle")){Text("Preview set or build a stack · 6 designs")}
                    if(galleryCategory in PremiumGallery.collections)TextButton(onClick={saveSet(StudioBundle.build(galleryCategory,false))}){Text("Save matching set")}
                    compareFirst?.let{first->
                        TextButton(onClick={compareFirst=null}){Text("Comparing with $first · Cancel")}
                    }
                    val hero=galleryColumns==2 && appearance.density=="Comfortable" && cards.isNotEmpty()
                    val rows=if(hero)listOf(cards.take(1))+cards.drop(1).chunked(2) else cards.chunked(galleryColumns)
                    rows.forEachIndexed{index,row->
                        val leading=hero && index==0
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(12.dp)){
                            row.forEach{design->
                                val template=remember(design.title,appearance.style,appearance.contrast){appearance.template(design.build())}
                                val wide=if(template.wideAt>0)wideFor(design) else design.wide
                                Column(Modifier.weight(1f)){
                                    GalleryBoard(template,wide,galleryFormat=="Both",Modifier.testTag("template_"+design.title)
                                        .clickable{useTemplate(design.title,appearance.template(design.build()),if(wide)"Wide" else "Large")})
                                    TemplateTitle(design.title,preferences,design.category)
                                    Row(Modifier.fillMaxWidth()){
                                        TextButton(onClick={detail=design.title},modifier=Modifier.weight(1f).testTag("detail_"+design.title),contentPadding=PaddingValues(5.dp)){Text("Preview",fontSize=12.sp)}
                                        TextButton(onClick={
                                            if(compareFirst==design.title)compareFirst=null
                                            else if(compareFirst==null)compareFirst=design.title
                                            else compareSecond=design.title
                                        },modifier=Modifier.weight(1f).testTag("compare_card_"+design.title),contentPadding=PaddingValues(5.dp)){
                                            Text(if(compareFirst==design.title)"Cancel" else if(compareFirst==null)"Compare" else "Pair",fontSize=12.sp)
                                        }
                                        if(splitGallery)TextButton(onClick={selectedTemplate=design.title},modifier=Modifier.weight(1f).testTag("stage_"+design.title)){Text("Inspect")}
                                    }
                                }
                            }
                            if(!leading)repeat(galleryColumns-row.size){Spacer(Modifier.weight(1f))}
                        }
                        if(index==minOf(1,rows.lastIndex) && currentPage==0 && galleryCategory=="All" && gallerySearch.isBlank()){
                            Column(Modifier.testTag("collection_strip")){FeaturedCollections{group->galleryCategory=group;scope.launch{scroll.scrollTo(0)}}}
                        }
                    }
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center){
                        if(pages>1){
                            TextButton(enabled=currentPage>0,onClick={catalogPage=currentPage-1;scope.launch{scroll.scrollTo(0)}}){Text("‹")}
                            Text("${currentPage+1} / $pages")
                            TextButton(enabled=currentPage+1<pages,onClick={catalogPage=currentPage+1;scope.launch{scroll.scrollTo(0)}}){Text("Next ›")}
                        }else Text(matches.size.toString()+" designs",style=MaterialTheme.typography.labelMedium)
                    }
                    Text("${matches.size} designs · Sample content in previews",color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)

                }
                if(page=="Library"){
                    Row(verticalAlignment=Alignment.CenterVertically){Text("My widgets",fontSize=21.sp,modifier=Modifier.weight(1f).testTag("library_page"));TextButton(onClick={import.launch(arrayOf("application/json","text/plain","application/octet-stream"))}){Text("JSON")};TextButton(enabled=!busy,onClick={archiveImport.launch(arrayOf("application/zip","application/octet-stream","application/x-zip-compressed"))}){Text("Import")}}
                    LauncherStudio(saved)
                    CodeTools(saved){p->
                        store.save(p)
                        saved=store.presets()
                        folderFilter=null
                        libraryQuery=""
                        notice="Design added to Library"
                    }
                    CollectionBuilder(saved){copies,folder->
                        store.merge(copies);Vault.changed(this@MainActivity);saved=store.presets();folderFilter=folder
                        notice="Collection saved. Export this folder as a pack."
                    }
                    val folders=saved.map{it.folder}.distinct().sorted()
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){FilterChip(selected=folderFilter==null,onClick={folderFilter=null},label={Text("All")});folders.forEach{f->FilterChip(selected=folderFilter==f,onClick={folderFilter=f},label={Text(f.ifBlank{"Unfiled"})})}}
                    OutlinedTextField(libraryQuery,{ libraryQuery=it },label={ Text("Search name, folder or type") },
                        singleLine=true,modifier=Modifier.fillMaxWidth())
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                        listOf("Recent","Name","Folder","Type").forEach { order ->
                            FilterChip(librarySort==order,{ librarySort=order },label={Text(order)})
                        }
                    }
                    val visible = libraryResults(saved,folderFilter,libraryQuery,librarySort)
                    val copies = GlassWidget.ids(this@MainActivity).toList().groupBy { store.widget(it)?.id }
                    OutlinedButton(enabled=!busy&&visible.isNotEmpty(),onClick={confirmPack=true},modifier=Modifier.fillMaxWidth()){Text("Export pack · "+visible.size+" designs")}
                    ManageLibrary(visible,saved,busy){message->
                        saved=store.presets()
                        folderFilter=null
                        notice=message
                    }
                    if(visible.isEmpty())Text("No saved widgets in this folder.",color=MaterialTheme.colorScheme.secondary)
                    visible.forEach{p->key(p.id){Card(colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Column(Modifier.fillMaxWidth().padding(12.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f).clickable{openDesign(p)}){Text(p.name,fontWeight=FontWeight.Medium);Text(p.type+" · "+p.folder.ifBlank{"Unfiled"},color=MaterialTheme.colorScheme.secondary,fontSize=12.sp)};TextButton(onClick={openDesign(p)}){Text("Edit")};TextButton(modifier=Modifier.testTag("duplicate_"+p.id),onClick={openDesign(StudioParts.duplicate(p));store.save(draft);saved=store.presets();preferences.record(draft.id);notice="Independent copy saved"}){Text("Copy")};Box{TextButton(onClick={cardMenu=p.id}){Text("⋯")};DropdownMenu(expanded=cardMenu==p.id,onDismissRequest={cardMenu=null}){DropdownMenuItem(text={Text("Move to folder")},onClick={cardMenu=null;folderTarget=p;folderName=p.folder});DropdownMenuItem(text={Text("Share design")},enabled=!busy,onClick={cardMenu=null;shareDesign(p)});DropdownMenuItem(text={Text("Move to Recently deleted")},onClick={cardMenu=null;store.delete(p.id);saved=store.presets()})}}}
                        copies[p.id]?.let { ids ->
                            UpdateCopies(this@MainActivity,p,ids) { notice=it; Toast.makeText(this@MainActivity,it,Toast.LENGTH_SHORT).show() }
                        }
                    }}}}
                    HorizontalDivider(color=Color(0xFF303030))
                    Text("Home screen widgets",fontSize=21.sp,fontWeight=FontWeight.Medium)
                    val installed=GlassWidget.ids(this@MainActivity)
                    if(installed.isEmpty())Text("No MonoGlass widgets added yet.",color=MaterialTheme.colorScheme.secondary)
                    installed.forEach{wid->val p=store.widget(wid)?:Preset(name="Widget "+wid);Card(onClick={startActivity(Intent(this@MainActivity,WidgetEditorActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,wid).putExtra("editing",true))},colors=CardDefaults.cardColors(containerColor=MaterialTheme.colorScheme.surface)){Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(p.name);Text(p.type,color=MaterialTheme.colorScheme.secondary,fontSize=12.sp)};Text("Edit ›",color=MaterialTheme.colorScheme.secondary)}}}
                }
                if(page=="Settings"){

                    if(screen=="editor")OutlinedButton(onClick={settingsOpen=false},modifier=Modifier.fillMaxWidth()){Text("Return to widget editor")}
                    var query by rememberSaveable{mutableStateOf("")}
                    val showAppearance=query.isBlank() || listOf("appearance","wallpaper","default style","gallery density","adaptive contrast","reduce motion","fold display").any{it.contains(query.trim(),true)}
                    if(showAppearance)AppearancePanel({healthOpen=true}){query=it;scope.launch{scroll.scrollTo(0)}}
                    OutlinedTextField(query,{query=it.take(64)},label={Text("Search settings")},singleLine=true,
                        modifier=Modifier.fillMaxWidth().testTag("settings_search"),trailingIcon={if(query.isNotEmpty())TextButton({query=""}){Text("Clear")}})
                    val topics=remember{listOf(
                        "software update notifications alerts github release history install download",
                        "battery saver backup daily charging power",
                        "storage imports files delete cleanup photos",
                        "bluetooth accessory battery devices",
                        "theme appearance accent amoled lock screen preview tutorial getting started",
                        "widget health repair performance metrics rendering failures",
                        "music player spotify plexamp media access",
                        "local backups recovery restore versions",
                        "widget placement diagnostics",
                        "theme appearance accent amoled graphite obsidian",
                        "backup restore export zip import archive",
                        "home assistant"
                    )}
                    fun matches(words:String)=query.lowercase().trim().split(" ").all{it in words}
                    if(matches(topics[0])){
                        UpdatePanel()
                    }
                    if(matches(topics[1])){
                        MaintenanceOptions()
                    }
                    if(matches(topics[2])){
                        AssetStorage(draft)
                    }
                    if(matches(topics[3])){
                        AccessoryPicker()
                    }
                    if(matches(topics[4])){
                        Text("Studio theme",fontSize=21.sp,fontWeight=FontWeight.Medium)
                        TextButton(onClick={tutorial=true}){Text("Getting started")}
                        LockPreview(Preset(),settings=true)
                    }
                    if(matches(topics[5])){
                        WidgetHealth.performance(this@MainActivity)
                        if(!showAppearance)OutlinedButton(onClick={healthOpen=true},modifier=Modifier.fillMaxWidth().testTag("open_health")){Text("Widget health")}
                    }
                    if(matches(topics[6])){
                        PlayerPanel()
                    }
                    if(matches(topics[7])){
                        RecoveryPanel{drafts=store.drafts();saved=store.presets();folderFilter=null}
                    }
                    if(matches(topics[8])){
                        OutlinedButton(onClick={diagnostics=true},modifier=Modifier.fillMaxWidth()){Text("Widget placement diagnostics")}
                    }
                    if(matches(topics[9])){
                        listOf("Obsidian","Graphite","AMOLED").forEach{t->Row(Modifier.fillMaxWidth().clickable{onTheme(t)}.padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(32.dp).background(studioColors(t,"Theme").background,RoundedCornerShape(9.dp)));Text(if(t=="Obsidian")"Dark · Obsidian" else t,Modifier.weight(1f).padding(start=12.dp));RadioButton(selected=t==theme || (t=="Obsidian" && theme !in listOf("Graphite","AMOLED")),onClick={onTheme(t)})}}
                        AccentChooser(preferences,if(theme=="Follow system"){if(androidx.compose.foundation.isSystemInDarkTheme())"Obsidian" else "Light"}else theme)
                        Text("Choose a gray tone for app controls. Saved widgets keep their appearance.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                    }
                    if(matches(topics[10])){
                        HorizontalDivider()
                        Text("Backup and restore",fontSize=21.sp,fontWeight=FontWeight.Medium)
                        Text("Back up designs, drafts, folders, personal styles, theme and imported assets. Restore adds copies. Recently deleted designs, home screen placement and Home Assistant credentials stay on this phone.",fontSize=13.sp,color=MaterialTheme.colorScheme.secondary)
                        Button(enabled=!busy,onClick={archiveExport.launch("MonoGlass-backup.zip")},modifier=Modifier.fillMaxWidth()){Text("Create backup")}
                        OutlinedButton(enabled=!busy,onClick={archiveImport.launch(arrayOf("application/zip","application/octet-stream","application/x-zip-compressed"))},modifier=Modifier.fillMaxWidth()){Text("Restore / import archive")}
                    }
                    if(matches(topics[11])){
                        OutlinedButton(onClick={startActivity(Intent(this@MainActivity,HomeAssistantActivity::class.java).putExtra("settings",true))},modifier=Modifier.fillMaxWidth()){Text("Home Assistant connection")}
                    }
                    if(!showAppearance && !topics.any{matches(it)})Text("No matching settings")
                }
            if(notice.isNotEmpty())Text(notice,color=MaterialTheme.colorScheme.onSurface,fontSize=13.sp,modifier=Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface,RoundedCornerShape(12.dp)).padding(12.dp))
            Spacer(Modifier.height(8.dp))
            }
            if(splitGallery && stage!=null)GalleryStage(stage,wideFor(stage),Modifier.weight(.84f).fillMaxHeight(),
                details={detail=stage.title},edit={useTemplate(stage.title,appearance.template(stage.build()),if(wideFor(stage))"Wide" else "Large")})
            }
            }else{
                AdaptiveEditorBody(Modifier.weight(1f).fillMaxWidth(),preview={
                if(configuring&&saved.isNotEmpty()){Text("Use a saved preset",color=MaterialTheme.colorScheme.secondary);Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){saved.forEach{p->AssistChip(onClick={openDesign(p)},label={Text(p.name)})}}}
                Text("Customize "+draft.type.lowercase(),modifier=Modifier.testTag("basic_editor_page"),fontSize=23.sp,fontWeight=FontWeight.SemiBold)
                if(configuring){Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){Preset.types.forEach{t->FilterChip(selected=draft.type==t,onClick={openDesign(newPreset(t))},label={Text(t)})}}}
                Text("LIVE PREVIEW",fontSize=11.sp,letterSpacing=2.sp,color=MaterialTheme.colorScheme.secondary)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Small","Medium","Wide","Large").forEach{sz->FilterChip(selected=previewSize==sz,onClick={previewSize=sz},label={Text(sz)})}}
                Preview(draft,previewSize)
                },controls={
                editTools()
                KitPanel(draft){edit(it,"stack")}
                DraftNameField(draft.id,draft.name){next->edit(draft.copy(name=next),"name")}

                when(draft.type){
                    "Photo"->OutlinedButton(onClick={photo.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text("Choose photo")}
                    "Apps","App grid"->{
                        val max=if(draft.type=="App grid")12 else 4
                        OutlinedButton(onClick={appSearch="";chooseApps=true},modifier=Modifier.fillMaxWidth()){Text("Choose apps (${draft.apps.size}/$max)")}
                        Text("Icons use monochrome styling.")
                        if(draft.type=="App grid"){Setting("Columns",draft.columns,2..4,"",{edit(draft.copy(columns=it),"columns")});Toggle("Show app names",draft.labels){edit(draft.copy(labels=it))}}
                        if(draft.apps.isNotEmpty()){Text("App order",color=MaterialTheme.colorScheme.secondary);draft.apps.forEachIndexed{index,pkg->val label=remember(pkg){runCatching{packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg,0)).toString()}.getOrDefault(pkg)};Row(verticalAlignment=Alignment.CenterVertically){Text(label,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis);TextButton(enabled=index>0,onClick={val list=draft.apps.toMutableList();java.util.Collections.swap(list,index,index-1);edit(draft.copy(apps=list))}){Text("↑")};TextButton(enabled=index<draft.apps.lastIndex,onClick={val list=draft.apps.toMutableList();java.util.Collections.swap(list,index,index+1);edit(draft.copy(apps=list))}){Text("↓")}}}}
                    }
                    "Music"->{OutlinedButton(onClick={startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))},modifier=Modifier.fillMaxWidth()){Text("Enable notification access")};Toggle("Album artwork",draft.showArt){edit(draft.copy(showArt=it))};Toggle("Track progress and duration",draft.showProgress){edit(draft.copy(showProgress=it))};Text("Uses active media sessions. Resize larger to show artwork and progress.",color=MaterialTheme.colorScheme.secondary,fontSize=12.sp)}
                    "Text","Weather"->{val weather=draft.type=="Weather";OutlinedTextField(draft.title,{edit(draft.copy(title=it.take(160)),"title")},label={Text(if(weather)"Latitude" else "Title")},modifier=Modifier.fillMaxWidth());OutlinedTextField(draft.subtitle,{edit(draft.copy(subtitle=it.take(200)),"subtitle")},label={Text(if(weather)"Longitude" else "Subtitle")},modifier=Modifier.fillMaxWidth());if(weather)Text("Open-Meteo · °F · coordinates are sent to the weather service when refreshed.",color=MaterialTheme.colorScheme.secondary,fontSize=12.sp)}
                }
                Text("Appearance",fontSize=21.sp,fontWeight=FontWeight.Medium)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Glass","Solid","Clear").forEach{style->FilterChip(selected=draft.glassStyle==style,onClick={edit(draft.copy(glassStyle=style))},label={Text(style)})}}
                PresetPanel(draft){edit(it)}
                StylePanel(draft){edit(it,"style")}
                GlassControls(draft){edit(it,"glass")}
                Setting("Glass opacity",draft.opacity,0..100,"%",{edit(draft.copy(opacity=it),"opacity")})
                Setting("Corner radius",draft.radius,0..40," dp",{edit(draft.copy(radius=it),"radius")})
                TextButton(onClick={simpleMore=!simpleMore}){Text(if(simpleMore)"Hide more options" else "More appearance options")}
                if(simpleMore){
                if(draft.type!="Custom")Toggle("Show widget type label",draft.showHeader){edit(draft.copy(showHeader=it))}
                if(draft.type!="Custom"){Text("Text alignment",color=MaterialTheme.colorScheme.secondary)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf("Left","Center","Right").forEach{a->FilterChip(selected=draft.alignment==a,onClick={edit(draft.copy(alignment=a))},label={Text(a)})}}}
                Setting("Border thickness",draft.borderWidth,0..5," dp",{edit(draft.copy(borderWidth=it),"borderWidth")})
                Setting("Border opacity",draft.border,0..100,"%",{edit(draft.copy(border=it),"border")})
                if(draft.type!="Custom"){Setting("Padding",draft.padding,4..32," dp",{edit(draft.copy(padding=it),"padding")})
                Setting("Text scale",draft.font,70..140,"%",{edit(draft.copy(font=it),"font")})
                Text("Text color",color=MaterialTheme.colorScheme.secondary);Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(12.dp)){BlackStyle.ink.forEach{hex->Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(Color(android.graphics.Color.parseColor(hex))).border(if(draft.color==hex)3.dp else 1.dp,if(draft.color==hex)Color(0xFFa2a2a2)else Color(0xFF565656),RoundedCornerShape(12.dp)).clickable{edit(draft.copy(color=hex))})}}
                }
                OutlinedTextField(draft.folder,{edit(draft.copy(folder=it.take(60)),"folder")},label={Text("Folder (optional)")},singleLine=true,modifier=Modifier.fillMaxWidth())
                OutlinedButton(onClick={edit(StudioThemes.apply(draft,theme))}){Text("Reset to white text")}
                OutlinedButton(enabled=!busy,onClick={shareDesign(draft)},modifier=Modifier.fillMaxWidth()){Text("Share design with assets")}
                OutlinedButton(onClick={export.launch("MonoGlass-"+draft.type+".json")},modifier=Modifier.fillMaxWidth()){Text("Export preset")}
                }
                SmartRulePanel(draft){edit(it)}
                if(widgetId<=AppWidgetManager.INVALID_APPWIDGET_ID)TextButton(onClick={manual()}){Text("Need help adding?")}
                if(notice.isNotEmpty())Text(notice,color=MaterialTheme.colorScheme.onSurface,fontSize=13.sp)
                })
            }
            if(editing){
                HorizontalDivider()
                Row(Modifier.fillMaxWidth().padding(bottom=8.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    if(widgetId<=AppWidgetManager.INVALID_APPWIDGET_ID)OutlinedButton(onClick={save()}){Text("Save")}
                    Button(onClick={pin()},modifier=Modifier.weight(1f)){Text(if(widgetId>AppWidgetManager.INVALID_APPWIDGET_ID)"Apply changes" else "Add to home screen")}
                }
            }
        }
        }
            }
            if(!canvasFocused){
                if(editing && (draft.type!="Custom" || advancedMode))RevisionTools(if(configuring)0 else widgetId,history.original,draft){edit(it)}
                if(!editing || draft.type!="Custom" || advancedMode)StudioNavigation(selected=if(settingsOpen)"Settings" else if(editing)"Editor" else libraryTab,onNavigate={navigate(it)})
            }
        }
        if(tutorial)StudioWelcome{tutorial=false;store.seenTutorial()}
        if(healthOpen)WidgetHealthDialog{healthOpen=false}
        if(diagnostics){val report=remember{StudioDiagnostics.report(this@MainActivity)};AlertDialog(onDismissRequest={diagnostics=false},title={Text("Local diagnostics")},text={Column(Modifier.heightIn(max=360.dp).verticalScroll(rememberScrollState())){Text("Local display sizes, widget types, update times and error types. Review before sharing.",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary);Text(report,fontSize=12.sp)}},confirmButton={TextButton(onClick={val clipboard=getSystemService(android.content.ClipboardManager::class.java);clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("MonoGlass diagnostics",report));diagnostics=false;notice="Diagnostics copied"}){Text("Copy")}},dismissButton={TextButton(onClick={StudioDiagnostics.clear(this@MainActivity);diagnostics=false}){Text("Clear log")}})}
        if(folderTarget!=null)AlertDialog(onDismissRequest={folderTarget=null},title={Text("Move to folder")},text={Column{OutlinedTextField(folderName,{folderName=it.take(60)},label={Text("Folder name")},singleLine=true);saved.map{it.folder}.distinct().forEach{f->TextButton(onClick={folderName=f}){Text(f.ifBlank{"Unfiled"})}}}},confirmButton={TextButton(onClick={folderTarget?.let{store.save(it.copy(folder=folderName.trim()));saved=store.presets()};folderTarget=null;folderFilter=null}){Text("Move")}},dismissButton={TextButton(onClick={folderTarget=null}){Text("Cancel")}})
        if(chooseApps){val apps=remember{val i=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);packageManager.queryIntentActivities(i,0).distinctBy{it.activityInfo.packageName}.sortedBy{it.loadLabel(packageManager).toString().lowercase()}};AlertDialog(onDismissRequest={chooseApps=false},title={Text(if(draft.type=="App grid")"Choose up to 12 apps" else "Choose up to 4 apps")},text={Column{OutlinedTextField(appSearch,{appSearch=it},label={Text("Search apps")},singleLine=true,modifier=Modifier.fillMaxWidth());Column(Modifier.heightIn(max=350.dp).verticalScroll(rememberScrollState())){apps.filter{it.loadLabel(packageManager).toString().contains(appSearch,true)}.forEach{a->val pkg=a.activityInfo.packageName;Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked=pkg in draft.apps,onCheckedChange={checked->if(!checked)edit(draft.copy(apps=draft.apps-pkg))else if(draft.apps.size<(if(draft.type=="App grid")12 else 4))edit(draft.copy(apps=draft.apps+pkg))});Text(a.loadLabel(packageManager).toString())}}}}},confirmButton={TextButton(onClick={chooseApps=false}){Text("Done")}})}
    }
}
class WidgetEditorActivity:MainActivity()
class StudioHomeActivity:MainActivity()
class StudioSettingsActivity:MainActivity()

private fun newPreset(t:String)=if(t=="Weather")Preset(name="Black weather",type=t,title="41.8781",subtitle="-87.6298")else if(t=="Custom")Preset(name="Untitled widget",type=t)else Preset(name="Black ${t.lowercase()}",type=t)
private fun symbol(t:String)=when(t){"Clock"->"◷";"Photo"->"▧";"Apps","App grid"->"▦";"Music"->"♫";"Weather"->"☁";"Battery"->"▰";"Custom"->"⊞";else->"Aa"}
@Composable private fun Setting(label:String,value:Int,range:IntRange,unit:String,onChange:(Int)->Unit){Column{Row(Modifier.fillMaxWidth()){Text(label,modifier=Modifier.weight(1f));Text("$value$unit",color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)};Slider(value=value.toFloat(),onValueChange={onChange(it.toInt())},valueRange=range.first.toFloat()..range.last.toFloat())}}
@Composable private fun Toggle(label:String,checked:Boolean,onChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,modifier=Modifier.weight(1f));Switch(checked,onChange)}}
@Composable internal fun Preview(p:Preset,previewSize:String){val c=LocalContext.current;val p=remember(p,c){BlackStyle.display(p,c)};val foreground=foregroundPreview();val color=Color(android.graphics.Color.parseColor(p.color));val shape=with(p.finish.corners.ifEmpty{List(4){p.radius}}){RoundedCornerShape(get(0).dp,get(1).dp,get(2).dp,get(3).dp)};var time by remember{mutableStateOf(java.util.Date())};LaunchedEffect(foreground,p.type){if(foreground&&p.type in listOf("Clock","Music","Battery","Weather"))while(true){time=java.util.Date();delay(if(p.type=="Clock"||p.type=="Music")1000L else 5000L)}};val bitmap=remember(p.photo,p.finish,p.radius,previewSize){if(p.photo.isNotBlank())GlassArt.photo(c,p,if(previewSize=="Small")168 else if(previewSize=="Wide")480 else 450,when(previewSize){"Small"->168;"Wide"->218;"Large"->450;else->300},1.5f)else null}; val ctrl=remember(time,p.type){if(p.type=="Music")Music.controller(c) else null}; val music=ctrl?.metadata;val art=remember(music){Music.art(ctrl)}; val height=when(previewSize){"Small"->112;"Wide"->145;"Large"->300;else->200};val targetWidth=when(previewSize){"Small"->112;"Wide"->320;"Large"->300;else->300};val align=when(p.alignment){"Center"->Alignment.CenterHorizontally;"Right"->Alignment.End;else->Alignment.Start}
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("live_preview_"+previewSize).height((height+32).dp).clip(RoundedCornerShape(20.dp)).background(Brush.linearGradient(listOf(Color(0xFF787878),Color(0xFF252525),Color(0xFFa8a8a8),Color(0xFF171717)))).padding(16.dp),contentAlignment=Alignment.Center){
        val width=minOf(maxWidth,targetWidth.dp)
        val scale=width.value / targetWidth
        val background=remember(p.color,p.opacity,p.radius,p.border,p.borderWidth,p.glassStyle,p.gradientStart,p.gradientEnd,p.gradientAngle,p.highlight,p.frost,p.innerShade,p.edgeGlow,p.glowColor,p.finish,targetWidth,height){
            WidgetImages.background((targetWidth*1.5f).toInt(),(height*1.5f).toInt(),1.5f,p)
        }
        Box(Modifier.requiredSize(targetWidth.dp,height.dp).graphicsLayer{scaleX=scale;scaleY=scale}.clip(shape)){
            Image(background.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
            Box(Modifier.fillMaxSize().graphicsLayer{alpha=p.layout.alpha/100f}){
            if(p.type=="Photo"&&bitmap!=null){Image(bitmap.asImageBitmap(),contentDescription="Photo preview",contentScale=ContentScale.Crop,modifier=Modifier.fillMaxSize())}else Column(Modifier.fillMaxSize().padding(p.padding.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=align){if(p.showHeader){Text(p.type.uppercase(),fontSize=11.sp,color=color.copy(alpha=.7f),letterSpacing=1.8.sp);Spacer(Modifier.height(5.dp))};when(p.type){
                "Clock"->{Text(android.text.format.DateFormat.getTimeFormat(c).format(time),fontSize=(40*p.font/100).sp,color=color,fontWeight=FontWeight.Bold);Text(java.text.SimpleDateFormat("EEE, MMM d",java.util.Locale.getDefault()).format(time),color=color.copy(alpha=.75f))}
                "Apps"->{if(p.apps.isEmpty())Text("Choose apps",color=color)else p.apps.take(3).forEach{pkg->val data=remember(pkg,p.monochrome){runCatching{val pm=c.packageManager;val i=pm.getApplicationInfo(pkg,0);pm.getApplicationLabel(i).toString() to GlassArt.icon(pm.getApplicationIcon(i),p.monochrome)}.getOrNull()};if(data!=null)Row(verticalAlignment=Alignment.CenterVertically,modifier=Modifier.padding(vertical=2.dp)){Image(data.second.asImageBitmap(),null,modifier=Modifier.size(24.dp));Spacer(Modifier.width(8.dp));Text(data.first,color=color,maxLines=1,overflow=TextOverflow.Ellipsis)}}}
                "App grid"->{if(p.apps.isEmpty())Text("Choose apps",color=color)else{val cols=if(previewSize=="Small")minOf(p.columns,3)else p.columns;val rows=((height-p.padding*2)/(if(p.labels)58 else 44)).coerceAtLeast(1);p.apps.take(cols*rows).chunked(cols).forEach{packages->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.Center){packages.forEach{pkg->val data=remember(pkg,p.monochrome){runCatching{val pm=c.packageManager;val i=pm.getApplicationInfo(pkg,0);pm.getApplicationLabel(i).toString() to GlassArt.icon(pm.getApplicationIcon(i),p.monochrome)}.getOrNull()};Column(Modifier.weight(1f).padding(3.dp),horizontalAlignment=Alignment.CenterHorizontally){if(data!=null){Image(data.second.asImageBitmap(),null,modifier=Modifier.size(36.dp));if(p.labels)Text(data.first,fontSize=10.sp,color=color,maxLines=1,overflow=TextOverflow.Ellipsis)}}};repeat(cols-packages.size){Spacer(Modifier.weight(1f))}}}}}
                "Music"->{if(p.showArt&&art!=null&&height>=160)Image(art.asImageBitmap(),"Album artwork",modifier=Modifier.size(48.dp).clip(RoundedCornerShape(5.dp)));Text(music?.getString(MediaMetadata.METADATA_KEY_TITLE)?:"Nothing playing",fontSize=(19*p.font/100).sp,color=color,maxLines=1,overflow=TextOverflow.Ellipsis);Text(music?.getString(MediaMetadata.METADATA_KEY_ARTIST)?:"Media controls",color=color.copy(alpha=.75f),fontSize=13.sp);val duration=music?.getLong(MediaMetadata.METADATA_KEY_DURATION)?:0L;val pos=Music.position(ctrl,duration);if(p.showProgress&&duration>0&&height>=115){LinearProgressIndicator(progress={(pos.toFloat()/duration).coerceIn(0f,1f)},modifier=Modifier.fillMaxWidth().padding(top=4.dp),color=color,trackColor=color.copy(alpha=.2f));Text(Music.format(pos)+" / "+Music.format(duration),fontSize=10.sp,color=color.copy(alpha=.75f))};Row(Modifier.fillMaxWidth().padding(top=4.dp),horizontalArrangement=Arrangement.SpaceEvenly){Text("◀",color=color);Text("▶",color=color);Text("▶▶",color=color)}}
                else->{val pair=when(p.type){"Weather"->Weather.cached(c,p)?: ("—°" to "Weather loads after adding widget");"Battery"->"${(c.getSystemService(android.os.BatteryManager::class.java)?.getIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1)}%" to "Battery level";"Photo"->"Choose photo" to "From your gallery";else->p.title to p.subtitle};Text(pair.first,fontSize=(26*p.font/100).sp,color=color,fontWeight=FontWeight.SemiBold,maxLines=2,overflow=TextOverflow.Ellipsis);Text(pair.second,color=color.copy(alpha=.75f),fontSize=(13*p.font/100).sp,maxLines=2,overflow=TextOverflow.Ellipsis)}
            }}
            }
        }
    }
}

// Send edits directly to the retained draft, including the last change before recreation.
// The cursor belongs to the field. The model owns the text, including undo and redo.
@Composable private fun DraftNameField(id:String,name:String,change:(String)->Unit){
    var field by remember(id){mutableStateOf(androidx.compose.ui.text.input.TextFieldValue(name))}
    val current=if(field.text==name)field else androidx.compose.ui.text.input.TextFieldValue(name,androidx.compose.ui.text.TextRange(name.length))
    OutlinedTextField(value=current,onValueChange={next->
        val value=if(next.text.length<=80)next else next.copy(text=next.text.take(80))
        field=value
        if(value.text!=name)change(value.text)
    },label={Text("Preset name")},singleLine=true,modifier=Modifier.fillMaxWidth().testTag("preset_name"))
}

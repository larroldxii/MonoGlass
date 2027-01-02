package com.l4rxi.monoglass

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import android.os.ParcelFileDescriptor
import android.content.Intent
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StudioNavigationTest {
    @Test fun liveFramesAndStaticFallback(){
        val c=compose.activity
        val clock=LiveGallery.designs.first().build()
        val frames=LiveMotion.loop(c,clock,440,200,1f)
        if(savingPower(c) || LiveMotion.reduced(c))check(frames.isEmpty())
        else check(frames.size==LiveMotion.frames)
        compose.runOnUiThread{
            val parent=android.widget.FrameLayout(c)
            val view=GlassWidget.views(c,-1,clock,440,200).apply(c,parent)
            val loop=view.findViewById<android.widget.ViewFlipper>(R.id.live_loop)
            check((loop?.childCount?:0)==frames.size)
            val still=clock.copy(kit=clock.kit.copy(home=clock.kit.home.copy(live=false)))
            val plain=GlassWidget.views(c,-1,still,440,200).apply(c,parent)
            check(plain.findViewById<android.view.View>(R.id.live_loop)==null)
        }
    }

    @Test fun musicLoopsShowInPlace(){
        val c=compose.activity
        for((title,look) in listOf("Now playing" to "Record","Now playing" to "Wave","Vinyl player" to "Deck","Vinyl player" to "Close-up")){
            val base=StudioLibrary.designs.first{it.title==title}.build()
            val p=StudioParts.forSize(base.copy(kit=base.kit.copy(home=base.kit.home.copy(sizes=look))),370,217)
            val loop=PlayerParts.frames(p,p.layers.first(PlayerParts::moving),740f,434f,2f,GallerySamples.art(0),"Song",1f,0L)
            check(loop.frames.size==24 && loop.frames.all{it.allocationByteCount<=65536})
            compose.runOnUiThread{
                val remote=android.widget.RemoteViews(c.packageName,R.layout.music_widget)
                PlayerParts.show(c,remote,loop,740f,434f)
                val view=remote.apply(c,android.widget.FrameLayout(c))
                view.measure(android.view.View.MeasureSpec.makeMeasureSpec(740,android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(434,android.view.View.MeasureSpec.EXACTLY))
                view.layout(0,0,740,434)
                check(view.findViewById<android.widget.ViewFlipper>(R.id.live_loop).childCount==24)
                val shot=android.graphics.Bitmap.createBitmap(740,434,android.graphics.Bitmap.Config.ARGB_8888)
                view.draw(android.graphics.Canvas(shot))
                fun lit(x:Int,y:Int)=android.graphics.Color.alpha(shot.getPixel(x,y))>0 && android.graphics.Color.red(shot.getPixel(x,y))>40
                val b=loop.box
                // Something bright inside the moving part, and nothing outside it.
                check((b.left.toInt() until b.right.toInt()).any{lit(it,(b.top+b.height()*.25f).toInt()) || lit(it,b.centerY().toInt())}){look}
                check((0 until 740).none{lit(it,3)}){look}
            }
        }
    }

    @Test fun checklistDesignsKeepTheirTapsOnTheTasks(){
        val c=compose.activity
        val base=StudioLibrary.designs.single{it.title=="Today's checklist"}.build()
        compose.runOnUiThread{for((look,count) in listOf("Big list" to 3,ListArt.RING to 3,ListArt.ONE to 3)){
            val density=c.resources.displayMetrics.density
            val w=(370*density).toInt();val h=(434*density).toInt()
            val view=GlassWidget.views(c,-1,SizeForms.choose(base,look),370,434).apply(c,android.widget.FrameLayout(c))
            view.measure(android.view.View.MeasureSpec.makeMeasureSpec(w,android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(h,android.view.View.MeasureSpec.EXACTLY))
            view.layout(0,0,w,h)
            val found=ArrayList<android.view.View>()
            view.findViewsWithText(found,"Open, ",android.view.View.FIND_VIEWS_WITH_CONTENT_DESCRIPTION)
            check(found.size==count && found.all{it.hasOnClickListeners() && it.width>200*density && it.height>=36*density}){"$look ${found.map{it.width to it.height}}"}
        }}
    }

    @Test fun analogHandsFillTheirFace(){
        assumeTrue(android.os.Build.VERSION.SDK_INT>=31)
        val c=compose.activity
        val base=StudioLibrary.designs.single{it.title=="Orbit"}.build()
        compose.runOnUiThread{for(look in SizeForms.dials){
            val p=base.copy(kit=base.kit.copy(home=base.kit.home.copy(sizes=look)))
            val density=c.resources.displayMetrics.density
            val w=(370*density).toInt();val h=(434*density).toInt()
            val view=GlassWidget.views(c,-1,p,370,434).apply(c,android.widget.FrameLayout(c))
            view.measure(android.view.View.MeasureSpec.makeMeasureSpec(w,android.view.View.MeasureSpec.EXACTLY),
                android.view.View.MeasureSpec.makeMeasureSpec(h,android.view.View.MeasureSpec.EXACTLY))
            view.layout(0,0,w,h)
            val clock=view.findViewById<android.widget.AnalogClock>(R.id.layer_analog)
            check(clock.width>240*density && kotlin.math.abs(clock.width-clock.height)<=2){look}
            // Hands only, drawn at the full size of the face.
            val shot=android.graphics.Bitmap.createBitmap(clock.width,clock.height,android.graphics.Bitmap.Config.ARGB_8888)
            clock.draw(android.graphics.Canvas(shot))
            val middle=clock.width/2
            val reach=(0 until clock.width step 2).flatMap{x->(0 until clock.height step 2).filter{android.graphics.Color.alpha(shot.getPixel(x,it))>128}
                .map{y->kotlin.math.hypot((x-middle).toDouble(),(y-middle).toDouble())}}.maxOrNull()?:0.0
            val expected=(if(look=="Hands").395 else .304)*clock.width
            check(kotlin.math.abs(reach-expected)<clock.width*.03){"$look $reach $expected"}
        }}
    }

    @Test fun cityDialsRunOnTheirOwnTime(){
        assumeTrue(android.os.Build.VERSION.SDK_INT>=31)
        val c=compose.activity
        val p=SizeForms.choose(StudioLibrary.designs.single{it.title=="Across the world"}.build(),"Dials")
        compose.runOnUiThread{
            val view=GlassWidget.views(c,-1,p,370,434).apply(c,android.widget.FrameLayout(c))
            fun clocks(v:android.view.View):List<android.widget.AnalogClock> = when(v){
                is android.widget.AnalogClock->listOf(v)
                is android.view.ViewGroup->(0 until v.childCount).flatMap{clocks(v.getChildAt(it))}
                else->emptyList()
            }
            val zones=clocks(view).map{it.timeZone}
            check(zones==listOf("America/Chicago","Europe/London","Asia/Tokyo")){zones}
        }
    }

    @Test fun liveHostCyclesAndPauses(){
        assumeTrue(InstrumentationRegistry.getArguments().getString("hostManager")=="true")
        val c=compose.activity
        val manager=android.appwidget.AppWidgetManager.getInstance(c)
        val host=android.appwidget.AppWidgetHost(c,68021)
        val id=host.allocateAppWidgetId()
        val store=Store(c)
        val prefs=c.getSharedPreferences("studio_power",0)
        val previous=manualSaver(c)
        try{
            check(manager.bindAppWidgetIdIfAllowed(id,android.content.ComponentName(c,GlassWidget::class.java)))
            lateinit var view:android.appwidget.AppWidgetHostView
            compose.runOnUiThread{
                host.startListening()
                view=host.createView(c,id,manager.getAppWidgetInfo(id))
                c.addContentView(view,android.view.ViewGroup.LayoutParams(680,340))
            }
            store.bind(id,LiveGallery.designs.first().build())
            GlassWidget.render(c,id)
            fun loop()=view.findViewById<android.widget.ViewFlipper>(R.id.live_loop)
            compose.waitUntil(10000){compose.runOnUiThread{(loop()?.displayedChild?:0)>0}}
            val dash=LiveGallery.designs.last().build()
            store.bind(id,dash)
            GlassWidget.render(c,id)
            compose.waitUntil(10000){compose.runOnUiThread{view.findViewById<android.view.View>(R.id.layer_hit)!=null}}
            compose.runOnUiThread{check(view.findViewById<android.view.View>(R.id.layer_hit).performClick())}
            compose.waitUntil(10000){HomePanels.current(c,id,dash)[HomePanels.stats]==1}
            store.bind(id,LiveGallery.designs.first().build())
            GlassWidget.render(c,id)
            compose.waitUntil(10000){compose.runOnUiThread{loop()!=null}}
            prefs.edit().putBoolean("save",true).apply()
            LiveMotion.refresh(c)
            compose.waitUntil(10000){compose.runOnUiThread{loop()==null && view.findViewById<android.view.View>(R.id.custom_bitmap)!=null}}
        }finally{
            prefs.edit().putBoolean("save",previous).apply()
            host.stopListening()
            host.deleteHost()
            store.remove(id)
            WidgetHealth.remove(c,id)
            StackEngine.clear(c,id)
        }
    }

    @Test fun openWidgetManager(){
        navigate("Library")
        compose.onNodeWithTag("widget_manager").performScrollTo().performClick()
        waitForTag("installed_widgets")
        if(GlassWidget.ids(compose.activity).isEmpty())
            compose.onNodeWithText("No home widgets yet",substring=true).assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
    }

    // Opt in only on disposable emulators with appwidget grantbind for the test host.
    @Test fun installedWidgetManagement(){
        assumeTrue(InstrumentationRegistry.getArguments().getString("hostManager")=="true")
        val c=compose.activity
        val manager=android.appwidget.AppWidgetManager.getInstance(c)
        val host=android.appwidget.AppWidgetHost(c,65021)
        val store=Store(c)
        val ids=List(2){host.allocateAppWidgetId()}
        val (a,b)=ids
        try{
            ids.forEach{check(manager.bindAppWidgetIdIfAllowed(it,android.content.ComponentName(c,GlassWidget::class.java)))}
            compose.waitForIdle()
            store.bind(a,QuickStyles.apply(StudioLibrary.designs.first{it.title=="Time / mono"}.build(),"Invisible"))
            store.bind(b,StudioLibrary.designs.first{it.title=="Month at a glance"}.build())
            val first=store.widget(a)!!
            val second=store.widget(b)!!
            check(InstalledWidgets.link(c,a,setOf(b))==1)
            val next=QuickStyles.apply(first,"Frost")
            store.bind(a,next)
            GlassWidget.render(c,a)
            check(InstalledWidgets.afterEdit(c,a,first,next)==0)
            check(store.widget(b)!!.glassStyle==next.glassStyle)
            check(store.widget(b)!!.layers==second.layers)
            check(InstalledWidgets.replace(c,a,store.widget(a)!!,second))
            check(InstalledWidgets.peers(c,b).isEmpty())
            val previous=InstalledWidgets.history(c,a).first().preset
            check(previous.id==first.id)
            check(InstalledWidgets.replace(c,a,store.widget(a)!!,previous))
            check(store.widget(a)!!.id==first.id)
            navigate("Library")
            compose.onNodeWithTag("widget_manager").performScrollTo().performClick()
            waitForTag("installed_$a")
            compose.onAllNodesWithText("Health").onFirst().performScrollTo().performClick()
            waitForTag("widget_health")
        }finally{
            host.deleteHost()
            ids.forEach{store.remove(it);WidgetHealth.remove(c,it);StackEngine.clear(c,it)}
        }
    }

    @get:Rule val compose = createAndroidComposeRule<StudioHomeActivity>()

    @Before fun dismissWelcome() {
        compose.waitForIdle()
        if (compose.onAllNodesWithText("Get started").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Get started").performClick()
        }
    }

    private fun navigate(page: String) {
        val tab=compose.onNodeWithTag("nav_"+page,useUnmergedTree=true)
        val expected=when(page){"Gallery"->"gallery_page";"Library"->"library_page";"Create"->"create_page";else->"settings_page"}
        try{
            tab.assertIsDisplayed().performTouchInput{click()}
            waitForTag(expected)
            tab.assertIsSelected()
            compose.onNodeWithTag(expected,useUnmergedTree=true).assertIsDisplayed()
        }catch(t:Throwable){
            runCatching{compose.onRoot(useUnmergedTree=true).printToLog("MonoGlassNav")}
            throw AssertionError("Touch navigation to $page did not show $expected",t)
        }
    }

    private fun openSection(name:String){
        navigate("Settings")
        compose.onNodeWithTag("settings_"+name).performScrollTo().performClick()
        waitForTag("settings_back")
    }

    /** Preview, Compare and Inspect are in the menu of each gallery card. */
    private fun cardMenu(title:String,item:String){
        waitForTag("more_"+title)
        compose.onNodeWithTag("more_"+title).performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        waitForTag(item+title)
        compose.onNodeWithTag(item+title).performClick()
        compose.waitForIdle()
    }

    private fun openClassic(type:String) {
        if(compose.onAllNodesWithTag("create_"+type,useUnmergedTree=true).fetchSemanticsNodes().isEmpty())
            compose.onNodeWithTag("classic_types").performScrollTo().performClick()
        compose.onNodeWithTag("create_"+type,useUnmergedTree=true).performScrollTo().performClick()
    }

    /** The keyboard opens a moment after a field gets focus and moves the page under the next tap. */
    private fun SemanticsNodeInteraction.type(text:String){
        performTextReplacement(text)
        compose.waitForIdle()
        androidx.test.espresso.Espresso.closeSoftKeyboard()
        compose.waitForIdle()
        // Closing it moves the page too. Wait for the final bounds before the next tap.
        if(android.os.Build.VERSION.SDK_INT>=30){
            val decor=compose.activity.window.decorView
            compose.runOnIdle{decor.windowInsetsController?.hide(android.view.WindowInsets.Type.ime())}
            compose.waitUntil(5000){decor.rootWindowInsets?.isVisible(android.view.WindowInsets.Type.ime())!=true}
        }
        // A page with a running animation never goes quiet, so this wait may time out.
        runCatching{InstrumentationRegistry.getInstrumentation().uiAutomation.waitForIdle(300,3000)}
        compose.waitForIdle()
    }

    private fun waitForTag(tag:String){
        try{
            compose.waitUntil(timeoutMillis=10000){compose.onAllNodesWithTag(tag,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
        }catch(t:ComposeTimeoutException){
            val config=compose.activity.resources.configuration
            throw AssertionError("Missing $tag at ${config.screenWidthDp} x ${config.screenHeightDp} dp",t)
        }
        compose.waitForIdle()
    }

    private fun shell(command:String):String{
        val descriptor=InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
        return ParcelFileDescriptor.AutoCloseInputStream(descriptor).bufferedReader().use{it.readText()}
    }

    @Test fun liveWindowResizePreservesClockDraft(){
        // Never override the display dimensions on a personal phone; CI opts in explicitly.
        assumeTrue(InstrumentationRegistry.getArguments().getString("monoglassResizeTest")=="true")
        val original=Regex("Override size: (\\d+x\\d+)").find(shell("wm size"))?.groupValues?.get(1)
        try{
            shell("wm size 800x1600")
            compose.waitUntil(timeoutMillis=10000){compose.activity.resources.configuration.screenWidthDp<600}
            navigate("Create")
            openClassic("Clock")
            waitForTag("editor_compact")
            val name=compose.onNodeWithTag("preset_name")
            name.performScrollTo().type("Live fold test")
            compose.waitForIdle()
            name.assert(hasText("Live fold test"))
            compose.activityRule.scenario.onActivity{activity->
                val view=activity.window.decorView
                activity.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                    ?.hideSoftInputFromWindow(view.windowToken,0)
                activity.currentFocus?.clearFocus()
            }
            compose.waitForIdle()
            shell("wm size 1600x2000")
            compose.waitUntil(timeoutMillis=10000){compose.activity.resources.configuration.screenWidthDp>=600}
            waitForTag("editor_split")
            name.performScrollTo().assert(hasText("Live fold test"))
            compose.onNodeWithTag("edit_compare").performScrollTo().performClick()
            waitForTag("compare_Before")
            compose.onNodeWithTag("compare_Before",useUnmergedTree=true).assert(hasText("Before · Black clock"))
            compose.onNodeWithTag("compare_After",useUnmergedTree=true).assert(hasText("After · Live fold test"))
            compose.onNodeWithText("Done").performClick()
            compose.onNodeWithTag("header_settings",useUnmergedTree=true).performTouchInput{click()}
            assertSettings()
            shell("wm size 800x1600")
            compose.waitUntil(timeoutMillis=10000){compose.activity.resources.configuration.screenWidthDp<600}
            assertSettings()
            compose.onNodeWithText("Return to widget editor").performScrollTo().performTouchInput{click()}
            waitForTag("editor_compact")
            name.performScrollTo().assert(hasText("Live fold test"))
            compose.onNodeWithTag("nav_Settings",useUnmergedTree=true).assertIsDisplayed()
        }finally{
            shell(if(original==null)"wm size reset" else "wm size $original")
        }
    }

    private fun assertSettings() {
        compose.onNodeWithTag("settings_page",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("settings_Updates",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("nav_Settings").assertIsDisplayed()
        compose.onNodeWithTag("nav_Explore").assertDoesNotExist()
        compose.onNodeWithTag("nav_Gallery").assertIsDisplayed()
    }

    @Test fun settingsOpensFromGalleryAndBottomNavigationRemainsVisible() {
        compose.onNodeWithTag("header_settings",useUnmergedTree=true).assertIsDisplayed().performTouchInput{click()}
        assertSettings()
        navigate("Create")
        compose.onNodeWithText("Start with a widget").assertIsDisplayed()
        navigate("Library")
        compose.onNodeWithTag("library_page",useUnmergedTree=true).assertIsDisplayed()
        navigate("Gallery")
        compose.onNodeWithTag("gallery_page").assertIsDisplayed()
    }

    @Test fun settingsOpensFromClockEditorAndSurvivesRecreation() {
        navigate("Create")
        openClassic("Clock")
        compose.onNodeWithTag("basic_editor_page",useUnmergedTree=true).assertIsDisplayed()
        val bounds=compose.onNodeWithTag("adaptive_editor",useUnmergedTree=true).fetchSemanticsNode().boundsInRoot
        val density=compose.activity.resources.displayMetrics.density
        val split=StudioLayout.split((bounds.width/density).toInt(),(bounds.height/density).toInt())
        compose.onNodeWithTag(if(split)"editor_split" else "editor_compact",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("header_settings",useUnmergedTree=true).assertIsDisplayed().performTouchInput{click()}
        assertSettings()
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performScrollTo().performClick()
        compose.onNodeWithText("Customize clock").assertIsDisplayed()
        compose.onNodeWithTag("nav_Settings").assertIsDisplayed()
        navigate("Settings")
        assertSettings()
        navigate("Gallery")
        compose.onNodeWithTag("gallery_page").assertIsDisplayed()
    }

    @Test fun draftNameSurvivesActivityRecreation(){
        navigate("Create")
        openClassic("Clock")
        val name=compose.onNodeWithTag("preset_name")
        repeat(3){i->
            val expected="Fold test draft "+i
            name.performScrollTo().type(expected)
            compose.activityRule.scenario.recreate()
            compose.waitForIdle()
            compose.onNodeWithTag("basic_editor_page",useUnmergedTree=true).assertExists()
            name.performScrollTo().assert(hasText(expected))
        }
        compose.onNodeWithTag("nav_Settings",useUnmergedTree=true).assertIsDisplayed()
    }

    @Test fun draftsResumeAndClearIndependently() {
        val store = Store(compose.activity.applicationContext)
        val name = compose.onNodeWithTag("preset_name")
        fun startDraft(type: String, title: String, size: String) {
            navigate("Create")
            openClassic(type)
            compose.onNodeWithText(size).performScrollTo().performClick()
            name.performScrollTo().type(title)
        }

        val runId = java.util.UUID.randomUUID().toString().take(6)
        val firstName = "Unfinished clock $runId"
        val secondName = "Unfinished text $runId"
        startDraft("Clock", firstName, "Wide")
        navigate("Gallery")
        startDraft("Text", secondName, "Small")
        navigate("Gallery")
        compose.onNodeWithText("Continue editing · $secondName").assertIsDisplayed()
        compose.activityRule.scenario.recreate()

        val first = store.drafts().single { it.preset.name == firstName }
        val second = store.drafts().single { it.preset.name == secondName }
        navigate("Create")
        compose.onNodeWithTag("drafts").performScrollToKey(first.preset.id)
        compose.onNodeWithTag("resume_draft_" + first.preset.id).performScrollTo().performClick()
        name.performScrollTo().assert(hasText(firstName))
        compose.onNodeWithText("Wide").performScrollTo().assertIsSelected()
        compose.onNodeWithText("Save").assertIsDisplayed().performClick()
        navigate("Create")
        check(store.presets().any { it.id == first.preset.id && it.name == firstName })
        check(store.drafts().none { it.preset.id == first.preset.id })
        check(store.drafts().any { it.preset.id == second.preset.id && it.previewSize == "Small" })

        compose.onNodeWithTag("drafts").performScrollToKey(second.preset.id)
        compose.onNodeWithTag("discard_draft_" + second.preset.id).performScrollTo().performClick()
        check(store.drafts().none { it.preset.id == second.preset.id })
        check(store.presets().none { it.id == second.preset.id })
    }

    @Test fun startersOpenTheQuickEditorAndOnlyEditsBecomeDrafts() {
        val store=Store(compose.activity.applicationContext)
        val before=store.drafts().map{it.preset.id}.toSet()
        fun added()=store.drafts().filter{it.preset.id !in before}
        fun back()=compose.runOnUiThread{compose.activity.onBackPressedDispatcher.onBackPressed()}
        navigate("Create")
        compose.onNodeWithTag("start_Battery").performScrollTo().performClick()
        waitForTag("quick_preview")
        back()
        // Back returns to the page the design was opened from.
        waitForTag("create_page")
        check(added().isEmpty())
        compose.onNodeWithTag("start_Text").performScrollTo().performClick()
        waitForTag("preset_Frost")
        compose.onNodeWithTag("preset_Frost").performScrollTo().performClick()
        compose.waitForIdle()
        back()
        waitForTag("create_page")
        val draft=added().single()
        check(draft.preset.glassStyle=="Frost" && draft.preset.name=="Text")
        try{
            compose.onNodeWithTag("drafts").performScrollToKey(draft.preset.id)
            compose.onNodeWithTag("discard_draft_"+draft.preset.id).performScrollTo().performClick()
            check(added().isEmpty())
            compose.onNodeWithTag("undo_discard").performScrollTo().performClick()
            check(added().single()==draft)
        }finally{store.discardDraft(draft.preset.id)}
    }

    @Test fun legacyDraftRemainsAvailableAlongsideNewDrafts() {
        val context = compose.activity.applicationContext
        val store = Store(context)
        val prefs = context.getSharedPreferences("monoglass", android.content.Context.MODE_PRIVATE)
        val previous = prefs.getString("unfinished", null)
        val legacy = Preset(name = "Legacy draft")
        val newer = WidgetDraft(Preset(name = "New Fold draft", type = "Custom", wideAt = 360,
            layers = listOf(CanvasLayer.create("Text"))),
            previewSize = "Wide", advanced = true)
        try {
            prefs.edit().putString("unfinished", legacy.json().toString()).apply()
            store.saveDraft(newer)
            check(store.drafts().any { it == WidgetDraft(legacy) })
            store.saveDraft(WidgetDraft(legacy, "Large"))
            check(!prefs.contains("unfinished"))
            check(store.drafts().count { it.preset.id == legacy.id && it.previewSize == "Large" } == 1)
            store.discardDraft(legacy.id)
            check(store.drafts().none { it.preset.id == legacy.id })
            check(store.drafts().any { it.copy(updatedAt = 0) == newer })
        } finally {
            store.discardDraft(legacy.id)
            store.discardDraft(newer.preset.id)
            prefs.edit().putString("unfinished", previous).apply()
        }
    }

    @Test fun normalLaunchStartsInGalleryAndOffersPinInsteadOfApply(){
        compose.onNodeWithTag("gallery_page",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("nav_Gallery",useUnmergedTree=true).assertIsSelected()
        navigate("Create")
        openClassic("Clock")
        compose.onNodeWithText("Add to home screen").assertIsDisplayed()
        compose.onNodeWithText("Apply changes").assertDoesNotExist()
        navigate("Library")
        compose.onNodeWithText("Leave widget editor?").assertDoesNotExist()
    }

    @Test fun ordinaryLauncherResumeKeepsEditorOpen(){
        navigate("Create")
        openClassic("Clock")
        val name=compose.onNodeWithTag("preset_name")
        name.performScrollTo().type("Launcher resume draft")
        compose.waitForIdle()
        compose.activityRule.scenario.onActivity{activity->
            // ActivityScenario identifies this activity by its original launch intent.
            val original=activity.intent
            try{
                val resume=Intent(original).setAction(Intent.ACTION_MAIN)
                resume.removeExtra("studio_destination")
                resume.putExtra("monoglass_test_resume",true)
                InstrumentationRegistry.getInstrumentation().callActivityOnNewIntent(activity,resume)
                check(activity.intent.getBooleanExtra("monoglass_test_resume",false))
            }finally{
                activity.intent=original
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("basic_editor_page",useUnmergedTree=true).assertExists()
        name.performScrollTo().assert(hasText("Launcher resume draft"))
    }

    @Test fun clockAgendaPreviewAndStackPanels(){
        val c=compose.activity
        val clock=StudioLibrary.designs.first{it.title=="Time / mono"}.build()
        val p=clock.copy(kit=clock.kit.copy(home=HomeOptions(agenda=true)))
        val id=-554
        StackEngine.clear(c,id)
        try{
            val host=android.appwidget.AppWidgetHostView(c)
            compose.runOnIdle{
                val clockView=GlassWidget.views(c,id,p,240,220).apply(c,host)
                val target=clockView.findViewById<android.view.View>(R.id.layer_clock)
                val layers=clockView.findViewById<android.view.ViewGroup>(R.id.custom_layers)
                check(target!=null && (0 until layers.childCount).any{
                    layers.getChildAt(it).findViewById<android.view.View>(R.id.layer_clock)?.hasOnClickListeners()==true
                })
            }
            check(HomePanels.advance(c,id,p,HomePanels.events))
            check(HomePanels.current(c,id,p)[HomePanels.events]==1)
            check(HomePanels.current(c,id-1,p)[HomePanels.events]==0)
            check(!HomePanels.advance(c,id,p,HomePanels.art))
            check(HomePanels.advance(c,id,p,HomePanels.events))
            check(HomePanels.current(c,id,p)[HomePanels.events]==0)
        }finally{StackEngine.clear(c,id)}
        navigate("Gallery")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithText("Content").performScrollTo().performClick()
        compose.onNodeWithTag("tap_agenda").performScrollTo().performClick().assertIsSelected()
        // On a cover screen the preview scrolls away with the page.
        compose.onNodeWithTag("quick_preview").performScrollTo().performClick()
        waitForTag("interactive_preview")
        val area=compose.onNodeWithTag("interactive_preview")
        area.performTouchInput{click(androidx.compose.ui.geometry.Offset(width*.4f,height*.3f))}
        compose.onNodeWithText("Clock agenda · 2 / 2").assertExists()
        area.performTouchInput{click(androidx.compose.ui.geometry.Offset(width*.4f,height*.3f))}
        compose.onNodeWithText("Clock agenda · 1 / 2").assertExists()
    }

    @Test fun stackSettingsAndHomeSet(){
        navigate("Library")
        compose.onNodeWithTag("new_collection").performScrollTo().performClick()
        waitForTag("home_set")
        compose.onNodeWithText("Cancel").performClick()
        navigate("Gallery")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithText("Layout").performScrollTo().performClick()
        compose.onNodeWithText("Compare layouts").performScrollTo().performClick()
        // New templates start with both shape-based layouts on, and each can be switched off.
        for(tag in listOf("landscape_fit","strip_fit")){
            compose.onNodeWithTag(tag).performScrollTo().assertIsSelected()
            compose.onNodeWithTag(tag).performClick().assertIsNotSelected()
            compose.onNodeWithTag(tag).performScrollTo().performClick().assertIsSelected()
        }
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Advanced").performClick()
        compose.onNodeWithText("Background").performScrollTo().performClick()
        compose.onNodeWithTag("stack_controls").performScrollTo().performClick()
        compose.onNodeWithText("Adaptive").performScrollTo().performClick()
        compose.onNodeWithText("Low battery · 20%").assertExists()
        compose.onNodeWithText("Daily modes").performScrollTo().performClick()
        compose.onNodeWithText("4 · Bedtime · 22:00").assertExists()
    }

    @Test fun matchingStacksAndFoldGallery(){
        val roots=PremiumGallery.groups.map{group->
            val items=StudioBundle.build(group,true)
            check(items.size==6 && items.distinctBy{it.id}.size==6)
            check(items.first().kit.pages==items.drop(1).map{it.id})
            check(items.all{it.folder==items.first().folder && it.wideAt>0})
            check(StudioBundle.build(group,false).all{it.kit.pages.isEmpty()})
            items.first().id
        }
        check(roots.distinct().size==6)
        if(compose.activity.resources.configuration.screenWidthDp>=600)waitForTag("gallery_stage")
        compose.onNodeWithTag("collection_strip").performScrollTo()
        compose.onNodeWithTag("featured_Stealth").performScrollTo().assertIsDisplayed().performClick()
        waitForTag("open_bundle")
        compose.onNodeWithTag("open_bundle").performScrollTo().performClick()
        waitForTag("bundle_swipe")
        compose.onNodeWithTag("bundle_next").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("2 / 6",substring=true).assertExists()
        compose.onNodeWithText("Close").performClick()
        cardMenu("Night line","detail_")
        waitForTag("try_template")
        compose.onNodeWithTag("try_template").performScrollTo().performClick()
        waitForTag("interactive_preview")
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Use design").performClick()
        compose.onNodeWithTag("edit_compare").performScrollTo().performClick()
        waitForTag("compare_split")
    }

    @Test fun presetSwatchesRenderAndUndo(){
        val panels=QuickStyles.presets.map{style->
            val panel=GlassArt.background(240,120,1f,QuickStyles.apply(Preset(),style))
            val center=panel.getPixel(120,60)
            when(style){
                "Invisible"->check(center==0)
                "Pure OLED"->check(center==android.graphics.Color.BLACK)
                "Silver","Frost"->check(android.graphics.Color.red(center)>145)
            }
            panel
        }
        panels.forEachIndexed{i,panel->check(panels.take(i).none{it.sameAs(panel)})}
        navigate("Gallery")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithText("Style").performScrollTo().performClick()
        fun swatch(style:String)=compose.onNodeWithTag("preset_"+style)
        for(style in QuickStyles.presets){
            swatch(style).performScrollTo().performClick()
            swatch(style).assertIsSelected()
        }
        compose.onNodeWithTag("edit_undo").assertIsEnabled().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        swatch("Silver").assertIsSelected()
    }

    @Test fun customEditorsShareNavigationAndSettings() {
        navigate("Gallery")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithTag("header_settings",useUnmergedTree=true).assertIsDisplayed().performTouchInput{click()}
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performScrollTo().performClick()
        compose.onNodeWithText("Advanced",substring=false).assertIsDisplayed().performClick()
        compose.onNodeWithTag("header_settings",useUnmergedTree=true).assertIsDisplayed().performTouchInput{click()}
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performScrollTo().performClick()
        compose.onNodeWithText("Advanced editor",substring=false).assertIsDisplayed()
        navigate("Library")
    }

    @Test fun favoritesAndAccentSurviveRecreation(){
        val star=compose.onNodeWithTag("favorite_Time / mono",useUnmergedTree=true)
        star.performScrollTo()
        val wasFavorite=star.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ToggleableState] == androidx.compose.ui.state.ToggleableState.On
        if(!wasFavorite) star.performTouchInput{click()}
        compose.onNodeWithTag("category_Favorites").performScrollTo().performClick()
        fun verifyFavorites() {
            compose.waitForIdle()
            compose.onNodeWithTag("category_Favorites").assertIsSelected()
            val starred=StudioPreferences(compose.activity).favorites
            check("Time / mono" in starred) { "Favorite was not saved" }
            StudioLibrary.designs.forEach { design ->
                val card=compose.onNodeWithTag("template_"+design.title,useUnmergedTree=true)
                if(design.title in starred) card.assertExists() else card.assertDoesNotExist()
            }
            star.performScrollTo().assertIsDisplayed()
        }
        verifyFavorites()
        compose.activityRule.scenario.recreate()
        verifyFavorites()
        if(!wasFavorite) {
            star.performClick()
            compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).assertDoesNotExist()
        }
        compose.onNodeWithTag("category_All").performScrollTo().performClick()
        openSection("Appearance")
        val previous=StudioPreferences(compose.activity).accent
        val next=if(previous=="Mint") "Ice" else "Mint"
        compose.onNodeWithTag("accent_"+next,useUnmergedTree=true).performScrollTo().assertIsDisplayed().performTouchInput { click() }
        fun verifyAccent() {
            waitForTag("settings_page")
            val saved=StudioPreferences(compose.activity).accent
            check(saved==next) { "Expected $next but read $saved from preferences" }
            compose.onNodeWithText("Accent · Gray "+if(next=="Mint")"2" else "1",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("accent_"+next,useUnmergedTree=true).assertIsSelected()
        }
        verifyAccent()
        compose.activityRule.scenario.recreate()
        verifyAccent()
        compose.onNodeWithTag("accent_"+previous,useUnmergedTree=true).performScrollTo().assertIsDisplayed().performTouchInput { click() }
    }

    @Test fun clockHistoryCompareAndRecent(){
        navigate("Create")
        openClassic("Clock")
        val field=compose.onNodeWithTag("preset_name")
        field.performScrollTo().type("Studio sample")
        field.assert(hasText("Studio sample"))
        compose.activityRule.scenario.recreate()
        waitForTag("basic_editor_page")
        field.performScrollTo().assert(hasText("Studio sample"))
        compose.onNodeWithTag("edit_undo").performScrollTo().performClick()
        field.assert(hasText("Black clock"))
        compose.onNodeWithTag("edit_redo").performScrollTo().performClick()
        field.assert(hasText("Studio sample"))
        compose.onNodeWithTag("edit_compare").performScrollTo().performClick()
        fun verifyComparison(){
            waitForTag("compare_Before")
            compose.onNodeWithTag("compare_Before",useUnmergedTree=true).assert(hasText("Before · Black clock"))
            compose.onNodeWithTag("compare_After",useUnmergedTree=true).assert(hasText("After · Studio sample"))
        }
        verifyComparison()
        compose.activityRule.scenario.recreate()
        verifyComparison()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithTag("edit_undo").performScrollTo().performClick()
        field.assert(hasText("Black clock"))
        compose.onNodeWithTag("edit_redo").performScrollTo().performClick()
        field.assert(hasText("Studio sample"))
        compose.onNodeWithText("Save").performClick()
        navigate("Gallery")
        compose.onNodeWithText("Recently edited").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Studio sample",useUnmergedTree=true).performScrollTo().performTouchInput{click()}
        field.performScrollTo().assert(hasText("Studio sample"))
    }

    @Test fun pinCallbackUsesRequestedSnapshotOnlyOnce(){
        val app=compose.activity.applicationContext
        val isolated=object:android.content.ContextWrapper(app){
            override fun getSharedPreferences(name:String,mode:Int)=app.getSharedPreferences("test_pin_store",mode)
        }
        val prefs=isolated.getSharedPreferences("test_pin_store",0)
        prefs.edit().clear().commit()
        try{
            val store=Store(isolated)
            val id=Int.MAX_VALUE
            val requested=Preset(name="Requested")
            store.setPending(requested,"first")
            store.save(requested.copy(name="Newer edit"))
            check(store.claimPin(id,"stale",requested.id)==null)
            check(store.claimPin(id,"first",requested.id)?.name=="Requested")
            check(store.claimPin(id,"first",requested.id)==null)
            store.setPending(requested.copy(name="Other"),"second")
            check(store.claimPin(id,"second",requested.id)==null)
            check(store.widget(id)?.name=="Requested")
            check(store.pendingToken()=="second")
        }finally{prefs.edit().clear().commit()}
    }

    @Test fun previewFollowsSizeAndTextEdits(){
        navigate("Create")
        openClassic("Text")
        compose.onNodeWithText("Wide").performScrollTo().performClick()
        waitForTag("live_preview_Wide")
        compose.onNode(hasSetTextAction() and hasText("Title")).performScrollTo().type("Live test title")
        compose.onNodeWithTag("live_preview_Wide",useUnmergedTree=true)
            .assert(hasAnyDescendant(hasText("Live test title")))
    }

    @Test fun widgetHealthOpensAndRestores(){
        openSection("Help")
        compose.onNodeWithTag("open_health").performScrollTo().performClick()
        waitForTag("widget_health")
        compose.activityRule.scenario.recreate()
        waitForTag("widget_health")
        compose.onNodeWithTag("widget_health",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        waitForTag("settings_page")
    }

    @Test fun healthKeepsLastSuccessAndSelectsRefreshTargets(){
        val c=compose.activity.applicationContext
        val id=-12345
        val battery=Preset(type="Battery")
        val weather=Preset(type="Weather",title="41",subtitle="-87")
        check(!WidgetHealth.periodic(Preset(type="Text")))
        check(WidgetHealth.periodic(battery) && WidgetHealth.periodic(weather))
        check(WidgetHealth.media(Preset(type="Music")) && !WidgetHealth.media(battery))
        check(Weather.invalidLocation(weather.copy(title="91")))
        check(Weather.locations(weather)==setOf("41" to "-87"))
        try{
            WidgetHealth.rendered(c,id,true)
            val last=WidgetHealth.last(c,id)
            check(last>0)
            check(WidgetHealth.status(c,id,battery,last+3600001L)=="Update overdue")
            WidgetHealth.weather(c,id,false)
            check(WidgetHealth.status(c,id,weather,last).startsWith("Weather refresh failed"))
            WidgetHealth.rendered(c,id,false)
            check(WidgetHealth.last(c,id)==last)
            check(WidgetHealth.status(c,id,battery,last).startsWith("Widget update failed"))
        }finally{WidgetHealth.remove(c,id)}
        check(WidgetHealth.last(c,id)==0L)
        val image=WidgetImages.background(120,80,1f,battery)
        check(image===WidgetImages.background(120,80,1f,battery))
        check(image!==WidgetImages.background(120,80,1f,battery.copy(opacity=35)))
        StudioDiagnostics.trimImages()
        check(!image.isRecycled && image!==WidgetImages.background(120,80,1f,battery))
        val root=battery.copy(kit=Kit(pages=listOf("clock")))
        check(!WidgetHealth.onMediaChange(root,battery))
        check(WidgetHealth.onMediaChange(root.copy(kit=root.kit.copy(mode="Playing")),battery))
        check(WidgetHealth.onMediaChange(root,Preset(type="Music")))
        check(!WidgetHealth.needsProgress(battery))
        check(WidgetHealth.needsProgress(Preset(type="Custom",layers=listOf(CanvasLayer.create("Progress")))))
        val broken=Preset(type="Custom",wideAt=360,layers=listOf(
            CanvasLayer.create("Button").copy(action="Open URL",url="https://"),
            CanvasLayer.create("Text").copy(showWhen="Expanded",displayOn="Unfolded")))
        val issues=StudioChecks.issues(c,broken)
        check(issues.any{it.contains("Check link")} && issues.any{it.startsWith("Unfolded")})
        check(!WidgetHealth.repair(c,-999))
    }

    @Test fun interactiveLayerStateAndEffectsRoundTrip(){
        val tasks=CanvasLayer.create("Checklist").copy(value="one\n\ntwo\n3\n4\n5\n6\n7\n8\nkeep")
        val toggle=CanvasLayer.create("Switch")
        val button=CanvasLayer.create("Button").copy(action="Forward 10s",weight=600,shadowY=-4,fillAngle=120)
        val p=Preset(type="Custom",layers=listOf(tasks,toggle,button))
        val action="task:"+tasks.id+":1:"+"two".hashCode()
        val first=checkNotNull(WidgetInteraction.applyTap(p,action))
        check(first.layers.first().value=="one\n\n[x] two\n3\n4\n5\n6\n7\n8\nkeep")
        check(WidgetInteraction.applyTap(first,action+"1")==null)
        check(WidgetInteraction.applyTap(first,"task:"+tasks.id+":8")==null)
        val changed=checkNotNull(WidgetInteraction.applyTap(first,"switch:"+toggle.id))
        val restored=Preset.parse(changed.json())
        check(restored.layers[1].value=="On" && p.layers[1].value=="Off")
        check(restored.layers[2].let{it.weight==600 && it.shadowY== -4 && it.fillAngle==120 && it.action=="Forward 10s"})
        check(checkNotNull(WidgetInteraction.applyTap(restored,action)).layers[0].value.contains("[ ] two"))
        val long=tasks.copy(value="A".repeat(250))
        check(CanvasLayer.parse(long.copy(value=UtilityElements.toggle(long.value,0)).json()).value=="[x] "+long.value)
        check(WidgetInteraction.seek(9000,15000,true)==15000L && WidgetInteraction.seek(9000,15000,false)==0L)
        val resized=CanvasGeometry.resize(tasks.copy(x=0f,width=.5f),.08f,0f,false,false,true,10)
        check(kotlin.math.abs(resized.width-.6f)<.0001f)
    }

    @Test fun expandedControlsInflateAtBothWidths(){
        compose.activityRule.scenario.onActivity{c->
            val host=android.appwidget.AppWidgetHostView(c)
            for(card in InteractiveCards.designs)for(width in listOf(240,440)){
                val p=StudioParts.forWidth(card.build(),width,true)
                val root=CanvasArt.views(c,-1,p,width,220).apply(c,host)
                val layers=root.findViewById<android.view.ViewGroup>(R.id.custom_layers)
                val names=(0 until layers.childCount).mapNotNull{
                    layers.getChildAt(it).findViewById<android.view.View>(R.id.layer_hit)?.takeIf{it.hasOnClickListeners()}?.contentDescription?.toString()
                }
                val labels=if(card.category=="Hi-Fi")PlayerTools.modes else listOf("5 min","15 min","25 min")
                check(names.containsAll(labels)){names.toString()}
            }
        }
    }
    @Test fun checklistRowsAreSeparateLauncherTargets(){
        compose.activityRule.scenario.onActivity{c->
            val layer=CanvasLayer.create("Checklist").copy(value=(1..8).joinToString("\n"){"Task "+it})
            val p=Preset(type="Custom",layers=listOf(layer))
            for((w,h) in listOf(180 to 310,420 to 260)){
                val host=android.widget.FrameLayout(c)
                val root=CanvasArt.views(c,654321,p,w,h).apply(c,host)
                val d=c.resources.displayMetrics.density
                val width=(w*d).toInt()
                val height=(h*d).toInt()
                root.measure(android.view.View.MeasureSpec.makeMeasureSpec(width,android.view.View.MeasureSpec.EXACTLY),
                    android.view.View.MeasureSpec.makeMeasureSpec(height,android.view.View.MeasureSpec.EXACTLY))
                root.layout(0,0,width,height)
                val bounds=root.findViewById<android.widget.LinearLayout>(R.id.task_bounds)
                for(i in 0..7){
                    val row=bounds.getChildAt(i)
                    check(row.hasOnClickListeners() && row.width>0 && row.height>0)
                    check(row.contentDescription.toString().contains("Task "+(i+1)))
                    if(i>0)check(row.top==bounds.getChildAt(i-1).bottom)
                }
            }
        }
    }

    @Test fun layerActionsAndFinishControls(){
        val p=QuickStyles.apply(Preset(),"Pure OLED")
        val half=GlassArt.background(180,100,1f,p.copy(finish=p.finish.copy(intensity=50)))
        check(android.graphics.Color.alpha(half.getPixel(90,50)) in 126..129)
        navigate("Create")
        compose.onNodeWithText("Start from scratch · Advanced canvas").performScrollTo().performClick()
        compose.onNodeWithText("+ Add element").performScrollTo().performClick()
        compose.onNodeWithText("Text").performScrollTo().performClick()
        compose.onNodeWithText("Layers").performScrollTo().performClick()
        waitForTag("layer_order_0")
        compose.onNodeWithTag("layer_order_0",useUnmergedTree=true).performScrollTo().performTouchInput{
            longClick(androidx.compose.ui.geometry.Offset(width*.33f,height*.5f))
        }
        waitForTag("layer_actions")
        compose.onNode(hasText("Duplicate") and hasAnyAncestor(hasTestTag("layer_actions"))).performScrollTo().performClick()
        waitForTag("layer_order_1")
        compose.onNodeWithText("Background").performScrollTo().performClick()
        compose.onNodeWithText("Style presets").performScrollTo().performClick()
        compose.onNodeWithTag("preset_Frost").performScrollTo().performClick()
        compose.onNodeWithTag("style_intensity").performScrollTo().assertExists()
        compose.onNodeWithTag("adaptive_contrast").performScrollTo().performClick().assertIsSelected()
    }

    @Test fun focusToolbarAndInspectorRestore(){
        navigate("Create")
        compose.onNodeWithText("Start from scratch · Advanced canvas").performScrollTo().performClick()
        waitForTag("toggle_inspector")
        compose.onNodeWithTag("toggle_inspector").performScrollTo().performClick()
        waitForTag("floating_tools")
        compose.onNodeWithTag("focus_tray").performScrollTo().performClick()
        waitForTag("focus_inspector")
        compose.onNodeWithTag("focus_tray").performScrollTo().performClick()
        compose.onNodeWithTag("focus_inspector").assertDoesNotExist()
        compose.onNodeWithTag("move_toolbar").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        waitForTag("floating_tools")
        compose.onNodeWithTag("move_toolbar").performScrollTo().assert(hasText("Dock below"))
        compose.onNodeWithTag("toggle_inspector").performScrollTo().performClick()
        compose.onNodeWithText("Layers").assertExists()
        val cfg=compose.activity.resources.configuration
        if(StudioLayout.split(cfg.screenWidthDp,cfg.screenHeightDp)){
            compose.onNodeWithTag("balance_panes").performScrollTo().performClick()
            compose.onNodeWithTag("balance_panes").assert(hasText("Wider panel"))
        }
    }

    @Test fun editChecklistAndSwitchOnCanvas(){
        navigate("Create")
        compose.onNodeWithText("Start from scratch · Advanced canvas").performScrollTo().performClick()
        fun add(kind:String){
            compose.onNodeWithText("+ Add element").performScrollTo().performClick()
            compose.onNodeWithText(kind).performScrollTo().performClick()
        }
        add("Checklist")
        waitForTag("task_input")
        compose.onNodeWithTag("task_preview_1").performScrollTo().performClick()
        compose.onNodeWithTag("task_input").assert(hasText("[ ] First task\n[x] Second task"))
        compose.onNodeWithTag("task_reset").performScrollTo().performClick()
        compose.onNodeWithTag("task_input").assert(hasText("[ ] First task\n[ ] Second task"))
        add("Switch")
        waitForTag("local_switch")
        compose.onNodeWithTag("local_switch").performScrollTo().performClick().assertIsOn()
        compose.onNodeWithTag("layer_position",useUnmergedTree=true).performScrollTo().assertIsDisplayed().performTouchInput{click()}
        waitForTag("nudge_Right")
        val coordinates=compose.onNodeWithTag("layer_coordinates",useUnmergedTree=true)
        coordinates.assert(hasText("X 10.0%   Y 10.0%"))
        compose.onNodeWithTag("nudge_Right",useUnmergedTree=true).performScrollTo().assertIsDisplayed().performTouchInput{click()}
        coordinates.assert(hasText("X 10.5%   Y 10.0%"))
    }

    @Test fun collectionsFitAndRestoreAcrossWidths(){
        val items=CollectionsGallery.items
        check(items.size==18 && items.groupBy{it.category}.values.all{it.size==6})
        check(StudioLibrary.designs.distinctBy{it.title}.size==StudioLibrary.designs.size)
        val c=compose.activity.applicationContext
        items.forEach{entry->
            val p=entry.build()
            val copy=Preset.parse(p.json())
            check(copy.layers.size==p.layers.size && copy.smart.mode==p.smart.mode)
            for(width in listOf(260,440)){
                val layout=StudioParts.forWidth(copy,width)
                check(layout.layers.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                check(CanvasArt.render(c,layout,width,220,1f).width==width)
            }
        }
        val deck=items.first{it.title=="Work bench"}.build()
        val wide=StudioParts.forWidth(deck,360)
        check(wide.layers.last().x!=StudioParts.forWidth(deck,359).layers.last().x)
        val task=wide.layers.last()
        val checked=checkNotNull(WidgetInteraction.applyTap(wide,"task:"+task.id+":1"))
        val stored=Preset.parse(StudioParts.swap(checked).json())
        check(stored.layers.last().value.contains("[x] Build"))
        check(StudioParts.forWidth(stored,420).layers.last().x==task.x)
        check(StudioParts.duplicate(deck).let{it.id!=deck.id && it.layers.first().id!=deck.layers.first().id})
    }

    @Test fun componentsReorderEffectsAndRules(){
        val p=CollectionsGallery.items.first().build()
        val ids=p.layers.take(2).map{it.id}.toSet()
        val part=StudioParts.component(p,ids,"Pair")
        check(part.layers.size==2 && part.layers.none{it.id in ids})
        check(part.layers.first().group.isNotEmpty() && part.layers.map{it.group}.distinct().size==1)
        check(StudioParts.copies(part.layers).first().group!=part.layers.first().group)
        check(StudioParts.reorder(p,p.layers.last().id,1).layers.last()==p.layers[p.layers.lastIndex-1])
        check(SmartRules.inRange(23,18,7) && !SmartRules.inRange(12,18,7))
        check(SmartRules.batteryColor(20)!=SmartRules.batteryColor(21))
        val photo=android.graphics.Bitmap.createBitmap(31,21,android.graphics.Bitmap.Config.ARGB_8888)
        photo.setPixel(12,8,android.graphics.Color.WHITE)
        check(PhotoSoftener.apply(photo,0)===photo)
        check(PhotoSoftener.apply(photo,2).getPixel(12,8)!=photo.getPixel(12,8))
    }

    @Test fun spacingSnappingAndGalleryCache(){
        val a=CanvasLayer.create("Text").copy(x=.05f,width=.2f)
        val b=CanvasLayer.create("Text").copy(x=.27f,width=.1f)
        val c=CanvasLayer.create("Text").copy(x=.75f,width=.2f)
        val layers=listOf(c,b,a)
        val moved=checkNotNull(CanvasGeometry.distribute(layers,true))
        check(kotlin.math.abs(moved.getValue(b.id).x-.45f)<.0001f)
        check(CanvasGeometry.distribute(listOf(a,b.copy(locked=true),c),true)==null)
        val vertical=layers.map{it.copy(y=it.x,height=it.width)}
        check(kotlin.math.abs(CanvasGeometry.distribute(vertical,false)!!.getValue(b.id).y-.45f)<.0001f)
        val delta=CanvasGeometry.moveAxis(.177f,.27f,.37f,10,listOf(a,c),true,.012f)
        check(kotlin.math.abs(delta-.18f)<.0001f)
        val p=Preset(type="Custom",layers=listOf(CanvasLayer.create("Progress").copy(meter="battery")))
        check(!WidgetHealth.media(p) && !WidgetHealth.needsProgress(p))
        val thumb=StudioThumbnails.get(compose.activity,"test-cover",p,false)
        check(thumb.width==480 && thumb.height==440 && thumb===StudioThumbnails.get(compose.activity,"test-cover",p,false))
        val cover=android.graphics.Bitmap.createBitmap(320,160,android.graphics.Bitmap.Config.ARGB_8888)
        val cached=WidgetImages.art(cover)
        check(cached.width==144 && cached.height==72)
        WidgetImages.art(thumb)
        check(cached===WidgetImages.art(cover))
        cover.eraseColor(android.graphics.Color.WHITE)
        check(cached!==WidgetImages.art(cover))
        val timeline=CanvasTimeline()
        repeat(45){timeline.mark(p.copy(name=it.toString()) to false)}
        check(timeline.past.size==40)
        timeline.mark(timeline.past.last())
        check(timeline.past.size==40 && timeline.past.first().first.name=="5")
    }

    @Test fun undoCoversBackgroundEdits(){
        navigate("Create")
        compose.onNodeWithText("Start from scratch · Advanced canvas").performScrollTo().performClick()
        compose.onNodeWithText("Background").performScrollTo().performClick()
        // The finish chips scroll sideways, so bring the button below them into view first.
        compose.onNodeWithTag("wallpaper_preview").performScrollTo()
        compose.onNodeWithText("Solid").performScrollTo().performClick()
        compose.onNodeWithText("Solid").assertIsSelected()
        compose.onNodeWithText("↶ Undo").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithText("Solid").assertIsNotSelected()
        compose.onNodeWithText("↷ Redo").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithText("Solid").assertIsSelected()
    }

    @Test fun trySwitchInFullscreenWithoutChangingDraft(){
        navigate("Create")
        compose.onNodeWithText("Start from scratch · Advanced canvas").performScrollTo().performClick()
        compose.onNodeWithText("+ Add element").performScrollTo().performClick()
        compose.onNodeWithText("Switch").performScrollTo().performClick()
        waitForTag("local_switch")
        compose.onNodeWithTag("local_switch").assertIsOff()
        compose.onNodeWithText("Preview").performClick()
        waitForTag("interactive_preview")
        compose.onNodeWithTag("choose_wallpaper").assertExists()
        compose.onNodeWithTag("interactive_preview").performTouchInput{
            click(androidx.compose.ui.geometry.Offset(width*.4f,height*.2f))
        }
        compose.onNodeWithText("Preview only · Switch updated").assertExists()
        compose.onNodeWithText("Done").performClick()
        waitForTag("local_switch")
        compose.onNodeWithTag("local_switch").assertIsOff()
    }

    @Test fun dragCanvasLayerAndSelectBothFoldLayouts(){
        navigate("Create")
        compose.onNodeWithText("Start from scratch · Advanced canvas").performScrollTo().performClick()
        for(kind in listOf("Shape","Switch")){
            compose.onNodeWithText("+ Add element").performScrollTo().performClick()
            compose.onNodeWithText(kind).performScrollTo().performClick()
            compose.onNodeWithText("Layers").performScrollTo().performClick()
        }
        waitForTag("drag_rank_0")
        val top=compose.onNodeWithTag("layer_order_0",useUnmergedTree=true)
        top.assert(hasAnyDescendant(hasText("Switch")))
        val distance=compose.activity.resources.displayMetrics.density*98f
        compose.onNodeWithTag("drag_rank_0",useUnmergedTree=true).performScrollTo().performTouchInput{
            swipe(center,center+androidx.compose.ui.geometry.Offset(0f,distance),durationMillis=550)
        }
        compose.waitForIdle()
        top.assert(hasAnyDescendant(hasText("Shape")))
        compose.onNodeWithText("Background").performScrollTo().performClick()
        waitForTag("fold_layouts")
        compose.onNodeWithTag("fold_layouts").performScrollTo().performClick().assertIsOn()
        waitForTag("layout_unfolded")
        compose.onNodeWithTag("layout_unfolded").performScrollTo().performClick()
        compose.activityRule.scenario.recreate()
        waitForTag("layout_cover")
        compose.onNodeWithTag("layout_cover").performScrollTo().performClick()
        compose.onNodeWithTag("fold_layouts").performScrollTo().assertIsOn()
        compose.onNodeWithText("Layers").performScrollTo().performClick()
        waitForTag("layer_order_0")
        top.assert(hasAnyDescendant(hasText("Shape")))
    }

    @Test fun screenAndExpansionRulesSurviveRoundTrip(){
        val c=compose.activity
        val cover=CanvasLayer.create("Text").copy(displayOn="Cover",showWhen="Collapsed")
        val unfolded=CanvasLayer.create("Clock").copy(displayOn="Unfolded")
        val detail=CanvasLayer.create("Checklist").copy(showWhen="Expanded")
        val button=CanvasLayer.create("Button").copy(action="Toggle details")
        val p=Preset.parse(Preset(type="Custom",wideAt=360,layers=listOf(cover,unfolded,detail,button)).json())
        check(StudioParts.forWidth(p,359).layers.map{it.id}==listOf(cover.id,button.id))
        check(StudioParts.forWidth(p,360,true).layers.map{it.id}==listOf(unfolded.id,detail.id,button.id))
        check(StudioParts.forWidth(p,240,true).layers.last().action=="Toggle details")
        val fixed=StudioParts.freezePositions(p)
        val edited=fixed.copy(layers=fixed.layers.map{it.copy(x=.01f)})
        check(StudioParts.forWidth(edited,400).layers.first().x==unfolded.x)
        val peer=cover.copy(x=.573f)
        val resized=CanvasGeometry.resize(button.copy(x=.1f,width=.4f),.07f,0f,false,false,true,50,listOf(peer))
        check(kotlin.math.abs(resized.x+resized.width-peer.x)<.0001f)
        try{
            StackEngine.toggleDetails(c,-41,p)
            check(StackEngine.expanded(c,-41,p) && !StackEngine.expanded(c,-42,p))
            check(!StackEngine.expanded(c,-41,p.copy(id="another")))
        }finally{StackEngine.clear(c,-41)}
    }

    @Test fun formulasAndStackRules(){
        val vars=mapOf("battery" to 32.0)
        check(Expressions.eval("(battery + 8) / 2",vars)==20.0)
        check(Expressions.eval("battery >= 50",vars)==0.0)
        check(Expressions.eval("battery / 0",vars)==null)
        check(Expressions.eval("unknown",vars)==null)
        check(Expressions.format("{battery:1}% {network}",vars,mapOf("network" to "Wi-Fi"))=="32.0% Wi-Fi")
        val p=Preset(type="Custom",kit=Kit(vars="limit=20+5"),layers=listOf(
            CanvasLayer.create("Shape").copy(width=.8f,meter="limit"),
            CanvasLayer.create("Text").copy(condition="limit < 5",value="{limit}")))
        val live=Expressions.resolve(compose.activity,Preset.parse(p.json()))
        check(live.layers.last().hidden && live.layers.last().value=="25" && live.layers.first().width==.2f)
        fun page(mode:String)=StackEngine.index(Kit(mode=mode,minutes=15),3,1800000,0,0,23,true,15)
        check(page("Interval")==2 && page("Playing")==1 && page("Day / night")==1 && page("Low battery")==1)
        check(StackEngine.index(Kit(mode="Interval"),3,5000,4000,2,10,false,80)==2)
    }
    @Test fun liveReconcileAppearanceAndRules(){
        val original=Preset(type="Custom",layers=listOf(CanvasLayer.create("Switch")))
        val latest=original.copy(layers=listOf(original.layers.first().copy(value="On")))
        val draft=original.copy(opacity=33)
        val merged=DesignSets.reconcile(original,draft,latest)
        check(merged.opacity==33 && merged.layers.first().value=="On")
        check(DesignSets.reconcile(original,latest,original)==latest)
        val rule=SmartRule(mode="Home / work / night",start=9,end=17,alternate="desk",night="rest")
        check(SmartRules.profile(rule,12,1)=="desk" && SmartRules.profile(rule,12,6)=="")
        check(SmartRules.profile(rule,1,6)=="rest" && SmartRules.profile(rule,22,2)=="rest")
        val p=original.copy(smart=rule,glassStyle="Gradient",opacity=100,borderWidth=0,gradientAngle=0,
            finish=GlassFinish(listOf(32,0,0,0),100,0),layers=listOf(CanvasLayer.create("Text").copy(tracking=12,shadowX=4,glowInk="#FFFFFF")))
        val restored=Preset.parse(p.json())
        check(restored.finish==p.finish && restored.smart==rule && restored.layers.first().tracking==12)
        val b=GlassArt.background(200,100,1f,restored)
        check(android.graphics.Color.alpha(b.getPixel(10,50))>android.graphics.Color.alpha(b.getPixel(180,50)))
        check(android.graphics.Color.alpha(b.getPixel(3,3))==0)
        check(WidgetImages.background(200,100,1f,p)!==WidgetImages.background(200,100,1f,p.copy(finish=GlassFinish())))
        check(StudioArchive.shareCopy(p).smart==SmartRule())
    }

    @Test fun versionSavedAndRevertedInEditor(){
        navigate("Create")
        openClassic("Clock")
        waitForTag("versions")
        compose.onNodeWithTag("versions").performClick()
        compose.onNodeWithTag("snapshot").performScrollTo().performClick()
        compose.onNodeWithText("Version saved").assertExists()
        compose.onNodeWithText("Done").performClick()
        val field=compose.onNodeWithTag("preset_name")
        field.performScrollTo().type("Temporary")
        field.assert(hasText("Temporary"))
        // Wait for the IME to finish moving the bottom toolbar before injecting a touch.
        val revert=compose.onNodeWithText("Revert edits").assertIsEnabled()
        val automation=InstrumentationRegistry.getInstrumentation().uiAutomation
        automation.waitForIdle(500,5000)
        compose.waitForIdle()
        revert.performScrollTo().assertIsDisplayed().performTouchInput{click()}
        compose.waitUntil(timeoutMillis=5000){
            compose.onAllNodes(hasTestTag("preset_name") and hasText("Black clock")).fetchSemanticsNodes().isNotEmpty()
        }
        field.performScrollTo().assert(hasText("Black clock"))
    }

    @Test fun mockupRendersDetachedDate(){
        val c=compose.activity.applicationContext
        val p=Preset(type="Custom",glassStyle="Clear",borderWidth=0,layers=listOf(CanvasLayer.create("Date")))
        val date=snapshot(c,p,340,160)
        val blank=snapshot(c,p.copy(layers=emptyList()),340,160)
        check(!date.sameAs(blank))
    }
    @Test fun setupPackPreservesPositionsAndWallpaper(){
        val c=compose.activity.applicationContext
        val items=StudioBundle.build("Atelier",false).take(2)
        val setup=SetupPack(4,"Cover",true,"Orbit",true,false,items.mapIndexed{i,p->Placement(p.id,i*2,0,2,2)})
        val file=java.io.File.createTempFile("setup",".zip",c.cacheDir)
        try{
            file.outputStream().use{StudioArchive.write(c,it,items,previews=true,setup=setup)}
            java.util.zip.ZipFile(file).use{check(it.getEntry("wallpaper.jpg")!=null)}
            val loaded=StudioArchive.read(c,android.net.Uri.fromFile(file))
            val restored=requireNotNull(loaded.setup)
            check(restored.paper=="Orbit" && restored.dual && restored.transparent)
            check(restored.placed.last().id==loaded.presets.last().id && restored.placed.last().x==2)
            check(restored.placed.first().id!=items.first().id)
        }finally{file.delete()}
    }
    @Test fun settingsFiltersByTopic(){
        navigate("Settings")
        compose.onNodeWithTag("settings_search").performScrollTo().type("performance")
        compose.onNodeWithText("Widget performance").assertExists()
        compose.onNodeWithText("Software update").assertDoesNotExist()
        compose.onNodeWithTag("settings_search").performTextClearance()
        compose.onNodeWithTag("settings_Updates").assertExists()
        compose.onNodeWithText("Widget performance").assertDoesNotExist()
    }

    @Test fun settingsSectionsOpenAndBackReturns(){
        navigate("Settings")
        for(section in SettingsIndex.sections){
            compose.onNodeWithTag("settings_"+section.name).performScrollTo().performClick()
            waitForTag("settings_back")
            compose.onNodeWithTag("settings_page").assertTextEquals(section.name)
            compose.onNodeWithTag("settings_search").assertDoesNotExist()
            compose.onNodeWithTag("settings_back").performClick()
            waitForTag("settings_search")
        }
        openSection("Calendar")
        val choice=CalendarOptions.startChoice(compose.activity)
        try{
            compose.onNodeWithTag("week_Monday").performScrollTo().performClick().assertIsSelected()
            check(CalendarOptions.start(compose.activity)==java.time.DayOfWeek.MONDAY)
        }finally{CalendarOptions.chooseStart(compose.activity,choice)}
        compose.activityRule.scenario.recreate()
        waitForTag("settings_back")
        compose.runOnUiThread{compose.activity.onBackPressedDispatcher.onBackPressed()}
        waitForTag("settings_search")
    }

    @Test fun unfinishedDesignsAskBeforeAdding(){
        navigate("Gallery")
        compose.onNodeWithTag("template_search").type("until then")
        waitForTag("add_Until then")
        compose.onNodeWithTag("add_Until then").performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithText("Choose your date, then tap Add to home screen.").assertExists()
        compose.onNodeWithTag("countdown_date").performScrollTo().performClick()
        compose.onNodeWithText("Set date").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("More").performScrollTo().performClick()
        compose.onNodeWithTag("stack_controls").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("countdown_date").assertDoesNotExist()
    }

    @Test fun worldClockFindsCitiesWithoutAConnection(){
        navigate("Gallery")
        compose.onNodeWithTag("template_search").type("across the world")
        waitForTag("template_Across the world")
        compose.onNodeWithTag("template_Across the world",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onAllNodesWithTag("city_search").onFirst().performScrollTo().type("Honolulu")
        waitForTag("city_Pacific/Honolulu")
        compose.onNodeWithTag("city_Pacific/Honolulu").performScrollTo().performClick()
        compose.onAllNodesWithTag("clock_city").onFirst().assertTextEquals("Showing Honolulu")
    }

    @Test fun readingsOpenTheirOwnApps(){
        compose.activityRule.scenario.onActivity{c->
            val host=android.appwidget.AppWidgetHostView(c)
            val p=Preset(type="Custom",layers=listOf(CanvasLayer.create("Battery").copy(x=0f,y=0f,width=.5f,height=.5f)))
            fun clickable(item:Preset):Boolean{
                val layers=CanvasArt.views(c,-1,item,240,220).apply(c,host).findViewById<android.view.ViewGroup>(R.id.custom_layers)
                return (0 until layers.childCount).any{layers.getChildAt(it).findViewById<android.view.View>(R.id.layer_hit)?.hasOnClickListeners()==true}
            }
            check(clickable(p))
            check(!clickable(p.copy(kit=p.kit.copy(home=HomeOptions(taps=false)))))
        }
    }
    @Test fun designCodeImageRoundTrip(){
        val p=PremiumGallery.studio.first().build()
        val copy=DesignCode.scan(DesignCode.render(DesignCode.encode(p)))
        check(copy.id!=p.id && copy.name==p.name)
        check(copy.layers.map{it.kind}==p.layers.map{it.kind})
    }

    @Test fun packRemapsPagesAndBacksUpHistory(){
        val c=compose.activity.applicationContext
        val a=MusicDeck.designs.first().build()
        val b=StudioLibrary.designs.first().build().copy(kit=Kit(pages=listOf(a.id)),smart=SmartRule(mode="Home / work / night",alternate=a.id,night=a.id))
        val copies=DesignSets.copies(listOf(a,b),"Dusk","Soft glow","#FFFFFF")
        check(copies.first().id!=a.id && copies.last().smart.night==copies.first().id)
        check(copies.all{it.folder=="Dusk" && it.edgeGlow==40} && copies.last().kit.pages.single()==copies.first().id)
        val file=java.io.File.createTempFile("roundtrip",".zip",c.cacheDir)
        try{
            file.outputStream().use{StudioArchive.write(c,it,listOf(a,b),previews=true)}
            java.util.zip.ZipFile(file).use{check(it.getEntry("previews/0.png")!=null && it.getEntry("icons/Moon.png")!=null)}
            val loaded=StudioArchive.read(c,android.net.Uri.fromFile(file)).presets
            check(loaded.first().id!=a.id && loaded.last().kit.pages.single()==loaded.first().id)
            check(loaded.last().smart.night==loaded.first().id && loaded.last().smart.alternate==loaded.first().id)
        }finally{file.delete()}
    }
    @Test fun lumenAndClassicGallery(){
        navigate("Gallery")
        fun pick(name:String)=compose.onNodeWithTag("category_"+name).performScrollTo().performClick()
        pick("Lumen")
        waitForTag("template_Time / mono · Lumen")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).assertDoesNotExist()
        pick("Classic")
        waitForTag("template_Time / mono")
        compose.onNodeWithTag("template_Time / mono · Lumen",useUnmergedTree=true).assertDoesNotExist()
        pick("All")
    }

    @Test fun archivedTemplatesStayReachable(){
        navigate("Gallery")
        compose.onNodeWithTag("template_Glass reflections",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("open_archive").performScrollTo().performClick()
        waitForTag("template_Glass reflections")
        compose.onNodeWithTag("category_Archive").assertIsSelected()
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithTag("category_All").performScrollTo().performClick()
        waitForTag("template_Time / mono")
        compose.onNodeWithTag("template_search").type("glass reflections")
        waitForTag("template_Glass reflections")
    }

    @Test fun compareNewGalleryCards(){
        navigate("Gallery")
        compose.onNodeWithTag("category_Meridian").performScrollTo().performClick()
        cardMenu("Minute marks","compare_card_")
        compose.onNodeWithTag("compare_card_Counter 24").performScrollTo().performClick()
        waitForTag("gallery_pair")
        compose.onNodeWithText("Choose another").performScrollTo().performClick()
        compose.onNodeWithTag("gallery_pair").assertDoesNotExist()
    }
    @Test fun editionControlsAvoidNeighbors(){
        val edge=CanvasLayer.create("Text").copy(action="Refresh",x=0f,y=0f,width=.1f,height=.1f)
        val single=hitBounds(Preset(type="Custom",layers=listOf(edge)),edge,180f,180f,1f)
        check(single.left==0f && single.top==0f && single.width()>=47.99f && single.height()>=47.99f)
        for(d in BlackEdition.designs)for(w in listOf(180,280,359,360,440)){
            val p=StudioParts.forWidth(d.build(),w)
            val controls=p.layers.filter{it.action!="None"}.map{hitBounds(p,it,w.toFloat(),160f,1f)}
            controls.forEachIndexed{i,a->check(controls.drop(i+1).none{android.graphics.RectF.intersects(a,it)}){d.title}}
        }
    }
    @Test fun quickEditsAndCollectionSearch(){
        navigate("Gallery")
        fun tap(tag:String){compose.onNodeWithTag(tag,useUnmergedTree=true).performScrollTo().performClick()}
        tap("category_Music & media")
        compose.onNodeWithTag("template_search").type("playing wide music")
        cardMenu("Now playing","detail_")
        waitForTag("quick_adjust")
        tap("quick_adjust")
        compose.onNodeWithText("Serif").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Spacious").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Use design").performClick()
        waitForTag("quick_preview")
    }

    @Test fun galleryFiltersGroupsAndFinishSelection(){
        navigate("Gallery")
        fun tap(tag:String){
            waitForTag(tag)
            compose.onNodeWithTag(tag,useUnmergedTree=true).performScrollTo()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.waitForIdle()
        }
        compose.onNodeWithTag("gallery_filters").performClick()
        tap("filter_Weather")
        tap("gallery_live")
        tap("show_results")
        waitForTag("template_Weather station")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).assertDoesNotExist()
        compose.onNodeWithText("Live · Turn off").performScrollTo().performClick()
        tap("reset_filters")
        val title="Time / mono"
        val existed=title in StudioPreferences(compose.activity).favorites
        val name="Room-"+java.util.UUID.randomUUID().toString().take(6)
        if(!existed)tap("favorite_"+title)
        tap("category_Favorites")
        tap("new_group")
        waitForTag("group_name")
        compose.onNodeWithTag("group_name").type(name)
        tap("member_"+title)
        compose.onNodeWithTag("save_group").performClick()
        compose.waitForIdle()
        check(GallerySession(compose.activity).groups[name]==setOf(title))
        compose.onNodeWithText("Edit group").performScrollTo().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
        compose.onNodeWithText("Remove group").performClick()
        compose.onNodeWithTag("save_group").performClick()
        if(!existed)tap("favorite_"+title)
        tap("category_All")
        cardMenu(title,"detail_")
        tap("compare_finish_Frost")
        compose.onNodeWithText("✓ Frost").assertExists()
        compose.onNodeWithText("Use design").performClick()
        waitForTag("style_studio")
        compose.onNodeWithTag("preset_Frost").assertIsSelected()
        compose.onNodeWithText("Advanced").performClick()
        compose.onNodeWithText("Background").performScrollTo().performClick()
        tap("section_Surface controls")
        compose.onNodeWithTag("glass_lab",useUnmergedTree=true).assertDoesNotExist()
        tap("section_Surface controls")
        waitForTag("glass_lab")
    }

    @Test fun layoutStudioAndMatchingSet(){
        val ctx=compose.activity
        val button=android.graphics.Bitmap.createBitmap(100,100,android.graphics.Bitmap.Config.ARGB_8888)
        BlackDetails.transport(android.graphics.Canvas(button),android.graphics.RectF(0f,0f,100f,100f),
            CanvasLayer.create("Play / pause"),true,android.graphics.Color.BLACK)
        check(android.graphics.Color.red(button.getPixel(40,50))-android.graphics.Color.red(button.getPixel(50,50))>150)
        val pill=FrameStyle.corner(QuickStyles.apply(Preset(),"Pure OLED"),"Pill")
        for((w,h) in listOf(400 to 180,180 to 400)){
            val image=GlassArt.background(w,h,1f,pill)
            check(image.getPixel(20,20)==0)
            check(image.getPixel(w/2,h/2)==android.graphics.Color.BLACK)
        }
        val weather=StudioLibrary.designs.first{it.title=="Weather station"}.build()
        for(style in listOf("Pure OLED","Invisible")){
            val design=QuickStyles.apply(weather,style)
            val image=CanvasArt.render(ctx,StudioParts.forSize(design,440,200),440,200,1f,sample=true)
            check(image.getPixel(220,12)==if(style=="Invisible")0 else android.graphics.Color.BLACK)
        }
        navigate("Library")
        compose.onNodeWithTag("new_collection").performScrollTo().performClick()
        compose.onNodeWithTag("set_Midnight").performScrollTo().performClick()
        compose.onNodeWithText("Create · 4").assertExists()
        compose.onNodeWithText("Cancel").performClick()
        navigate("Gallery")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("style_studio")
        compose.onNodeWithTag("style_studio").performScrollTo().performClick()
        compose.onNodeWithTag("studio_Layout").performClick()
        compose.onNodeWithTag("surface_Borderless").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Spacious").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("edge_fit").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Pill").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("keep_look").performClick()
    }

    @Test fun fineTuneStudio(){
        navigate("Gallery")
        fun tap(tag:String){compose.onNodeWithTag(tag).performScrollTo().performClick()}
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("style_studio")
        tap("style_studio")
        tap("compare_looks")
        waitForTag("comparison_slider")
        tap("compare_looks")
        compose.onNodeWithTag("studio_Screens").performClick()
        val toggle=compose.onNodeWithTag("separate_layouts")
        if(!toggle.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Selected])tap("separate_layouts")
        compose.onNodeWithTag("studio_Type").performClick()
        compose.onAllNodesWithText("Serif").onFirst().performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("studio_Align").performClick()
        compose.onNodeWithText("Snap").performScrollTo().assertExists()
        compose.onNodeWithTag("keep_look").performClick()
    }

    @Test fun styleStudioComparesAndAppliesLooks(){
        val store=Store(compose.activity)
        val key="Studio-"+java.util.UUID.randomUUID().toString().take(6)
        val target=Preset(name=key,layers=listOf(CanvasLayer.create("Text").copy(value="Keep")))
        val prefs=compose.activity.getSharedPreferences("personal_styles_v1",0)
        store.save(target)
        try{
            navigate("Gallery")
            compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
            waitForTag("style_studio")
            fun tap(tag:String){compose.onNodeWithTag(tag).performScrollTo().performClick()}
            tap("style_studio")
            compose.onNodeWithTag("look_before").performClick().assertIsSelected()
            tap("random_look")
            compose.onNodeWithTag("look_after").assertIsSelected()
            compose.onNodeWithTag("studio_Variations").performClick()
            tap("variation_Frost")
            compose.onNodeWithTag("studio_Saved").performClick()
            compose.onNodeWithTag("style_name").performScrollTo().type(key)
            compose.onNodeWithText("Save personal style").performScrollTo().performClick()
            tap("studio_bulk")
            compose.onNodeWithTag("studio_targets").performScrollToNode(hasText(key+" · Unfiled"))
            compose.onNodeWithText(key+" · Unfiled").performClick()
            compose.onNodeWithText("Apply (1)").performClick()
            compose.onNodeWithTag("keep_look").performClick()
            compose.waitForIdle()
            val saved=store.presets().first{it.id==target.id}
            check(saved.glassStyle=="Frost" && saved.layers.single().value=="Keep")
            check(prefs.contains(key))
        }finally{
            prefs.edit().remove(key).apply()
            store.moveToTrash(setOf(target.id))
        }
    }

    @Test fun savedStyleCanBeAppliedFromEditor(){
        val key="Test-"+java.util.UUID.randomUUID().toString().take(6)
        val prefs=compose.activity.getSharedPreferences("personal_styles_v1",0)
        try{
            navigate("Create")
            openClassic("Clock")
            compose.onNodeWithTag("personal_styles").performScrollTo().performClick()
            compose.onNodeWithTag("style_name").performScrollTo().type(key)
            compose.onNodeWithText("Save personal style").performScrollTo().performClick()
            compose.onNodeWithText("Apply · "+key).performScrollTo().performClick()
            compose.onNodeWithText("Applied "+key).assertExists()
            check(prefs.contains(key))
        }finally{prefs.edit().remove(key).apply()}
    }

    @Test fun personalStylesPreserveDataAndSeparateFoldLayouts(){
        val layer=CanvasLayer.create("Text").copy(value="private words",weight=200)
        val a=LayoutStyle(65,70,8,10,600,3,true)
        val b=LayoutStyle(90,85,12,4,700,2)
        val from=Preset(type="Custom",name="Private title",opacity=72,layout=a,wideLayout=b,
            wideAt=360,photo="private.png",layers=listOf(layer))
        val raw=PersonalStyle.encode(from)
        check(!raw.contains("private",true))
        val target=PremiumGallery.designs.first().build()
        val styled=PersonalStyle.apply(raw,target)
        check(styled.layers==target.layers && styled.id==target.id && styled.name==target.name && styled.opacity==72)
        val saved=Preset.parse(styled.json())
        check(StudioParts.forWidth(saved,359).layout==a && StudioParts.forWidth(saved,360).layout==b)
        check(a.typography(layer).weight==600 && layer.weight==200)
        check(Preset.parse(org.json.JSONObject()).layout==LayoutStyle())
        val first=CanvasLayer.create("Previous").copy(x=.2f,y=.4f,width=.1f,height=.1f)
        val second=CanvasLayer.create("Next").copy(x=.32f,y=.4f,width=.1f,height=.1f)
        val p=from.copy(layers=listOf(first,second))
        val left=hitBounds(p,first,200f,200f,1f)
        val right=hitBounds(p,second,200f,200f,1f)
        check(left.width()>a.box(first,200f,200f).width() && left.right<=right.left && left.height()>=47.9f)
        val clear=from.copy(layout=a.copy(alpha=0),glassStyle="Clear",borderWidth=0)
        val bitmap=CanvasArt.render(compose.activity,clear,140,120,1f)
        check(bitmap.sameAs(android.graphics.Bitmap.createBitmap(140,120,android.graphics.Bitmap.Config.ARGB_8888)))
    }

    @Test fun coordinatedCollectionsKeepTheirLayoutAndActions(){
        val cards=PremiumGallery.designs
        check(cards.groupBy{it.category}.keys.toList()==PremiumGallery.groups)
        check(cards.groupBy{it.category}.values.all{it.size==6})
        check(StudioLibrary.designs.containsAll(cards))
        for(d in cards){
            val base=d.build()
            val p=Preset.parse(base.json())
            check(p.wideAt==360 && p.layers.size in 1..24)
            check(p.layers.map{it.action}==base.layers.map{it.action})
            if(d.category=="Stealth")check(p.opacity==100 && p.borderWidth==0 && p.highlight==0)
            for(w in listOf(240,359,360,440)){
                val layers=StudioParts.forWidth(p,w).layers
                check(layers.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f}){d.title}
                check(layers.all{it.wideBox!=null})
                for((i,a) in layers.withIndex())for(b in layers.drop(i+1)){
                    check(a.x+a.width<=b.x+.001f || b.x+b.width<=a.x+.001f ||
                        a.y+a.height<=b.y+.001f || b.y+b.height<=a.y+.001f){d.title+" "+a.kind+" / "+b.kind}
                }
            }
        }
    }

    @Test fun blackSeriesAdaptsAndMetersRespond(){
        for(d in BlackSeries.designs){
            val p=Preset.parse(d.build().json())
            check(p.wideAt==360 && p.layers.all{it.wideBox!=null})
            val small=StudioParts.forWidth(p,359)
            val large=StudioParts.forWidth(p,360)
            check(small.layers.first().y!=large.layers.first().y || small.layers.first().x!=large.layers.first().x)
            for(layout in listOf(small,large)){
                check(layout.layers.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                val keys=layout.layers.filter{it.option=="Transport"}
                if(d.title in listOf("Tape A","Needle drop")){
                    check(keys.map{it.action}==listOf("Previous","Play / pause","Next"))
                    check(keys.zipWithNext().all{(a,b)->a.x+a.width<=b.x+.001f})
                }
            }
        }
        fun meter(option:String,percent:String):android.graphics.Bitmap{
            val layer=CanvasLayer.create("Progress").copy(x=0f,y=0f,width=1f,height=1f,option=option,meter=percent)
            return CanvasArt.render(compose.activity,Preset(type="Custom",layers=listOf(layer)),160,100,1f)
        }
        for(mode in listOf("Tape","Dots")){
            val empty=meter(mode,"0")
            val full=meter(mode,"100")
            check(!empty.sameAs(full))
            check(!empty.sameAs(meter(mode,"50")))
            if(mode=="Dots")check(full.getPixel(40,90)==android.graphics.Color.WHITE)
        }
    }

    @Test fun blackSeriesSurvivesSavingAndLauncherInflation(){
        compose.activityRule.scenario.onActivity{c->
            check(BlackSeries.designs.size==8)
            for(d in BlackSeries.designs){
                val initial=d.build()
                val p=Preset.parse(initial.json())
                check(initial.layers.map{it.id}==p.layers.map{it.id})
                for(w in listOf(236,440)){
                    val h=if(d.wide)152 else 220
                    val layout=StudioParts.forWidth(p,w)
                    check(CanvasArt.render(c,layout,w,h,1f).width==w)
                    val view=CanvasArt.views(c,654321,layout,w,h).apply(c,android.widget.FrameLayout(c))
                    // Launchers keep their own round corners off a widget that marks its background this way.
                    if(android.os.Build.VERSION.SDK_INT>=31)check(view.findViewById<android.view.View>(android.R.id.background).clipToOutline)
                    if(p.layers.any{it.option in listOf("Matrix","Segments")}){
                        val clock=view.findViewById<android.widget.TextClock>(R.id.layer_clock)
                        check(clock.format12Hour.toString()=="h:mm" && clock.format24Hour.toString()=="HH:mm")
                        val font=if(p.layers.first{it.kind=="Clock"}.option=="Matrix")R.font.mg_matrix else R.font.mg_segments
                        check(clock.typeface==c.resources.getFont(font))
                    }
                }
            }
            val rim=BlackSeries.finish(Preset(radius=18),"Rim")
            val oled=BlackSeries.finish(rim,"OLED")
            check(oled.radius==18 && oled.borderWidth==0 && oled.edgeGlow==0)
            val image=GlassArt.background(160,100,1f,oled)
            check(image.getPixel(80,50)==android.graphics.Color.BLACK)
            check(image.getPixel(0,0)==android.graphics.Color.TRANSPARENT)
        }
    }

    @Test fun blackOnlyGalleryAndLegacyRendering(){
        fun neutral(hex:String)=hex.length==7 && hex.substring(1,3)==hex.substring(3,5) && hex.substring(3,5)==hex.substring(5,7)
        StudioLibrary.designs.forEachIndexed{i,d->
            val original=d.build()
            val styled=GalleryLook.apply(original,listOf(i%4,i%30,i%15,i%10,90))
            for(p in listOf(original,styled)){
                check(p.gradientStart=="#000000" && p.gradientEnd=="#000000") { d.title }
                check(neutral(p.color) && neutral(p.glowColor) && neutral(p.kit.ink))
                check(p.layers.all{!it.accent && neutral(it.color) && neutral(it.outlineColor) &&
                    (it.fillEnd.isEmpty() || neutral(it.fillEnd)) && (it.glowInk.isEmpty() || neutral(it.glowInk))})
            }
        }
        val legacy=Preset(type="Custom",opacity=100,glassStyle="Gradient",gradientStart="#FA1000",gradientEnd="#19DDED",
            glowColor="#00FF00",layers=listOf(CanvasLayer.create("Text").copy(color="#F07300",value="Test",accent=true)))
        val before=legacy.json().toString()
        val b=CanvasArt.render(compose.activity,legacy,240,160,1f)
        check(b.getPixel(120,120)==android.graphics.Color.BLACK)
        for(y in 0 until b.height)for(x in 0 until b.width){
            val rgb=b.getPixel(x,y)
            check(android.graphics.Color.red(rgb)==android.graphics.Color.green(rgb) && android.graphics.Color.green(rgb)==android.graphics.Color.blue(rgb))
        }
        check(legacy.json().toString()==before)
        check(BlackStyle.display(legacy).layers.single().id==legacy.layers.single().id)
        check(QuietWidget.safe(legacy).gradientStart=="#000000")
    }

    @Test fun newGalleryStylesAndHabitRollover(){
        val designs=DesignLibrary.designs
        check(designs.size==60 && designs.groupBy{it.category}.size==10)
        check(designs.groupBy{it.category}.values.all{it.size==6})
        check(GalleryLook.colors.distinct().size==30 && GalleryLook.gradients.size==15 && GalleryLook.finishes.size==10)
        for((i,d) in designs.withIndex()){
            val p=Preset.parse(d.build().json())
            check(p.wideAt==360 && p.layers.size in 1..24 && p.layers.all{it.wideBox!=null})
            val styled=GalleryLook.apply(p,listOf(i%4,i%30,i%15,i%10,77))
            check(styled.opacity==77 && styled.layers.map{it.id}==p.layers.map{it.id})
            for(width in listOf(260,440)){
                val layout=StudioParts.forWidth(styled,width)
                check(layout.layers.all{it.x>=0 && it.y>=0 && it.x+it.width<=1.001f && it.y+it.height<=1.001f})
            }
            val safe=QuietWidget.safe(p)
            check(safe.layers.isEmpty() && safe.apps.isEmpty() && safe.photo.isEmpty() && safe.kit.pages.isEmpty())
        }
        val habit=designs.single{it.title=="Habit"}.build()
        val l=habit.layers.single{it.daily()}
        val tapped=checkNotNull(WidgetInteraction.applyTap(habit,"task:"+l.id+":0"))
        val today=Preset.parse(tapped.json()).layers.single{it.daily()}
        check(today.today().value.startsWith("[x]") && today.today("2099-03-02").value.startsWith("[ ]"))
        check(WidgetHealth.periodic(habit))
        compose.activityRule.scenario.onActivity{c->
            val host=android.appwidget.AppWidgetHostView(c)
            val view=QuietWidget.views(c,QuietWidget.safe(habit),200,100,"Center","Battery").apply(c,host)
            check(!view.hasOnClickListeners() && view.findViewById<android.widget.TextView>(R.id.quiet_power).visibility==android.view.View.VISIBLE)
        }
    }
    @Test fun openFoldDesignAndQuietPreview(){
        navigate("Gallery")
        compose.onNodeWithTag("gallery_filters").performClick()
        compose.onNodeWithTag("gallery_Unfolded").performScrollTo().performClick()
        compose.onNodeWithTag("category_Fold Exclusive").performScrollTo().performClick()
        cardMenu("Dual Panel","detail_")
        waitForTag("gallery_style")
        compose.onNodeWithTag("gallery_style").performScrollTo().performClick()
        compose.onNodeWithText("Randomize").performScrollTo().performClick()
        compose.onNodeWithTag("quiet_preview").performScrollTo().performClick()
        compose.onNodeWithTag("save_quiet").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Back").performClick()
    }

    @Test fun renderAllGalleryDesignsInsideWidgetHost(){
        compose.activityRule.scenario.onActivity{c->
            val host=android.appwidget.AppWidgetHostView(c)
            StudioLibrary.designs.forEach{design->
                val p=design.build()
                for(space in listOf(240,440)){
                    val body=GlassWidget.views(c,-1,p,space,220)
                    val (width,height)=HomeSize.card(space,220)
                    val view=body.apply(c,host)
                    check(view!=null)
                    val preview=SizeForms.arrange(p,width,height)?:StudioParts.forWidth(p,width)
                    val density=c.resources.displayMetrics.density
                    // Automatic tap targets go below chosen actions.
                    val clocks=preview.layers.sortedBy{if(TapTargets.automatic(preview,it)==null)1 else 0}.filter{!it.hidden && it.kind in listOf("Clock","Date","World clock","Analog clock") && !WidgetFonts.drawnDate(it)}
                    val parent=view.findViewById<android.view.ViewGroup>(R.id.custom_layers)
                    val native=(0 until parent.childCount).map{parent.getChildAt(it)}
                        .filter{it.id==R.id.clock_bounds || it.id==R.id.analog_bounds}
                    check(clocks.size==native.size){design.title+" native clock count"}
                    clocks.zip(native).forEach{(layer,child)->
                        val r=preview.layout.box(layer,width*density,height*density)
                        // Text clocks keep the 2 dp side gap that drawn text has.
                        if(layer.kind!="Analog clock")r.inset(2*density,0f)
                        check(kotlin.math.abs(child.paddingLeft-r.left)<1 && kotlin.math.abs(child.paddingTop-r.top)<1 &&
                            kotlin.math.abs(width*density-child.paddingRight-r.right)<1 &&
                            kotlin.math.abs(height*density-child.paddingBottom-r.bottom)<1){design.title+" native clock placement"}
                    }
                    val stack=StackEngine.wrap(c,12345,StackEngine.Page(p,0,2,"Numbers"),body)
                    val frame=stack.apply(c,host)
                    check(frame.findViewById<android.widget.TextView>(R.id.stack_previous).hasOnClickListeners())
                    val next=frame.findViewById<android.widget.TextView>(R.id.stack_next)
                    check(next.hasOnClickListeners() && next.text.toString().contains("1 / 2"))
                }
            }
        }
    }
    @Test fun appearanceSurvivesRecreationAndShapesNewTemplates(){
        val preferences=compose.activity.getSharedPreferences("studio_appearance",0)
        val previous=StudioAppearance(preferences)
        try{
            openSection("Appearance")
            compose.onNodeWithText("Preview wallpaper").performScrollTo().performClick()
            compose.onNodeWithTag("choice_Dusk").performClick()
            compose.onNodeWithText("Default style").performScrollTo().performClick()
            compose.onNodeWithTag("choice_Frost").performClick()
            compose.activityRule.scenario.recreate()
            waitForTag("settings_page")
            compose.onNodeWithText("Dusk").assertExists()
            navigate("Gallery")
            compose.onNodeWithTag("template_Time / mono").performScrollTo().performClick()
            waitForTag("quick_preview")
            compose.onNodeWithTag("preset_Frost").assertIsSelected()
            compose.onNodeWithText("Layout").performScrollTo().performClick()
            compose.onNodeWithText("Preview size").performScrollTo().assertIsDisplayed()
        }finally{
            previous.choose("style",previous.style)
            previous.choose("wallpaper",previous.wallpaper)
        }
    }

    @Test fun livingPreviewsAndSavedSchedule(){
        val ctx=compose.activity
        val weather=StudioLibrary.designs.first{it.title=="Weather station"}.build()
        val vinyl=StudioLibrary.designs.first{it.title=="Vinyl player"}.build()
        fun image(p:Preset,t:Long,sky:String?)=CanvasArt.render(ctx,StudioParts.forWidth(p,440),440,200,1f,
            sample=true,animationMs=t,sky=sky)
        for(design in LiveGallery.designs){
            val p=design.build()
            val condition=if(p.layers.any{it.kind=="Weather"})"Rain" else null
            check(!image(p,200,condition).sameAs(image(p,1550,condition))){design.title}
        }
        for(sky in Atmosphere.conditions)check(!image(weather,200,sky).sameAs(image(weather,1550,sky))){sky}
        check(!image(vinyl,200,null).sameAs(image(vinyl,1550,null)))
        val key="Look-"+java.util.UUID.randomUUID()
        val prefs=ctx.getSharedPreferences("personal_styles_v1",0)
        val scheduled=vinyl.copy(smart=SmartRule(mode="Saved styles",dayLook=key,nightLook=key))
        try{
            prefs.edit().putString(key,PersonalStyle.encode(QuickStyles.apply(vinyl,"Frost"))).apply()
            val result=SmartRules.effective(ctx,scheduled)
            check(result.glassStyle=="Frost" && result.layers==vinyl.layers)
        }finally{prefs.edit().remove(key).apply()}
        check(SmartRules.effective(ctx,scheduled)==scheduled)
        navigate("Gallery")
        compose.onNodeWithTag("template_Weather station",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithText("Content").performScrollTo().performClick()
        compose.onNodeWithTag("motion_sample").performScrollTo().performClick()
        compose.onNodeWithText("Rain").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Done").performClick()
    }

    @Test fun weeklyAgendaAndPhotoVariants(){
        navigate("Gallery")
        compose.onNodeWithTag("template_Month at a glance",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithText("Content").performScrollTo().performClick()
        compose.onNodeWithText("Tap to switch").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Week + agenda").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Connect calendar").performScrollTo().assertExists()
        compose.onNodeWithText("Month").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Connect calendar").assertDoesNotExist()
        val ctx=compose.activity
        val film=StudioLibrary.designs.single{it.title=="Photo mosaic"}.build().layers.single()
        val out=android.graphics.Bitmap.createBitmap(440,200,android.graphics.Bitmap.Config.ARGB_8888)
        for(count in 1..6){
            out.eraseColor(android.graphics.Color.TRANSPARENT)
            EditionArt.film(android.graphics.Canvas(out),android.graphics.RectF(0f,0f,440f,200f),film,List(count){GallerySamples.art(it)})
            check(out.getPixel(40,100)!=0 || out.getPixel(70,100)!=0)
        }
        for(title in listOf("Weather station","Vinyl player","Across the world","Room dashboard","Until then")){
            val template=StudioLibrary.designs.single{it.title==title}.build()
            for(w in listOf(240,440)){
                val p=StudioParts.forWidth(template,w)
                check(CanvasArt.render(ctx,p,w,220,1f).width==w)
            }
        }
    }

    @Test fun signatureGalleryAndForecast(){
        navigate("Gallery")
        compose.onNodeWithTag("category_Signature").performScrollTo().performClick()
        for(d in Signature.designs){
            compose.onNodeWithTag("template_"+d.title,useUnmergedTree=true).assertExists()
            for(w in listOf(240,440)){
                val p=StudioParts.forWidth(d.build(),w)
                val bitmap=CanvasArt.render(compose.activity,p,w,220,1f,sample=true)
                check(bitmap.width==w && bitmap.height==220)
            }
        }
        compose.onNodeWithTag("template_Weather / hourly").performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithText("Weather location").performScrollTo().assertIsDisplayed()
    }

    @Test fun sideBySideGallery(){
        waitForTag("gallery_page")
        compose.onNodeWithTag("gallery_filters").performClick()
        val both=compose.onNodeWithTag("gallery_Both")
        both.performScrollTo().assertIsDisplayed().performTouchInput{click()}
        compose.waitForIdle()
        both.assertIsSelected()
        for(side in listOf("cover","unfolded")){
            val label="Time / mono "+side
            compose.waitUntil(10000){compose.onAllNodesWithContentDescription(label,useUnmergedTree=true).fetchSemanticsNodes().size==1}
            compose.onNodeWithContentDescription(label,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        }
    }
    @Test fun playbackFramesAndArtworkActions(){
        val ctx=compose.activity
        val sleeve=android.graphics.Bitmap.createBitmap(64,64,android.graphics.Bitmap.Config.ARGB_8888)
        sleeve.eraseColor(android.graphics.Color.RED)
        android.graphics.Canvas(sleeve).drawRect(0f,0f,32f,32f,android.graphics.Paint().apply{color=android.graphics.Color.BLUE})
        val metadata=android.media.MediaMetadata.Builder()
            .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION,180000L)
            .putBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART,sleeve).build()
        val session=android.media.session.MediaSession(ctx,"MonoGlass test")
        try{
            session.setMetadata(metadata)
            val controller=session.controller
            val art=requireNotNull(Music.art(controller))
            check(android.graphics.Color.red(PlaybackStyle.tint(art))>android.graphics.Color.blue(PlaybackStyle.tint(art)))
            val play=android.media.session.PlaybackState.STATE_PLAYING
            val pause=android.media.session.PlaybackState.STATE_PAUSED
            val next=android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT
            check(PlaybackStyle.supports("Next",next) && !PlaybackStyle.supports("Previous",next))
            fun frame(state:Int)=PlaybackFrame(android.media.session.PlaybackState.Builder()
                .setState(state,50000L,1f,0L).setActions(next).build(),metadata,art)
            val base=Preset(type="Custom",glassStyle="Solid",opacity=100,radius=0,borderWidth=0,
                kit=Kit(albumGlow=true),layers=listOf(CanvasLayer.create("Album art").copy(x=.2f,y=.2f,
                    width=.6f,height=.6f,spin=true,mask="Circle")))
            fun render(p:Preset,state:Int,time:Long)=CanvasArt.render(ctx,p,260,260,1f,
                animationMs=time,playback=frame(state))
            val label=CanvasLayer.create("Text").copy(value="{remaining}")
            val resolved=Expressions.resolve(ctx,base.copy(layers=listOf(label)),frame(pause))
            check(resolved.layers.single().value=="−2:10")
            val paused=render(base,pause,0)
            check(paused.sameAs(render(base,pause,3000)))
            check(!paused.sameAs(render(base,play,3000)))
            val color=paused.getPixel(10,10)
            check(android.graphics.Color.red(color)>android.graphics.Color.blue(color))
            check(render(base.copy(kit=Kit()),pause,0).getPixel(10,10)==android.graphics.Color.BLACK)
            for(mode in listOf("Ribbon","Mirror")){
                val bars=base.copy(layers=listOf(CanvasLayer.create("Music bars").copy(option=mode)))
                check(!render(bars,play,0).sameAs(render(bars,play,400)))
                check(render(bars,pause,0).sameAs(render(bars,pause,400)))
            }
        }finally{session.release()}
        navigate("Gallery")
        compose.onNodeWithTag("category_Hi-Fi").performScrollTo().performClick()
        cardMenu("Turntable","detail_")
        waitForTag("template_detail")
        compose.onNodeWithText("Use design").performClick()
        compose.onNodeWithText("Content").performScrollTo().performClick()
        compose.onNodeWithTag("album_glow").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("flip_artwork").performScrollTo().performClick().assertIsSelected()
    }

    @Test fun appListFillsFromOnePicker(){
        val c=compose.activity
        val app=c.packageName
        navigate("Gallery")
        compose.onNodeWithTag("category_Productivity").performScrollTo().performClick()
        waitForTag("template_App list")
        compose.onNodeWithTag("template_App list",useUnmergedTree=true).performScrollTo().performClick()
        waitForTag("quick_preview")
        compose.onNodeWithText("Content").performScrollTo().performClick()
        compose.onNodeWithTag("choose_apps").performScrollTo().performClick()
        compose.onNodeWithText("Search apps").type("MonoGlass")
        waitForTag("pick_"+app)
        compose.onNodeWithTag("pick_"+app).performClick().assertIsOn()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("Choose apps (1/4)").assertExists()
        // Scrolling to a chip only moves its own row, so bring the whole row into view first.
        compose.onNodeWithTag("icon_sources").performScrollTo()
        compose.onNodeWithTag("icons_phone").performClick().assertIsSelected()
        compose.onNodeWithTag("icons_pack").performClick().assertIsSelected()
        compose.onNodeWithTag("icons_tiles").performClick().assertIsSelected()
        // Real installed icons draw at every size.
        for(title in listOf("App list","App grid")){
            var p=StudioLibrary.designs.single{it.title==title}.build()
            val installed=c.packageManager.queryIntentActivities(android.content.Intent(android.content.Intent.ACTION_MAIN).addCategory(android.content.Intent.CATEGORY_LAUNCHER),0)
                .map{it.activityInfo.packageName}.distinct()
            installed.forEach{p=AppPicks.toggle(p,it)}
            val tiles=p
            for(source in listOf("",AppPicks.phone,AppPicks.packed("missing.pack"))){
            p=AppPicks.withSource(tiles,source)
            for((w,h) in listOf(170 to 170,350 to 160,350 to 80)){
                val view=StudioParts.forSize(p,w,h)
                val image=CanvasArt.render(c,view,w,h,1f)
                val empty=CanvasArt.render(c,view.copy(layers=emptyList()),w,h,1f)
                check(!image.sameAs(empty)){title}
            }
            }
        }
    }

    @Test fun templateDetailsAndMusicEditor(){
        navigate("Gallery")
        compose.onNodeWithTag("category_Hi-Fi").performScrollTo().performClick()
        cardMenu("Turntable","detail_")
        waitForTag("template_detail")
        compose.onNodeWithTag("template_detail").assert(hasText("Turntable"))
        compose.onNodeWithText("Use design").performClick()
        waitForTag("header_settings")
        compose.onNodeWithText("Advanced").performClick()
        compose.onNodeWithText("Background").performScrollTo().performClick()
        compose.onNodeWithTag("stack_controls").performScrollTo().performClick()
        compose.onNodeWithText("Interval").performScrollTo().assertExists()
    }

    @Test fun libraryActionsCanBeUndone(){
        val store=Store(compose.activity.applicationContext)
        val run=java.util.UUID.randomUUID().toString().take(6)
        val older=Preset(name="Older "+run,folder="Test "+run)
        val item=Preset(name="Undo check "+run,folder="Test "+run)
        store.merge(listOf(older,item))
        val before=store.presets()
        // Edits that were never saved follow the design to its new folder and back.
        store.saveDraft(WidgetDraft(item.copy(title="Unsaved"),"Small"))
        fun menu(action:String){
            compose.onNodeWithTag("design_menu_"+item.id).performScrollTo().performClick()
            waitForTag(action)
            compose.onNodeWithTag(action).performClick()
            compose.waitForIdle()
        }
        fun draft()=store.drafts().single{it.preset.id==item.id}.preset
        try{
            navigate("Library")
            compose.onNodeWithTag("folder_"+item.folder).performScrollTo().performClick()
            menu("move_design")
            compose.onNodeWithTag("folder_name").type("Moved "+run)
            compose.onNodeWithText("Move").performClick()
            compose.waitForIdle()
            check(store.presets().single{it.id==item.id}.folder=="Moved "+run && draft().folder=="Moved "+run)
            compose.onNodeWithTag("library_undo").assertIsDisplayed().performClick()
            compose.waitForIdle()
            check(store.presets()==before && draft().folder==item.folder && draft().title=="Unsaved")
            menu("delete_design")
            check(store.deleted().first().id==item.id && store.presets().none{it.id==item.id})
            compose.onNodeWithTag("library_undo").assertIsDisplayed().performClick()
            compose.waitForIdle()
            check(store.presets()==before && store.deleted().none{it.id==item.id})
        }finally{
            store.discardDraft(item.id)
            store.moveToTrash(setOf(item.id,older.id))
        }
    }

    @Test fun recoverThroughLibraryControls(){
        val c=compose.activity.applicationContext
        val store=Store(c)
        val item=Preset(name="Recovery check",folder="Test "+java.util.UUID.randomUUID().toString().take(6))
        store.merge(listOf(item))
        navigate("Library")
        compose.onNodeWithTag("folder_"+item.folder).performScrollTo().performClick()
        compose.onNodeWithTag("bulk_edit").performScrollTo().performClick()
        compose.onNodeWithTag("bulk_item_"+item.id).performClick()
        compose.onNodeWithText("Delete").performClick()
        compose.onNodeWithText("Move to trash").performClick()
        compose.waitForIdle()
        check(store.deleted().first().id==item.id)
        compose.onNodeWithTag("recently_deleted").performScrollTo().performClick()
        compose.onNodeWithTag("restore_item_0").performClick()
        compose.waitForIdle()
        check(store.presets().any{it==item} && store.deleted().none{it.id==item.id})
    }

    @Test fun oledGalleryAndMockup() {
        navigate("Gallery")
        compose.onNodeWithTag("category_OLED").performScrollTo().performClick()
        compose.onNodeWithTag("template_Week ahead").performScrollTo().performClick()
        compose.onNodeWithText("Save").performClick()
        navigate("Library")
        compose.onNodeWithText("Home screen mockup").performScrollTo().performClick()
        compose.onNodeWithText("Home screen").assertIsDisplayed()
        compose.onNodeWithText("5 × 6").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithText("Done").performClick()
        val heights = listOf(180,160,220,120,200,240).map { android.util.SizeF(300f,it.toFloat()) }
        val sizes = FoldOptions.sizes(heights,360)
        check(sizes.first().height==120f && sizes.last().height==240f)
    }

    @Test fun materialsAreNeutralDistinctAndSaved(){
        val p=Preset(opacity=100,borderWidth=0,glassStyle="Solid")
        val images=BlackMaterials.names.map{name->
            val item=p.copy(finish=GlassFinish(material=name,texture=90))
            val stored=Preset.parse(item.json())
            check(stored.finish==item.finish)
            val b=WidgetImages.background(160,120,1f,stored)
            for(y in 20..100 step 4)for(x in 20..140 step 4){
                val v=b.getPixel(x,y)
                check(android.graphics.Color.red(v)==android.graphics.Color.blue(v) && android.graphics.Color.red(v)==android.graphics.Color.green(v))
            }
            b
        }
        images.forEachIndexed{i,b->check(images.take(i).none{it.sameAs(b)})}
        val raised=p.copy(finish=GlassFinish(relief="Raised",bevel=95))
        val inset=raised.copy(finish=raised.finish.copy(relief="Recessed"))
        check(!GlassArt.background(160,120,1f,raised).sameAs(GlassArt.background(160,120,1f,inset)))
        check(BlackSeries.finish(raised,"OLED").finish.relief=="Flat")
    }

    @Test fun persistentHistoryAndSelectiveDraftRestore() {
        val c = compose.activity.applicationContext
        val prefix = java.util.UUID.randomUUID().toString()
        val isolated = object:android.content.ContextWrapper(c) {
            override fun getSharedPreferences(name:String,mode:Int) = c.getSharedPreferences(prefix+name,mode)
        }
        val file = java.io.File(c.cacheDir,prefix+".zip")
        val original = Preset(name="First")
        val draft = original.copy(name="Second")
        try {
            val history = StudioHistory(original)
            history.record(original,draft,"name")
            history.canvas.mark(original to true)
            history.persist(isolated,draft)
            val reopened = StudioHistory(draft)
            reopened.restore(isolated,draft)
            check(reopened.undo(draft)==original && reopened.redo(original)==draft)
            val canvas = StudioHistory(draft)
            canvas.restore(isolated,draft)
            check(canvas.canvas.past.single()==(original to true))
            Store(isolated).saveDraft(WidgetDraft(draft,"Wide"))
            file.outputStream().use { StudioArchive.write(isolated,it,listOf(original),"Obsidian") }
            val uri = android.net.Uri.fromFile(file)
            var review: StudioArchive.Preview? = null
            StudioArchive.read(isolated,uri) { review=it }
            val preview = checkNotNull(review)
            check(preview.entries==listOf(original,draft))
            val result = StudioArchive.read(isolated,uri,StudioArchive.Selection(setOf(1),false,preview.manifest))
            check(result.presets.isEmpty() && result.theme==null)
            check(result.drafts.single().previewSize=="Wide")
            check(result.drafts.single().preset.id!=original.id)
            result.install(isolated)
            check(Store(isolated).drafts().size==2)
        } finally {
            file.delete()
            listOf("monoglass","undo_history","local_history","personal_styles_v1").forEach { c.deleteSharedPreferences(prefix+it) }
        }
    }

    @Test fun bulkManagementAndPrivateStyleBackups(){
        val c=compose.activity.applicationContext
        val prefix="library_"+java.util.UUID.randomUUID().toString()
        val isolated=object:android.content.ContextWrapper(c){
            override fun getSharedPreferences(name:String,mode:Int)=c.getSharedPreferences(prefix+name,mode)
        }
        val file=java.io.File(c.cacheDir,prefix+".zip")
        val uri=android.net.Uri.fromFile(file)
        try{
            val store=Store(isolated)
            val one=Preset(name="One",title="Keep this",finish=GlassFinish(zoom=150))
            val two=Preset(name="Two",kit=Kit(pages=listOf(one.id)))
            val other=Preset(name="Other")
            store.merge(listOf(one,two,other))
            val style=Preset(opacity=80,finish=GlassFinish(material="Carbon fiber",relief="Raised"))
            val ids=setOf(one.id,two.id)
            check(store.bulk(ids){PersonalStyle.copy(style,it).copy(folder="Audio")}==2)
            val saved=store.presets()
            check(saved.last()==other && saved.first().finish.zoom==150 && saved.first().title==one.title)
            check(store.moveToTrash(ids)==2 && store.deleted().size==2 && store.presets()==listOf(other))
            store.save(one.copy(name="Newer"))
            check(store.recover()==2 && store.deleted().isEmpty())
            val restored=store.presets()
            val recovered=restored.single{it.name=="One"}
            check(recovered.id!=one.id && recovered.folder=="Audio" && recovered.finish.material=="Carbon fiber")
            check(restored.single{it.id==two.id}.kit.pages==listOf(recovered.id))
            val prefs=isolated.getSharedPreferences("personal_styles_v1",0)
            prefs.edit().putString("Night",PersonalStyle.encode(style)).apply()
            file.outputStream().use{StudioArchive.write(isolated,it,listOf(one),previews=true)}
            check(StudioArchive.read(isolated,uri).styles.isEmpty())
            file.outputStream().use{StudioArchive.write(isolated,it,emptyList(),store.theme())}
            val backup=StudioArchive.read(isolated,uri)
            prefs.edit().putString("Night",PersonalStyle.encode(one)).apply()
            check(backup.install(isolated)==1 && backup.install(isolated)==0)
            check(PersonalStyle.apply(prefs.getString("Night (2)","")!!,one).finish.relief=="Raised")
            check(prefs.getString("Night","")==PersonalStyle.encode(one))
        }finally{
            file.delete()
            for(name in listOf("monoglass","local_history","personal_styles_v1"))c.deleteSharedPreferences(prefix+name)
        }
    }

    @Test fun previousSaveRestoresAsAnIndependentCopy(){
        val c=compose.activity.applicationContext
        val prefix="test_vault_"+java.util.UUID.randomUUID().toString()
        val isolated=object:android.content.ContextWrapper(c){
            override fun getSharedPreferences(name:String,mode:Int)=c.getSharedPreferences(prefix+name,mode)
        }
        try{
            val store=Store(isolated)
            val first=Preset(name="Original",type="Custom",layers=listOf(CanvasLayer.create("Text")))
            store.save(first)
            store.save(first.copy(name="Current"))
            val older=Preset.parse(Vault.versions(isolated).first().getJSONObject("design"))
            val duplicate=StudioParts.duplicate(older)
            store.save(duplicate)
            check(store.presets().any{it.id==first.id && it.name=="Current"})
            check(store.presets().any{it.id!=first.id && it.name=="Original copy"})
            check(!WidgetHealth.periodic(first))
            check(WidgetHealth.periodic(first.copy(layers=listOf(CanvasLayer.create("Text").copy(value="{storage}%")))))
        }finally{
            c.deleteSharedPreferences(prefix+"monoglass")
            c.deleteSharedPreferences(prefix+"local_history")
        }
    }

    @Test fun roomDiscoveryAndFoldPlayers(){
        val rows=RoomEntity.parse("""[
            {"entity_id":"light.desk","room":"Office","device":"Lamp","state":"on","attributes":{"friendly_name":"Desk","supported_color_modes":["xy"]}},
            {"entity_id":"switch.fan","state":"off"},
            {"entity_id":"sensor.hall","attributes":{"device_class":"temperature"}},
            {"entity_id":"light.invalid/name"},{"entity_id":"lock.door"}]""")
        check(rows.size==3)
        val lamp=rows.first{it.id=="light.desk"}
        check(lamp.room=="Office" && lamp.device=="Lamp" && lamp.status=="on")
        val light=lamp.bind(CanvasLayer.create("HA control").copy(option="Light color"))
        check(light.option=="Light color" && HomeAssistant.service(light)==("light" to "turn_on"))
        val body=HomeAssistant.command(light,35,listOf(255,90,10))
        check(body.getJSONArray("rgb_color").getInt(1)==90 && body.getInt("brightness_pct")==35)
        check(runCatching{HomeAssistant.command(light,50,listOf(300,1,2))}.isFailure)
        check(runCatching{HomeAssistant.command(light,50)}.isFailure)
        check(rows.first{it.id=="switch.fan"}.bind(light).option=="Toggle switch")
        check(rows.first{it.id=="sensor.hall"}.bind(light).option=="Temperature")
        check(Kit.parse(org.json.JSONObject().put("player","unknown")).player=="Auto")
        val newDesigns=StudioLibrary.designs.filter{it.title in listOf("Evening lights","Room overview","Plexamp · Vinyl","Spotify · Horizon")}
        check(newDesigns.size==4)
        for(entry in newDesigns){
            val p=Preset.parse(entry.build().json())
            check(p.wideAt==360 && p.layers.all{it.wideBox!=null})
            if(entry.category=="Hi-Fi"){
                check(p.kit.player==entry.title.substringBefore(" ·"))
                check(p.layers.any{it.kind=="Progress"})
            }else check(p.layers.all{it.value.isEmpty() && it.option in AdvancedElements.haActions})
            for(width in listOf(260,440)){
                val layout=StudioParts.forWidth(p,width)
                check(layout.layers.all{it.x+it.width<=1.001f && it.y+it.height<=1.001f})
                check(CanvasArt.render(compose.activity,layout,width,220,1f,animationMs=750).width==width)
            }
        }
    }

    @Test fun homeStateAndCommandBoundaries(){
        val light=CanvasLayer.create("HA control").copy(option="Brightness",value="light.desk")
        val sensor=light.copy(option="Temperature",value="sensor.temperature")
        val scene=light.copy(option="Activate scene",value="scene.relax")
        check(HomeAssistant.command(light,55).getInt("brightness_pct")==55)
        check(HomeAssistant.service(scene)==("scene" to "turn_on"))
        check(HomeAssistant.readable(sensor) && !HomeAssistant.readable(scene))
        check(runCatching{HomeAssistant.command(sensor,50)}.isFailure)
        check(runCatching{HomeAssistant.command(light,0)}.isFailure)
        check(!HomeAssistant.valid(light.copy(value="light.bad/../../../")))
        val state=org.json.JSONObject().put("state","on").put("attributes",org.json.JSONObject().put("brightness",128))
        check(HomeAssistant.parseReading(state,1L).percent==50)
        val temp=org.json.JSONObject().put("state","22").put("attributes",org.json.JSONObject().put("unit_of_measurement","°C"))
        check(HomeAssistant.parseReading(temp,1L).display=="22 °C")
        val dashboard=StudioLibrary.designs.first{it.title=="Room dashboard"}.build()
        check(dashboard.layers.size==4 && dashboard.layers.all{it.action=="Home Assistant" && it.option in AdvancedElements.haActions && it.color.startsWith("#")})
        val privateDesign=dashboard.copy(layers=listOf(light,sensor,scene))
        check(StudioArchive.shareCopy(privateDesign).layers.all{it.value.isBlank()})
    }

    @Test fun foldSizeChoicesAndTransparentGlass(){
        val raw=listOf(180,200,240,280,340,380,420,650,650).map{android.util.SizeF(it.toFloat(),180f)}
        val chosen=FoldOptions.sizes(raw,360)
        check(chosen.map{it.width}.toSet()==setOf(180f,340f,380f,650f))
        check(FoldOptions.sizes(listOf(android.util.SizeF(0f,0f)),360).isEmpty())
        val bitmap=android.graphics.Bitmap.createBitmap(360,160,android.graphics.Bitmap.Config.ARGB_8888)
        val canvas=android.graphics.Canvas(bitmap)
        val box=android.graphics.RectF(0f,0f,360f,160f)
        val p=Preset(highlight=75,frost=10,edgeGlow=40)
        GlassEffects.decorate(canvas,box,20f,1f,QuickStyles.apply(p,"Transparent"))
        check(bitmap.getPixel(180,80)==0)
        GlassEffects.decorate(canvas,box,20f,1f,p)
        val first=bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888,false)
        bitmap.eraseColor(0)
        GlassEffects.decorate(canvas,box,20f,1f,p.copy(gradientAngle=315))
        check(!bitmap.sameAs(first))
        check(StudioDiagnostics.report(compose.activity).contains("Window "))
    }

    @Test fun reflectionControlsRespondToTouch(){
        navigate("Create")
        openClassic("Clock")
        compose.onNodeWithTag("glass_lab").performScrollTo().performClick()
        waitForTag("glass_surface")
        compose.onNodeWithTag("look_Liquid",useUnmergedTree=true).performScrollTo().assertIsDisplayed().performTouchInput{click()}
        val angle=compose.onNodeWithTag("light_angle",useUnmergedTree=true)
        angle.assert(hasText("Angle · 230°"))
        compose.onNodeWithTag("glass_surface",useUnmergedTree=true).performScrollTo().performTouchInput{
            swipe(center,center+androidx.compose.ui.geometry.Offset(width*.28f,0f),500)
        }
        angle.assert(!hasText("Angle · 230°"))
        compose.onNodeWithText("Reflection · 58%",useUnmergedTree=true).assertExists()
    }

    @Test fun launcherSwitchRoundTripOnDisposableEmulator(){
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        assumeTrue(InstrumentationRegistry.getArguments().getString("monoglassResizeTest")=="true")
        assumeTrue(android.os.Build.FINGERPRINT.contains("emulator") || android.os.Build.MODEL.contains("sdk_gphone") || android.os.Build.HARDWARE in setOf("ranchu","goldfish"))
        val c=compose.activity
        val manager=android.appwidget.AppWidgetManager.getInstance(c)
        assumeTrue(manager.isRequestPinAppWidgetSupported)
        val p=Preset(name="Switch trial",type="Custom",layers=listOf(CanvasLayer.create("Switch").copy(label="Fold test switch",y=.01f,height=.26f,showWhen="Expanded"),
            CanvasLayer.create("Checklist").copy(value="[ ] Repair trial",y=.29f,height=.29f,showWhen="Expanded"),
            CanvasLayer.create("Button").copy(value="Show test details",action="Toggle details",y=.60f,height=.36f)))
        val store=Store(c)
        val token=java.util.UUID.randomUUID().toString()
        val previous=GlassWidget.ids(c).toSet()
        store.setPending(p,token)
        val callbackIntent=Intent(c,WidgetActions::class.java).putExtra("action","pin").putExtra("preset",p.id).putExtra("token",token)
            .setData(android.net.Uri.parse("monoglass://pin/"+token))
        val callback=android.app.PendingIntent.getBroadcast(c,0,callbackIntent,android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_MUTABLE)
        val task=c.getSystemService(android.app.ActivityManager::class.java)?.appTasks?.find{it.taskInfo.taskId==c.taskId}
        val automation=instrumentation.uiAutomation
        fun find(node:android.view.accessibility.AccessibilityNodeInfo?,predicate:(String)->Boolean):android.view.accessibility.AccessibilityNodeInfo?{
            if(node==null)return null
            if(node.isVisibleToUser && ((node.isClickable && predicate(node.text?.toString().orEmpty())) || predicate(node.contentDescription?.toString().orEmpty())))return node
            for(i in 0 until node.childCount)find(node.getChild(i),predicate)?.let{return it}
            return null
        }
        fun tap(label:String,predicate:(String)->Boolean){
            val end=android.os.SystemClock.elapsedRealtime()+15000
            while(android.os.SystemClock.elapsedRealtime()<end){
                val node=find(automation.rootInActiveWindow,predicate)
                if(node!=null){
                    val rect=android.graphics.Rect()
                    node.getBoundsInScreen(rect)
                    if(!rect.isEmpty){shell("input tap "+rect.centerX()+" "+rect.centerY());return}
                }
                Thread.sleep(250)
            }
            error("Missing launcher control "+label+" foreground="+automation.rootInActiveWindow?.packageName+" bound="+GlassWidget.ids(c).count{it !in previous})
        }
        try{
            compose.runOnIdle{check(manager.requestPinAppWidget(android.content.ComponentName(c,GlassWidget::class.java),null,callback))}
            // Wait for the confirmation sheet to finish sliding up before reading tap coordinates.
            val addLabels=setOf("add automatically","add","add to home screen")
            val ready=android.os.SystemClock.elapsedRealtime()+15000
            while(find(automation.rootInActiveWindow){it.lowercase() in addLabels}==null &&
                android.os.SystemClock.elapsedRealtime()<ready)Thread.sleep(100)
            automation.waitForIdle(500,5000)
            tap("Add"){it.lowercase() in addLabels}
            val until=android.os.SystemClock.elapsedRealtime()+15000
            var applied=false
            while(android.os.SystemClock.elapsedRealtime()<until){
                val newId=GlassWidget.ids(c).firstOrNull{it !in previous}
                if(newId!=null && store.widget(newId)?.id==p.id)break
                val root=automation.rootInActiveWindow
                if(!applied&&root?.packageName==c.packageName){
                    val apply=find(root){it=="Apply changes"}
                    if(apply!=null){
                        apply.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                        applied=true
                    }
                }
                Thread.sleep(250)
            }
            val target=GlassWidget.ids(c).firstOrNull{it !in previous}
            check(target!=null && store.widget(target)?.id==p.id){"Pin binding absent. New ID="+target+" applied="+applied+" foreground="+automation.rootInActiveWindow?.packageName}
            // The pin callback can precede the launcher's dismissal animation.
            automation.waitForIdle(500,5000)
            val home=Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val launcher=c.packageManager.resolveActivity(home,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
            val action=android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME
            if(automation.rootInActiveWindow?.packageName!=launcher || launcher==null || automation.rootInActiveWindow?.packageName==c.packageName){
                automation.performGlobalAction(action)
            }
            Thread.sleep(700)
            if(automation.rootInActiveWindow?.packageName==c.packageName){
                shell("am start -W -a android.intent.action.MAIN -c android.intent.category.HOME")
                Thread.sleep(600)
            }
            fun switchVisible()=find(automation.rootInActiveWindow){it.contains("Show test details")}!=null
            val window=android.graphics.Rect()
            automation.rootInActiveWindow?.getBoundsInScreen(window)
            if(!switchVisible()&&!window.isEmpty && automation.rootInActiveWindow?.packageName!=c.packageName){
                val y=window.height()*3/4
                repeat(3){
                    if(!switchVisible()){
                        shell("input swipe "+window.width()*9/10+" "+y+" "+window.width()/10+" "+y+" 400")
                        Thread.sleep(700)
                    }
                }
            }
            tap("Details"){it.contains("Show test details")}
            tap("Switch"){it.contains("Fold test switch") && it.contains("Off")}
            val end=android.os.SystemClock.elapsedRealtime()+10000
            while(android.os.SystemClock.elapsedRealtime()<end){
                val newId=GlassWidget.ids(c).firstOrNull{it !in previous}
                if(newId!=null && store.widget(newId)?.layers?.firstOrNull()?.value=="On"){
                    tap("Checklist"){it=="Open, Repair trial"}
                    fun awaitRow(value:String){
                        val deadline=android.os.SystemClock.elapsedRealtime()+10000
                        while(android.os.SystemClock.elapsedRealtime()<deadline){
                            if(store.widget(newId)?.layers?.get(1)?.value==value)return
                            Thread.sleep(150)
                        }
                        error("Checklist value did not persist")
                    }
                    awaitRow("[x] Repair trial")
                    instrumentation.waitForIdleSync()
                    val saved=checkNotNull(store.widget(newId))
                    GlassWidget.preview(c,newId,saved.copy(opacity=15))
                    check(store.widget(newId)==saved)
                    check(WidgetHealth.repair(c,newId))
                    check(Store(c).widget(newId)?.layers?.first()?.value=="On")
                    tap("Repaired checklist"){it=="Completed, Repair trial"}
                    awaitRow("[ ] Repair trial")
                    return
                }
                Thread.sleep(200)
            }
            error("Launcher tap did not persist")
        }finally{
            if(store.pendingToken()==token)store.clearPending()
            task?.moveToFront()
            instrumentation.waitForIdleSync()
        }
    }

    @Test fun oldWeatherAndSpeechReachTheWidget(){
        val c=compose.activity
        val prefs=c.getSharedPreferences("weather",0)
        val key="12.3400,56.7800"
        fun store(age:Long)=prefs.edit().putString(key,org.json.JSONObject().put("updated",System.currentTimeMillis()-age)
            .put("celsius",21.05).put("condition","Cloudy").put("humidity","48%").toString()).commit()
        val weather=CanvasLayer.create("Weather").copy(option="Temperature",latitude="12.34",longitude="56.78",x=0f,y=0f,width=1f,height=1f,size=40)
        val p=Preset(type="Custom",name="Speech",layers=listOf(weather))
        fun speech()=CanvasArt.views(c,-556,p,240,160).apply(c,android.widget.FrameLayout(c))
            .findViewById<android.view.View>(R.id.custom_bitmap).contentDescription.toString()
        try{
            store(0)
            val fresh=CanvasArt.render(c,p,240,160,1f)
            compose.runOnIdle{check("Temperature" in speech() && "ago" !in speech())}
            store(5*3600000L+1000)
            check(!fresh.sameAs(CanvasArt.render(c,p,240,160,1f)))
            compose.runOnIdle{check(speech().endsWith("Weather from 5h ago"))}
        }finally{prefs.edit().remove(key).commit()}
    }

    @Test fun widgetPickerPreviewsInflate(){
        val c=compose.activity
        compose.runOnIdle{
            listOf(R.layout.preview_widget,R.layout.preview_quiet).forEach{layout->
                check(android.widget.RemoteViews(c.packageName,layout).apply(c,android.widget.FrameLayout(c)).width>=0)
            }
        }
        val providers=android.appwidget.AppWidgetManager.getInstance(c).installedProviders.filter{it.provider.packageName==c.packageName}
        check(providers.size==2 && providers.all{it.previewImage!=0})
    }

    @Test fun weatherLocationFieldsAndUnits(){
        val choice=Units.choice(compose.activity)
        try{
            navigate("Create")
            openClassic("Weather")
            waitForTag("weather_city")
            // The chips scroll sideways, so bring the page to the note below them first.
            compose.onNodeWithText("New weather widgets start",substring=true).performScrollTo()
            compose.onNodeWithTag("units_°C · km/h").performScrollTo().performClick().assertIsSelected()
            check(Units.current(compose.activity)==Units(false,false))
            compose.onNodeWithTag("weather_manual").performScrollTo().performClick()
            compose.onNodeWithText("Latitude").performScrollTo().assertIsDisplayed()
        }finally{Units.choose(compose.activity,choice)}
    }
}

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
            compose.onNodeWithTag("create_Clock",useUnmergedTree=true).performScrollTo().performClick()
            waitForTag("editor_compact")
            val name=compose.onNodeWithTag("preset_name")
            name.performScrollTo().performTextReplacement("Live fold test")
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
        compose.onNodeWithTag("settings_page",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Software update",useUnmergedTree=true).performScrollTo().assertIsDisplayed()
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
        compose.onNodeWithText("Make it yours").assertIsDisplayed()
    }

    @Test fun settingsOpensFromClockEditorAndSurvivesRecreation() {
        navigate("Create")
        compose.onNodeWithTag("create_Clock",useUnmergedTree=true).performScrollTo().performClick()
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
        compose.onNodeWithText("Make it yours").assertIsDisplayed()
    }

    @Test fun draftNameSurvivesActivityRecreation(){
        navigate("Create")
        compose.onNodeWithTag("create_Clock",useUnmergedTree=true).performScrollTo().performClick()
        val name=compose.onNodeWithTag("preset_name")
        name.performScrollTo().performTextReplacement("Fold test draft")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        compose.onNodeWithTag("basic_editor_page",useUnmergedTree=true).assertExists()
        name.performScrollTo().assert(hasText("Fold test draft"))
        compose.onNodeWithTag("nav_Settings",useUnmergedTree=true).assertIsDisplayed()
    }

    @Test fun normalLaunchStartsInGalleryAndOffersPinInsteadOfApply(){
        compose.onNodeWithTag("gallery_page",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("nav_Gallery",useUnmergedTree=true).assertIsSelected()
        navigate("Create")
        compose.onNodeWithTag("create_Clock",useUnmergedTree=true).performScrollTo().performClick()
        compose.onNodeWithText("Add to home screen").assertIsDisplayed()
        compose.onNodeWithText("Apply changes").assertDoesNotExist()
        navigate("Library")
        compose.onNodeWithText("Leave widget editor?").assertDoesNotExist()
    }

    @Test fun ordinaryLauncherResumeKeepsEditorOpen(){
        navigate("Create")
        compose.onNodeWithTag("create_Clock",useUnmergedTree=true).performScrollTo().performClick()
        val name=compose.onNodeWithTag("preset_name")
        name.performScrollTo().performTextReplacement("Launcher resume draft")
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

    @Test fun customEditorsShareNavigationAndSettings() {
        navigate("Gallery")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
        compose.onNodeWithTag("header_settings",useUnmergedTree=true).assertIsDisplayed().performTouchInput{click()}
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performScrollTo().performClick()
        compose.onNodeWithText("Advanced",substring=false).assertIsDisplayed().performClick()
        compose.onNodeWithTag("header_settings",useUnmergedTree=true).assertIsDisplayed().performTouchInput{click()}
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performScrollTo().performClick()
        compose.onNodeWithText("Advanced editor",substring=false).assertIsDisplayed()
        navigate("Library")
        compose.onNodeWithText("My widgets").assertIsDisplayed()
    }

    @Test fun favoritesAndAccentSurviveRecreation(){
        val star=compose.onNodeWithTag("favorite_Time / mono",useUnmergedTree=true)
        star.performScrollTo()
        val wasFavorite=star.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.ToggleableState] == androidx.compose.ui.state.ToggleableState.On
        if(!wasFavorite) star.performTouchInput{click()}
        compose.onNodeWithTag("category_Favorites").performScrollTo().performClick()
        fun verifyFavorites() {
            compose.waitForIdle()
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
        navigate("Settings")
        val previous=StudioPreferences(compose.activity).accent
        val next=if(previous=="Mint") "Ice" else "Mint"
        compose.onNodeWithTag("accent_"+next,useUnmergedTree=true).performScrollTo().assertIsDisplayed().performTouchInput { click() }
        fun verifyAccent() {
            waitForTag("settings_page")
            val saved=StudioPreferences(compose.activity).accent
            check(saved==next) { "Expected $next but read $saved from preferences" }
            compose.onNodeWithText("Accent · "+next,useUnmergedTree=true).performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("accent_"+next,useUnmergedTree=true).assertIsSelected()
        }
        verifyAccent()
        compose.activityRule.scenario.recreate()
        verifyAccent()
        compose.onNodeWithTag("accent_"+previous,useUnmergedTree=true).performScrollTo().assertIsDisplayed().performTouchInput { click() }
    }

    @Test fun clockHistoryCompareAndRecent(){
        navigate("Create")
        compose.onNodeWithTag("create_Clock",useUnmergedTree=true).performScrollTo().performClick()
        val field=compose.onNodeWithTag("preset_name")
        field.performScrollTo().performTextReplacement("Studio sample")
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
        compose.onNodeWithTag("create_Text",useUnmergedTree=true).performScrollTo().performClick()
        compose.onNodeWithText("Wide").performScrollTo().performClick()
        waitForTag("live_preview_Wide")
        compose.onNode(hasSetTextAction() and hasText("Title")).performScrollTo().performTextReplacement("Live test title")
        compose.onNodeWithTag("live_preview_Wide",useUnmergedTree=true)
            .assert(hasAnyDescendant(hasText("Live test title")))
    }

    @Test fun widgetHealthOpensAndRestores(){
        navigate("Settings")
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

    @Test fun trySwitchInFullscreenWithoutChangingDraft(){
        navigate("Create")
        compose.onNodeWithText("Start from scratch · Advanced canvas").performScrollTo().performClick()
        compose.onNodeWithText("+ Add element").performScrollTo().performClick()
        compose.onNodeWithText("Switch").performScrollTo().performClick()
        waitForTag("local_switch")
        compose.onNodeWithTag("local_switch").assertIsOff()
        compose.onNodeWithText("Preview").performClick()
        waitForTag("interactive_preview")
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
}

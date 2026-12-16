package com.l4rxi.monoglass

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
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
        compose.onNodeWithTag("nav_"+page,useUnmergedTree=true).assertIsDisplayed().performTouchInput{click()}
        val expected=when(page){"Gallery"->"gallery_page";"Library"->"library_page";"Create"->"create_page";else->"settings_page"}
        compose.waitUntil(timeoutMillis=8000){compose.onAllNodesWithTag(expected,useUnmergedTree=true).fetchSemanticsNodes().isNotEmpty()}
        compose.waitForIdle()
    }

    private fun assertSettings() {
        compose.onNodeWithTag("settings_page").assertIsDisplayed()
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
        compose.onNodeWithTag(if(compose.activity.resources.configuration.screenWidthDp>=600)"editor_split" else "editor_compact",useUnmergedTree=true).assertIsDisplayed()
        compose.onNodeWithTag("header_settings").assertIsDisplayed().performClick()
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
        compose.onNodeWithText("Preset name",useUnmergedTree=true).performScrollTo()
        val name=compose.onNode(hasSetTextAction() and hasText("Preset name"),useUnmergedTree=false)
        name.performTextReplacement("Fold test draft")
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        compose.onNodeWithText("Fold test draft",substring=false,useUnmergedTree=true).assertExists()
        compose.onNodeWithTag("nav_Settings",useUnmergedTree=true).assertIsDisplayed()
    }

    @Test fun customEditorsShareNavigationAndSettings() {
        navigate("Gallery")
        compose.onNodeWithTag("template_Time / mono",useUnmergedTree=true).performScrollTo().performClick()
        compose.onNodeWithTag("header_settings").assertIsDisplayed().performClick()
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performScrollTo().performClick()
        compose.onNodeWithText("Advanced",substring=false).assertIsDisplayed().performClick()
        compose.onNodeWithTag("header_settings").assertIsDisplayed().performClick()
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performClick()
        compose.onNodeWithText("Advanced editor",substring=false).assertIsDisplayed()
        navigate("Library")
        compose.onNodeWithText("My widgets").assertIsDisplayed()
    }
}

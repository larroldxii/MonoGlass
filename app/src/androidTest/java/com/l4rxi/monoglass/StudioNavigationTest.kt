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
        compose.onNodeWithTag("nav_"+page).assertIsDisplayed().performClick()
        compose.waitForIdle()
    }

    private fun assertSettings() {
        compose.onNodeWithTag("settings_page").assertIsDisplayed()
        compose.onNodeWithText("Software update").assertIsDisplayed()
        compose.onNodeWithTag("nav_Settings").assertIsDisplayed()
        compose.onNodeWithTag("nav_Explore").assertDoesNotExist()
        compose.onNodeWithTag("nav_Gallery").assertIsDisplayed()
    }

    @Test fun settingsOpensFromGalleryAndBottomNavigationRemainsVisible() {
        compose.onNodeWithTag("header_settings").assertIsDisplayed().performClick()
        assertSettings()
        navigate("Create")
        compose.onNodeWithText("Start with a widget").assertIsDisplayed()
        navigate("Library")
        compose.onNodeWithText("My widgets").assertIsDisplayed()
        navigate("Gallery")
        compose.onNodeWithText("Make it yours").assertIsDisplayed()
    }

    @Test fun settingsOpensFromClockEditorAndSurvivesRecreation() {
        navigate("Create")
        compose.onNodeWithText("Clock",substring=false).performScrollTo().performClick()
        compose.onNodeWithText("Customize clock").assertIsDisplayed()
        compose.onNodeWithTag("header_settings").assertIsDisplayed().performClick()
        assertSettings()
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
        assertSettings()
        compose.onNodeWithText("Return to widget editor").assertIsDisplayed().performClick()
        compose.onNodeWithText("Customize clock").assertIsDisplayed()
        compose.onNodeWithTag("nav_Settings").assertIsDisplayed()
        navigate("Settings")
        assertSettings()
        navigate("Gallery")
        compose.onNodeWithText("Make it yours").assertIsDisplayed()
    }

    @Test fun customEditorsShareNavigationAndSettings() {
        navigate("Gallery")
        compose.onNodeWithText("Time / mono",substring=false).performScrollTo().performClick()
        compose.onNodeWithTag("header_settings").assertIsDisplayed().performClick()
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performClick()
        compose.onNodeWithText("Advanced",substring=false).assertIsDisplayed().performClick()
        compose.onNodeWithTag("header_settings").assertIsDisplayed().performClick()
        assertSettings()
        compose.onNodeWithText("Return to widget editor").performClick()
        compose.onNodeWithText("Advanced editor",substring=false).assertIsDisplayed()
        navigate("Library")
        compose.onNodeWithText("My widgets").assertIsDisplayed()
    }
}

package com.techyshishy.rowguide2

import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.techyshishy.rowguide2.fixtures.Fixtures
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Specified behavior on screen that no acceptance case reaches. */
@RunWith(AndroidJUnit4::class)
class ScreenFeaturesTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null
    private lateinit var id: String

    @Before
    fun openSample() = runBlocking {
        requireEmulatorBuild()
        app.services.account.signOut()
        app.services.clearLocalData()
        id = app.services.projects.import(Fixtures.sampleRgp())
        app.services.settings.setLastOpenProject(id)
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tap(tag: String) {
        waitForTag(tag)
        compose.onNodeWithTag(tag).performClick()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForTag("step:0:0")
    }

    private fun size(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().size

    @Test
    fun firstAndLastAppearancesAreFlagged() {
        runBlocking { app.services.settings.update { it.copy(firstLastMarkers = true) } }
        launch()
        compose.onNodeWithTag("step:0:0").assertContentDescriptionContains("first appearance", substring = true)
    }

    @Test
    fun zoomEnlargesTheCurrentStep() {
        runBlocking { app.services.settings.update { it.copy(zoomCurrent = true) } }
        launch()
        assertTrue(size("step:0:0").width > size("step:0:1").width)
    }

    @Test
    fun separatingTheRowsKeepsTheSameBead() {
        launch()
        tap("next-step")
        tap("menu")
        tap("options")
        compose.onNodeWithTag("switch:Combine rows 1 & 2").performClick()
        compose.onNodeWithText("Close").performClick()
        // Strand step 2 is bead D: the last bead of stored row 1.
        waitForTag("step:0:3")
        compose.onNodeWithTag("step:0:3").assertIsSelected()
    }

    @Test
    fun thePatternPictureFillsItsSpace() {
        launch()
        tap("menu")
        tap("details")
        waitForTag("picture")
        val density = targetContext.resources.displayMetrics.density
        assertTrue("picture is ${size("picture")}", size("picture").height >= 300 * density)
    }

    @Test
    fun theColorTableShowsBeadsUsedOfEachColorsTotal() {
        launch()
        // Strand steps E then D; marks play no part.
        tap("next-step")
        tap("menu")
        tap("colors")
        waitForTag("color:D")
        compose.onNodeWithText("Used").assertExists()
        compose.onNodeWithTag("color:E").assertTextContains("1 of 1")
        compose.onNodeWithTag("color:D").assertTextContains("1 of 4")
        compose.onNodeWithTag("color:A").assertTextContains("0 of 3")
    }

    @Test
    fun aColorIsChosenFromTheCatalog() {
        launch()
        tap("menu")
        tap("colors")
        tap("color:H")
        tap("bead:DB0001")
        runBlocking {
            app.services.projects.observe(id).await { it?.pattern?.colors?.get("H") == "DB0001" }
            app.services.projects.observe(id).first()
        }
    }
}

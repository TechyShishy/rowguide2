package com.techyshishy.rowguide2

import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The color button on the following screen and the mark switch inside it. */
@RunWith(AndroidJUnit4::class)
class MarkSwitchTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null
    private lateinit var name: String

    @Before
    fun openSample() = runBlocking {
        requireEmulatorBuild()
        app.services.account.signOut()
        app.services.clearLocalData()
        val id = app.services.projects.import(Fixtures.sampleRgp())
        name = app.services.projects.observe(id).first()!!.name
        app.services.settings.setLastOpenProject(id)
        launch()
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitForTag("step:0:0")
    }

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tap(tag: String) {
        waitForTag(tag)
        compose.onNodeWithTag(tag).performClick()
        compose.waitForIdle()
    }

    private fun assertButton(color: String, on: Boolean) {
        waitForTag("mark-switch")
        compose.onNodeWithTag("mark-mode").assertTextContains(color, substring = true)
        val toggle = compose.onNodeWithTag("mark-switch")
        if (on) toggle.assertIsOn() else toggle.assertIsOff()
    }

    private fun assertFirstStep(text: String) = compose.waitUntil(10_000) {
        runCatching {
            compose.onNodeWithTag("step:0:0").assertContentDescriptionContains(text, substring = true)
        }.isSuccess
    }

    /** Switches marking on and moves the color on from rose to amber. */
    private fun markInAmber() {
        tap("mark-switch")
        tap("mark-mode")
        assertButton("amber", on = true)
    }

    @Test
    fun tappingTheButtonWhileOffDoesNothing() {
        assertButton("rose", on = false)
        tap("mark-mode")
        assertButton("rose", on = false)
    }

    @Test
    fun switchingOnUsesTheShownColorAndTappingCyclesThroughTheColors() {
        tap("mark-switch")
        assertButton("rose", on = true)
        tap("step:0:0")
        assertFirstStep("marked rose")
        for (color in listOf("amber", "yellow", "emerald", "sky", "violet", "rose")) {
            tap("mark-mode")
            assertButton(color, on = true)
        }
    }

    @Test
    fun switchingOffKeepsTheColor() {
        markInAmber()
        tap("mark-switch")
        assertButton("amber", on = false)
        tap("mark-switch")
        assertButton("amber", on = true)
        tap("step:0:0")
        assertFirstStep("marked amber")
    }

    @Test
    fun leavingForTheListSwitchesMarkingOffAndKeepsTheColor() {
        markInAmber()
        tap("back")
        tap("project:$name")
        assertButton("amber", on = false)
    }

    @Test
    fun visitingDetailsOrColorsKeepsMarkingOn() {
        markInAmber()
        for (screen in listOf("details", "colors")) {
            tap("menu")
            tap(screen)
            tap("back")
            assertButton("amber", on = true)
        }
        tap("menu")
        tap("details")
        compose.onNodeWithText("Follow").performClick()
        assertButton("amber", on = true)
    }

    @Test
    fun aRestartedAppStartsWithRoseAndMarkingOff() {
        markInAmber()
        scenario!!.close()
        launch()
        assertButton("rose", on = false)
    }
}

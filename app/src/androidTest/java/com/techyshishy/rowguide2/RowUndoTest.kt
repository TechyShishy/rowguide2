package com.techyshishy.rowguide2

import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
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

/** Previous row goes back to where next row left from, until something else moves. */
@RunWith(AndroidJUnit4::class)
class RowUndoTest {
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
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitFor("step:0:0")
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun waitFor(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tap(vararg tags: String) {
        for (tag in tags) {
            waitFor(tag)
            compose.onNodeWithTag(tag).performClick()
            compose.waitForIdle()
        }
    }

    private fun assertCurrent(tag: String) = compose.waitUntil(10_000) {
        runCatching { compose.onNodeWithTag(tag).assertIsSelected() }.isSuccess
    }

    @Test
    fun previousRowReturnsThroughEachNextRowEvenAfterMarking() {
        tap("forward-n")
        assertCurrent("step:0:2")
        tap("next-row", "next-row", "mark-switch", "mark-switch", "prev-row", "prev-row")
        assertCurrent("step:0:2")
    }

    @Test
    fun aStepOrLeavingTheProjectForgets() {
        tap("forward-n", "next-row", "next-step", "prev-row")
        assertCurrent("step:0:0")
        tap("forward-n", "next-row", "back", "project:$name", "prev-row")
        assertCurrent("step:0:0")
    }
}

package com.techyshishy.rowguide2

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.toSize
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The finished and progress pictures on the details page. */
@RunWith(AndroidJUnit4::class)
class DetailsProgressTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null
    private lateinit var id: String

    @Before
    fun importSample() {
        runBlocking {
            requireEmulatorBuild()
            app.services.account.signOut()
            app.services.clearLocalData()
            id = app.services.projects.import(Fixtures.sampleRgp())
            app.services.settings.setLastOpenProject(id)
        }
    }

    @After
    fun close() {
        scenario?.close()
        shell("wm density reset")
    }

    private fun openDetails(state: ProgressState) {
        runBlocking { app.services.projects.saveProgress(id, state) }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        tap("menu")
        tap("details")
        waitForTag("progress-picture")
    }

    private fun present(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) { present(tag) }

    private fun tap(tag: String) {
        waitForTag(tag)
        compose.onNodeWithTag(tag).performClick()
    }

    /** Where a picture is laid out, whether or not it is scrolled into view. */
    private fun bounds(tag: String) = compose.onNodeWithTag(tag).fetchSemanticsNode().let {
        Rect(it.positionInRoot, it.size.toSize())
    }

    /** How many pixels of a picture on screen are strongly colored. */
    private fun chromaticPixels(tag: String): Int {
        val bitmap = compose.onNodeWithTag(tag).captureToImage().asAndroidBitmap()
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels.count {
            val channels = listOf(it shr 16 and 255, it shr 8 and 255, it and 255)
            channels.max() - channels.min() > 100
        }
    }

    @Test
    fun theTwoPicturesSitSideBySideWithLabels() {
        openDetails(ProgressState(position = Position(2, 0)))
        compose.onNodeWithText("Finished").assertIsDisplayed()
        compose.onNodeWithText("Progress").assertIsDisplayed()
        val finished = bounds("picture")
        val progress = bounds("progress-picture")
        assertEquals(finished.top, progress.top, 1f)
        assertTrue("$finished $progress", progress.left >= finished.right)
    }

    @Test
    fun eachPictureOpensInTheViewer() {
        openDetails(ProgressState(position = Position(2, 0)))
        for ((tag, description) in listOf(
            "picture" to "Picture of the pattern",
            "progress-picture" to "Progress picture of the pattern",
        )) {
            tap(tag)
            waitForTag("viewer")
            compose.onNodeWithContentDescription(description).assertExists()
            tap("close-viewer")
            waitForTag(tag)
        }
    }

    @Test
    fun beadsAheadAreWashedOutUntilThePatternIsComplete() {
        openDetails(ProgressState(position = Position(0, 0)))
        val finished = chromaticPixels("picture")
        assertTrue("$finished", finished > 0)
        assertTrue("${chromaticPixels("progress-picture")} of $finished", chromaticPixels("progress-picture") < finished / 2)
        runBlocking { app.services.projects.saveProgress(id, ProgressState(position = Position(3, 1), complete = true)) }
        compose.waitUntil(10_000) { chromaticPixels("progress-picture") > finished * 0.9 }
    }

    @Test
    fun aNarrowScreenStacksThePictures() {
        shell("wm density 800")
        openDetails(ProgressState(position = Position(2, 0)))
        val finished = bounds("picture")
        val progress = bounds("progress-picture")
        assertTrue("$finished $progress", progress.top >= finished.bottom)
        assertEquals(finished.left, progress.left, 1f)
    }
}

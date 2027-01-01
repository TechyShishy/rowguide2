package com.techyshishy.rowguide2

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipe
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.ui.PictureBounds
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The full-screen view of the pattern picture. */
@RunWith(AndroidJUnit4::class)
class PictureViewerTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun openViewer() {
        runBlocking {
            requireEmulatorBuild()
            app.services.account.signOut()
            app.services.clearLocalData()
            app.services.settings.setLastOpenProject(app.services.projects.import(Fixtures.sampleRgp()))
        }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        tap("menu")
        tap("details")
        tap("picture")
        waitForTag("viewer")
    }

    @After
    fun close() {
        scenario?.close()
    }

    private fun present(tag: String) = compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) { present(tag) }

    private fun tap(tag: String) {
        waitForTag(tag)
        compose.onNodeWithTag(tag).performClick()
    }

    private fun touch(gesture: TouchInjectionScope.() -> Unit) {
        compose.onNodeWithTag("viewer").performTouchInput(gesture)
        compose.waitForIdle()
    }

    private fun picture(): Rect = compose.onNodeWithTag("viewer").fetchSemanticsNode().config[PictureBounds]

    private fun viewWidth() = compose.onNodeWithTag("viewer").fetchSemanticsNode().size.width.toFloat()

    private fun viewHeight() = compose.onNodeWithTag("viewer").fetchSemanticsNode().size.height.toFloat()

    private fun spread(from: Float, to: Float) = touch {
        val reach = minOf(width, height) / 2f
        pinch(
            center - Offset(reach * from, 0f),
            center - Offset(reach * to, 0f),
            center + Offset(reach * from, 0f),
            center + Offset(reach * to, 0f),
        )
    }

    private fun zoomIn() = spread(0.1f, 0.9f)

    private fun drag(x: Float, y: Float) = touch {
        val travel = Offset(width * 0.4f * x, height * 0.4f * y)
        swipe(center - travel, center + travel)
    }

    private fun assertFitted(bounds: Rect) {
        assertTrue("$bounds", bounds.left >= -1 && bounds.top >= -1)
        assertTrue("$bounds", bounds.right <= viewWidth() + 1 && bounds.bottom <= viewHeight() + 1)
        assertTrue("$bounds touches neither pair of edges", bounds.left <= 1 || bounds.top <= 1)
        assertEquals(viewWidth() / 2, bounds.center.x, 1f)
        assertEquals(viewHeight() / 2, bounds.center.y, 1f)
    }

    @Test
    fun opensFittedToTheScreen() {
        assertFitted(picture())
        var window = 0
        scenario!!.onActivity { window = it.window.decorView.width }
        assertEquals(window.toFloat(), viewWidth(), 1f)
        compose.onNodeWithTag("close-viewer").assertHasClickAction().assertContentDescriptionEquals("Close")
    }

    @Test
    fun tappingDoesNotDismiss() {
        touch { click(center) }
        touch { click(bottomLeft + Offset(4f, -4f)) }
        compose.mainClock.advanceTimeBy(1_000)
        compose.onNodeWithTag("viewer").assertExists()
        assertFitted(picture())
    }

    @Test
    fun theCloseButtonReturnsToDetails() {
        tap("close-viewer")
        waitForTag("picture")
        assertTrue(!present("viewer"))
    }

    @Test
    fun backReturnsToDetails() {
        scenario!!.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        waitForTag("picture")
        assertTrue(!present("viewer"))
    }

    @Test
    fun pinchZoomsBetweenFitAndALimit() {
        val fitted = picture()
        zoomIn()
        assertTrue("${picture()}", picture().width > fitted.width * 2)
        repeat(4) { zoomIn() }
        val limit = picture()
        zoomIn()
        assertEquals(limit.width, picture().width, 1f)
        // The sample is four beads wide: eight columns of beads.
        val density = targetContext.resources.displayMetrics.density
        assertTrue("bead is ${limit.width / 8}px", limit.width / 8 >= 48 * density)
        repeat(6) { spread(0.9f, 0.1f) }
        assertFitted(picture())
    }

    @Test
    fun draggingStopsAtThePicturesEdges() {
        drag(1f, 1f)
        assertFitted(picture())
        zoomIn()
        repeat(6) { drag(1f, 1f) }
        assertEquals(0f, picture().left, 1f)
        assertEquals(0f, picture().top, 1f)
        repeat(12) { drag(-1f, -1f) }
        assertEquals(viewWidth(), picture().right, 1f)
        assertEquals(viewHeight(), picture().bottom, 1f)
    }

    @Test
    fun doubleTapReturnsToFit() {
        val fitted = picture()
        zoomIn()
        drag(1f, 1f)
        touch { doubleClick(center) }
        compose.waitUntil(5_000) { picture() == fitted }
    }
}

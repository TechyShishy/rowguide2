package com.techyshishy.rowguide2

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.techyshishy.rowguide2.fixtures.Fixtures
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Steps are pills: round enough at the ends that the corners of their bounds are empty. */
@RunWith(AndroidJUnit4::class)
class StepShapeTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun openSample() = runBlocking {
        requireEmulatorBuild()
        app.services.account.signOut()
        app.services.clearLocalData()
        app.services.settings.setLastOpenProject(app.services.projects.import(Fixtures.sampleRgp()))
    }

    @After
    fun close() {
        scenario?.close()
        runBlocking { app.services.settings.update { it.copy(zoomCurrent = false) } }
    }

    private fun assertPill() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("step:0:0")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        // The current step is filled and heavily outlined, so its shape shows against the page.
        val image: Bitmap = compose.onNodeWithTag("step:0:0").captureToImage().asAndroidBitmap()
        val dp = targetContext.resources.displayMetrics.density
        val outline = image.getPixel((2 * dp).toInt(), image.height / 2)
        val fill = image.getPixel(image.width / 2, (8 * dp).toInt())
        val inset = (6 * dp).toInt()
        for (x in listOf(inset, image.width - 1 - inset)) {
            for (y in listOf(inset, image.height - 1 - inset)) {
                val corner = image.getPixel(x, y)
                assertNotEquals("corner $x,$y is outline", outline, corner)
                assertNotEquals("corner $x,$y is fill", fill, corner)
            }
        }
    }

    @Test
    fun theCurrentStepIsAPill() = assertPill()

    @Test
    fun anEnlargedStepIsAPill() {
        runBlocking { app.services.settings.update { it.copy(zoomCurrent = true) } }
        assertPill()
    }
}

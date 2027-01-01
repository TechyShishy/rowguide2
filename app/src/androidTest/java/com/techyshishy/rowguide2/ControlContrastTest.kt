package com.techyshishy.rowguide2

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.core.graphics.ColorUtils
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.techyshishy.rowguide2.fixtures.Fixtures
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The control bar's buttons stand out from the bar, and their icons from the buttons. */
@RunWith(AndroidJUnit4::class)
class ControlContrastTest {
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
        shell("cmd uimode night no")
    }

    private fun assertContrast(night: Boolean) {
        shell("cmd uimode night ${if (night) "yes" else "no"}")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("next-step")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        val dp = targetContext.resources.displayMetrics.density
        for (tag in listOf("prev-row", "back-n", "prev-step", "next-step", "forward-n", "next-row")) {
            val image: Bitmap = compose.onNodeWithTag(tag).captureToImage().asAndroidBitmap()
            // The corners of a pill-shaped button show the bar behind it.
            val bar = image.getPixel(1, 1)
            val fill = image.getPixel(image.width / 2, (6 * dp).toInt())
            val boundary = ColorUtils.calculateContrast(fill, bar)
            assertTrue("$tag against the bar: $boundary", boundary >= 3.0)
            var ink = 1.0
            for (x in image.width / 4 until image.width * 3 / 4) {
                for (y in image.height / 4 until image.height * 3 / 4) {
                    ink = maxOf(ink, ColorUtils.calculateContrast(image.getPixel(x, y), fill))
                }
            }
            assertTrue("$tag icon against the button: $ink", ink >= 4.5)
        }
    }

    @Test
    fun inLightMode() = assertContrast(night = false)

    @Test
    fun inDarkMode() = assertContrast(night = true)
}

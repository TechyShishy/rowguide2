package com.techyshishy.rowguide2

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
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The page behind the steps is a shade off the pills: darker in light mode, lighter in dark. */
@RunWith(AndroidJUnit4::class)
class BackgroundShadeTest {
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

    private fun assertShades(night: Boolean, page: Int, pill: Int) {
        shell("cmd uimode night ${if (night) "yes" else "no"}")
        scenario = ActivityScenario.launch(MainActivity::class.java)
        compose.waitUntil(10_000) {
            compose.onAllNodes(hasTestTag("step:0:1")).fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitForIdle()
        val step = compose.onNodeWithTag("step:0:1")
        val rows = compose.onNodeWithTag("rows")
        val dp = targetContext.resources.displayMetrics.density
        val beside = step.fetchSemanticsNode().boundsInRoot.center.y - rows.fetchSemanticsNode().boundsInRoot.top
        val behind = rows.captureToImage().asAndroidBitmap()
        assertEquals("page", hex(page), hex(behind.getPixel(behind.width - (20 * dp).toInt(), beside.toInt())))
        val chip = step.captureToImage().asAndroidBitmap()
        assertEquals("pill", hex(pill), hex(chip.getPixel(chip.width / 2, (6 * dp).toInt())))
    }

    private fun hex(argb: Int) = "#%06X".format(argb and 0xFFFFFF)

    @Test
    fun inLightMode() = assertShades(night = false, page = 0xF3EDF7, pill = 0xFEF7FF)

    @Test
    fun inDarkMode() = assertShades(night = true, page = 0x211F26, pill = 0x141218)
}

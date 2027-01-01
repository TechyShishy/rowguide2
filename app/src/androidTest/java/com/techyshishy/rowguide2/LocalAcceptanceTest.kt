package com.techyshishy.rowguide2

import android.provider.MediaStore
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.techyshishy.rowguide2.core.Rgp
import com.techyshishy.rowguide2.core.Side
import com.techyshishy.rowguide2.data.ProjectOptions
import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Cases driven through the real screens of the signed-out app. */
@RunWith(AndroidJUnit4::class)
class LocalAcceptanceTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun wipe() = runBlocking {
        requireEmulatorBuild()
        app.services.account.signOut()
        app.services.clearLocalData()
    }

    @After
    fun tearDown() {
        scenario?.close()
        shell("svc wifi enable")
        shell("svc data enable")
    }

    private fun launch() {
        scenario = ActivityScenario.launch(MainActivity::class.java)
    }

    private fun waitForTag(tag: String) = compose.waitUntil(10_000) {
        compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty()
    }

    private fun tap(tag: String) {
        waitForTag(tag)
        compose.onNodeWithTag(tag).performClick()
    }

    private fun importThroughUi(bytes: ByteArray) {
        waitForTag("import")
        stubFilePicker(bytes) {
            compose.onNodeWithTag("import").performClick()
            compose.waitForIdle()
        }
    }

    private fun projects() = runBlocking { app.services.projects.projects().first() }

    private fun downloads(name: String): List<ByteArray> {
        val resolver = targetContext.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val found = mutableListOf<ByteArray>()
        resolver.query(
            collection,
            arrayOf(MediaStore.Downloads._ID),
            "${MediaStore.Downloads.DISPLAY_NAME} = ?",
            arrayOf(name),
            null,
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val uri = android.content.ContentUris.withAppendedId(collection, cursor.getLong(0))
                found += resolver.openInputStream(uri)!!.use { it.readBytes() }
            }
        }
        return found
    }

    @Test
    fun case04_importingTwiceGivesTwoProjects() {
        launch()
        importThroughUi(Fixtures.unversionedRgp)
        // The back button of the loading placeholder is replaced once the project is read.
        waitForTag("next-step")
        tap("back")
        importThroughUi(Fixtures.unversionedRgp)
        compose.waitUntil(10_000) { projects().size == 2 }
    }

    @Test
    fun case05_badFilesAreRefusedAndTheScreenStaysUsable() {
        launch()
        for (bytes in listOf(Fixtures.pdf, Fixtures.truncatedGzip, Fixtures.gzipNoRows)) {
            importThroughUi(bytes)
            waitForTag("message")
            if (bytes === Fixtures.pdf) compose.onNodeWithText("Bead Manager", substring = true).assertIsDisplayed()
            tap("dismiss-message")
            assertEquals(0, projects().size)
        }
        importThroughUi(Fixtures.sampleRgp())
        waitForTag("next-step")
    }

    @Test
    fun case06_exportWritesToDownloadsAndReimportsIdentically() {
        val name = uniqueName("Export")
        val id = runBlocking { app.services.projects.import(Fixtures.sampleRgp("$name?")) }
        val state = ProgressState(Position(2, 1), marks = Marks(mapOf("3" to mapOf("2" to 4)), mapOf("3" to 6)), combine = false)
        runBlocking {
            app.services.projects.saveProgress(id, state)
            app.services.settings.setLastOpenProject(id)
        }
        launch()
        tap("menu")
        tap("export")
        compose.waitUntil(10_000) { downloads("${name}_.rgp").size == 1 }

        val exported = Rgp.decode(downloads("${name}_.rgp").single())
        assertEquals(Fixtures.sampleRows, exported.pattern.rows)
        assertEquals(Fixtures.sampleColors, exported.pattern.colors)
        assertEquals(state.position, exported.position)
        assertEquals(state.marks, exported.marks)
    }

    @Test
    fun case09_everythingSurvivesReopeningTheStore() {
        val name = uniqueName("keep")
        var first = Instance(name)
        val state = ProgressState(Position(2, 1), marks = Marks(mapOf("3" to mapOf("2" to 4))), combine = false)
        val id = runBlocking {
            val id = first.services.projects.import(Fixtures.sampleRgp())
            first.services.projects.saveProgress(id, state)
            first.services.settings.update { it.copy(jumpSize = 7, scrollOffset = -2, zoomCurrent = true) }
            first.services.settings.saveOptions(id, ProjectOptions(designators = true, startSide = Side.R))
            first.services.settings.setLastOpenProject(id)
            id
        }
        first = first.reopen(online = true)
        runBlocking {
            assertEquals(state, first.services.projects.progress(id).first())
            assertEquals(7, first.services.settings.settings.first().jumpSize)
            assertEquals(Side.R, first.services.settings.options(id).first().startSide)
            assertEquals(id, first.services.settings.lastOpenProject().first())
        }
        first.close()
    }

    @Test
    fun case12_worksSignedOutWithNoNetwork() {
        shell("svc wifi disable")
        shell("svc data disable")
        launch()
        val name = uniqueName("Offline")
        importThroughUi(Fixtures.sampleRgp(name))
        tap("next-step")
        compose.onNodeWithTag("step:0:1").assertIsSelected()
        tap("menu")
        tap("export")
        compose.waitUntil(10_000) { downloads("$name.rgp").size == 1 }
        tap("menu")
        tap("delete")
        tap("confirm")
        compose.waitUntil(10_000) { projects().isEmpty() }
    }

    @Test
    fun case17_screenStaysAwakeOnlyWhileFollowing() {
        runBlocking { app.services.projects.import(Fixtures.sampleRgp("Awake")) }
        launch()
        fun keptOn(): Boolean {
            var on = false
            compose.waitForIdle()
            scenario!!.onActivity { activity -> on = activity.window.decorView.hasKeepScreenOn() }
            return on
        }
        waitForTag("project:Awake")
        assertTrue("list screen", !keptOn())
        tap("project:Awake")
        waitForTag("next-step")
        assertTrue("following screen", keptOn())
        assertControlsLabelled()
        tap("back")
        waitForTag("project:Awake")
        assertTrue("back on the list", !keptOn())
        assertControlsLabelled()
        tap("settings")
        waitForTag("jump-value")
        assertControlsLabelled()
    }

    private fun android.view.View.hasKeepScreenOn(): Boolean =
        keepScreenOn || (this is android.view.ViewGroup && (0 until childCount).any { getChildAt(it).hasKeepScreenOn() })

    private fun assertControlsLabelled() {
        val unlabelled = compose.onAllNodes(SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.OnClick))
            .fetchSemanticsNodes()
            .filter { node ->
                val config = node.config
                val description = config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.ContentDescription) { null }
                val text = config.getOrElseNullable(androidx.compose.ui.semantics.SemanticsProperties.Text) { null }
                description.isNullOrEmpty() && text.isNullOrEmpty()
            }
        assertArrayEquals(emptyArray<Any>(), unlabelled.map { it.config.toString() }.toTypedArray())
    }
}

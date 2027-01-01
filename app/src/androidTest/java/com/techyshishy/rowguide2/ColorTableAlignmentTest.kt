package com.techyshishy.rowguide2

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.techyshishy.rowguide2.fixtures.Fixtures
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Headings and values on the Colors page are centered in their columns. */
@RunWith(AndroidJUnit4::class)
class ColorTableAlignmentTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun openColors() = runBlocking {
        requireEmulatorBuild()
        app.services.account.signOut()
        app.services.clearLocalData()
        // Signed in, so the "Beads needed" table shows too.
        app.services.account.signInWithGoogleIdToken(fakeIdToken(uniqueName("align")))
        val rows = Fixtures.rowsJson(listOf(Fixtures.row(1, "3A 2B"), Fixtures.row(2, "2B 3A")))
        val file = Fixtures.gzip(
            """{"version":2,"name":"Two","rows":$rows,"colorMapping":{"A":"DB0001","B":"DB0002"}}""",
        )
        app.services.settings.setLastOpenProject(app.services.projects.import(file))
        scenario = ActivityScenario.launch(MainActivity::class.java)
        for (tag in listOf("menu", "colors")) {
            waitFor(hasTestTag(tag))
            compose.onNodeWithTag(tag).performClick()
        }
        waitFor(hasTestTag("need:DB0001"))
    }

    @After
    fun close() {
        scenario?.close()
        runBlocking { app.services.account.signOut() }
    }

    private fun waitFor(matcher: SemanticsMatcher) = compose.waitUntil(20_000) {
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    }

    private fun nodes(matcher: SemanticsMatcher): List<SemanticsNode> =
        compose.onAllNodes(matcher, useUnmergedTree = true).fetchSemanticsNodes()

    private val isText = SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult)

    /** The horizontal middle of the drawn characters, not of the box holding them. */
    private fun ink(node: SemanticsNode): Float {
        val results = mutableListOf<TextLayoutResult>()
        node.config[SemanticsActions.GetTextLayoutResult].action!!.invoke(results)
        val layout = results.single()
        return node.boundsInRoot.left + (layout.getLineLeft(0) + layout.getLineRight(0)) / 2
    }

    private fun assertSameMiddle(what: String, heading: Float, value: Float) {
        val slack = 2 * targetContext.resources.displayMetrics.density
        assertTrue("$what: heading at $heading, value at $value", abs(heading - value) <= slack)
    }

    private fun heading(text: String, inNeeds: Boolean = false): SemanticsNode {
        // Exact text, with or without the sort arrow: "Color" is also part of the page title.
        val named = hasText(text) or hasText("$text ▼")
        val found = nodes(isText and named and !hasAnyAncestor(hasTestTag("color:A")))
        val needs = nodes(isText and named and hasAnyAncestor(hasTestTag("needs")))
        return if (inNeeds) needs.first() else found.first { node -> needs.none { it.id == node.id } }
    }

    @Test
    fun colorTableColumnsAreCentered() {
        val cells = nodes(isText and hasAnyAncestor(hasTestTag("color:A"))).sortedBy { it.boundsInRoot.left }
        listOf("Color", "First", "Last", "Used").forEachIndexed { column, title ->
            assertSameMiddle(title, ink(heading(title)), ink(cells[column]))
        }
        // The swatch, code and Info button are one group.
        val swatch = nodes(hasTestTag("swatch:A")).single().boundsInRoot
        val info = nodes(hasClickAction() and hasAnyAncestor(hasTestTag("color:A"))).single().boundsInRoot
        assertSameMiddle("Code", ink(heading("Code")), (swatch.left + info.right) / 2)
    }

    @Test
    fun neededTableColumnsAreCentered() {
        val cells = nodes(isText and hasAnyAncestor(hasTestTag("need:DB0001"))).sortedBy { it.boundsInRoot.left }
        listOf("Code", "Need", "Have", "Short").forEachIndexed { column, title ->
            assertSameMiddle(title, ink(heading(title, inNeeds = true)), ink(cells[column]))
        }
    }
}

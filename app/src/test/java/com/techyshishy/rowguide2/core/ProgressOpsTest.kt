package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressOpsTest {
    private val rows = Fixtures.sampleRows
    private val combined = PatternView(rows, combine = true)

    @Test
    fun togglingCombineKeepsTheBeadAndEachViewsMarks() {
        // Row 2 step G is strand bead 4, the fifth combined step.
        val separate = ProgressState(Position(1, 2), combine = false)
        val together = toggleCombine(rows, separate)
        assertEquals(Position(0, 4), together.position)
        assertTrue(together.combine)

        val marked = together.toggleStepMark(combined, 0, 5, 2).toggleRowMark(combined, 0, 3)
        assertEquals(2, marked.stepMark(combined, 0, 5))
        assertEquals(3, marked.rowMark(combined, 0))
        assertEquals(Marks(), marked.marks)

        val apart = toggleCombine(rows, marked)
        assertEquals(Position(1, 2), apart.position)
        val plain = PatternView(rows, combine = false)
        assertEquals(0, apart.rowMark(plain, 0))
        assertEquals(3, toggleCombine(rows, apart).rowMark(combined, 0))
    }

    @Test
    fun laterRowsShareMarksBetweenViews() {
        val marked = ProgressState().toggleStepMark(combined, 2, 1, 4)
        assertEquals(4, marked.stepMark(PatternView(rows, false), 2, 1))
    }

    @Test
    fun importedStateIsConvertedToTheCombinedView() {
        val state = importedState(rows, Position(1, 2), Marks())
        assertEquals(Position(0, 4), state.position)
        assertTrue(state.combine)
        assertEquals(Position(1, 2), separatePosition(rows, state))
    }

    @Test
    fun anUnstartedPatternImportsAtTheStartOfTheStrand() {
        assertEquals(Position(0, 0), importedState(rows, Position(0, 0), Marks()).position)
    }

    @Test
    fun switchingViewsBeforeStartingStaysAtTheStart() {
        val apart = toggleCombine(rows, ProgressState())
        assertEquals(Position(0, 0), apart.position)
        assertEquals(Position(0, 0), toggleCombine(rows, apart).position)
    }

    @Test
    fun rowsThatCannotCombineImportUnchanged() {
        val uneven = listOf(Fixtures.row(1, "2A"), Fixtures.row(2, "5B"))
        assertEquals(Position(1, 0), importedState(uneven, Position(1, 0), Marks()).position)
    }

    @Test
    fun followingTheCombinedView() {
        val follower = Follower(combined)
        assertEquals(Cursor(Position(2, 0)), follower.next(Cursor(Position(0, 7))))
        assertEquals(Cursor(Position(0, 7)), follower.previous(Cursor(Position(2, 0))))
        assertEquals(1, follower.counts(Cursor(Position(2, 0))).let { it.rowsDone - 1 })
        assertEquals(4, follower.counts(Cursor(Position(2, 0))).rowsTotal)
    }

    @Test
    fun firstAndLastAppearanceOfEachColor() {
        val view = PatternView(listOf(Fixtures.row(1, "A B"), Fixtures.row(2, "B A"), Fixtures.row(3, "B")), true)
        // Strand: B B A A.
        val stats = colorStats(view).associateBy { it.key }
        assertEquals(StepRef(0, 1), stats.getValue("A").first)
        assertEquals(StepRef(0, 1), stats.getValue("A").last)
        assertEquals(StepRef(0, 0), stats.getValue("B").first)
        assertEquals(StepRef(2, 0), stats.getValue("B").last)
        assertEquals(3, stats.getValue("B").beads)
    }

    @Test
    fun beadsUsedRunThroughTheCurrentStep() {
        // Strand: E D F C G B H A, then 2A 2B, then C 3D.
        assertEquals(mapOf("E" to 1), usedBeads(combined, Cursor(Position(0, 0))))
        assertEquals(
            mapOf("A" to 3, "B" to 1, "C" to 1, "D" to 1, "E" to 1, "F" to 1, "G" to 1, "H" to 1),
            usedBeads(combined, Cursor(Position(2, 0))),
        )
    }

    @Test
    fun beadsUsedFollowTheSeparateRows() {
        assertEquals(
            mapOf("A" to 1, "B" to 1, "C" to 1, "D" to 1, "E" to 1, "F" to 1),
            usedBeads(PatternView(rows, combine = false), Cursor(Position(1, 1))),
        )
    }

    @Test
    fun aCompletePatternHasUsedEveryBead() {
        assertEquals(
            colorStats(combined).associate { it.key to it.beads },
            usedBeads(combined, Cursor(Position(3, 1), complete = true)),
        )
    }

    @Test
    fun projectNames() {
        assertTrue(isValidName("Rose / 2?"))
        assertTrue(isValidName("x".repeat(255)))
        assertFalse(isValidName("   "))
        assertFalse(isValidName("x".repeat(256)))
        assertFalse(isValidName("a\nb"))
    }
}

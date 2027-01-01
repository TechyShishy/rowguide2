package com.techyshishy.rowguide2.acceptance

import com.techyshishy.rowguide2.core.Cursor
import com.techyshishy.rowguide2.core.Follower
import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.core.toggleRow
import com.techyshishy.rowguide2.core.toggleStep
import com.techyshishy.rowguide2.fixtures.Fixtures.row
import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Position
import org.junit.Assert.assertEquals
import org.junit.Test

class FollowingAcceptanceTest {
    private val follower = Follower(
        PatternView(listOf(row(1, "2A 2B"), row(2, "C 3D"), row(3, "E F 2G")), combine = false),
    )

    private fun at(row: Int, step: Int) = Cursor(Position(row, step))

    @Test
    fun case07_steppingCrossesRowsAndStopsAtBothEnds() {
        assertEquals(at(1, 0), follower.next(at(0, 1)))
        assertEquals(at(0, 1), follower.previous(at(1, 0)))
        assertEquals(at(0, 0), follower.previous(at(0, 0)))

        val done = follower.next(at(2, 2))
        assertEquals(Cursor(Position(2, 2), complete = true), done)
        assertEquals(done, follower.next(done))
        assertEquals(100, follower.counts(done).percent)
        assertEquals(at(2, 2), follower.previous(done))
    }

    @Test
    fun case08_jumpsStopAtRowEndsAndRowMovesLandOnTheFirstStep() {
        assertEquals(at(2, 2), follower.forward(at(2, 0), 3))
        assertEquals(at(2, 2), follower.forward(at(2, 1), 25))
        assertEquals(at(2, 0), follower.back(at(2, 1), 3))
        assertEquals(at(2, 0), follower.nextRow(at(1, 1)))
        assertEquals(at(0, 0), follower.previousRow(at(1, 1)))
    }

    @Test
    fun case08_countsAndProgress() {
        val counts = follower.counts(at(1, 0))
        assertEquals(1, counts.runningBeads)
        assertEquals(4, counts.rowBeads)
        assertEquals(1, counts.rowsDone)
        assertEquals(3, counts.rowsTotal)
        // 5 of 12 beads through the current step.
        assertEquals(41, counts.percent)
    }

    @Test
    fun case10_markingTogglesAndRecolorsWithoutMoving() {
        val rose = Marks().toggleStep(2, 1, 1).toggleRow(2, 1)
        assertEquals(mapOf("2" to mapOf("1" to 1)), rose.steps)
        assertEquals(mapOf("2" to 1), rose.rows)

        val amber = rose.toggleStep(2, 1, 2).toggleRow(2, 2)
        assertEquals(mapOf("2" to mapOf("1" to 2)), amber.steps)
        assertEquals(mapOf("2" to 2), amber.rows)

        assertEquals(Marks(), amber.toggleStep(2, 1, 2).toggleRow(2, 2))
    }
}

package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.fixtures.Fixtures.row
import com.techyshishy.rowguide2.model.Position
import org.junit.Assert.assertEquals
import org.junit.Test

class FollowerTest {
    /** Rows of ten steps, then one of two. */
    private val follower = Follower(
        PatternView(listOf(row(1, "A B A B A B A B A B"), row(2, "C D C D C D C D C D"), row(3, "E F")), combine = false),
    )

    private fun at(row: Int, step: Int) = Cursor(Position(row, step))

    /** 1-based step numbers visited by pressing [move] from [start] [presses] times. */
    private fun visited(start: Cursor, presses: Int, move: (Cursor) -> Cursor): List<Int> =
        generateSequence(start, move).take(presses + 1).map { it.position.step + 1 }.toList()

    @Test
    fun forwardCountsTheFirstStepAsOneOfThem() =
        assertEquals(listOf(1, 3, 6, 9), visited(at(1, 0), 3) { follower.forward(it, 3) })

    @Test
    fun backRetracesForward() =
        assertEquals(listOf(9, 6, 3, 1), visited(at(1, 8), 3) { follower.back(it, 3) })

    @Test
    fun forwardByOneStillLeavesTheFirstStep() =
        assertEquals(listOf(1, 2, 3), visited(at(0, 0), 2) { follower.forward(it, 1) })

    @Test
    fun forwardStopsAtTheLastStepOfTheRow() {
        assertEquals(at(2, 1), follower.forward(at(2, 0), 3))
        assertEquals(at(0, 9), follower.forward(at(0, 0), 25))
    }
}

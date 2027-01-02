package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.fixtures.Fixtures.row
import com.techyshishy.rowguide2.model.Position
import org.junit.Assert.assertEquals
import org.junit.Test

class RowMemoryTest {
    private val rows = listOf(row(1, "A B C"), row(2, "A B C"), row(3, "A B C"), row(4, "A B C"))
    private val follower = Follower(PatternView(rows, combine = false))
    private var cursor = at(1, 2)
    private var memory = RowMemory()

    private fun at(row: Int, step: Int) = Cursor(Position(row, step))

    private fun next() = memory.next(follower, cursor).let { (to, kept) -> cursor = to; memory = kept }

    private fun previous() = memory.previous(follower, cursor).let { (to, kept) -> cursor = to; memory = kept }

    @Test
    fun previousRowUndoesNextRow() {
        next()
        assertEquals(at(2, 0), cursor)
        previous()
        assertEquals(at(1, 2), cursor)
    }

    @Test
    fun severalUndoInTurnAndThenRowsMoveAsUsual() {
        next()
        next()
        previous()
        assertEquals(at(2, 0), cursor)
        previous()
        assertEquals(at(1, 2), cursor)
        previous()
        assertEquals(at(0, 0), cursor)
    }

    @Test
    fun aMoveFromElsewhereForgets() {
        next()
        cursor = at(2, 1)
        previous()
        assertEquals(at(1, 0), cursor)
    }

    @Test
    fun switchingViewsForgets() {
        next()
        val combined = Follower(PatternView(rows, combine = true))
        assertEquals(Cursor(Position(0, 0)), memory.previous(combined, cursor).first)
    }

    @Test
    fun aNextRowThatDoesNotMoveRemembersNothingNew() {
        cursor = at(2, 2)
        next()
        next()
        assertEquals(at(3, 0), cursor)
        previous()
        assertEquals(at(2, 2), cursor)
    }
}

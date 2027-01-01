package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.fixtures.Fixtures.beads
import com.techyshishy.rowguide2.fixtures.Fixtures.row
import com.techyshishy.rowguide2.model.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternViewTest {
    @Test
    fun laterRowsKeepTheirPositionIndexAndNumber() {
        val view = PatternView(Fixtures.sampleRows, combine = true)
        assertEquals(listOf(0, 2, 3), view.rows.map { it.index })
        assertEquals(listOf("Rows 1 & 2", "Row 3", "Row 4"), view.rows.map { it.label })
    }

    @Test
    fun combinableRowsShownSeparatelyByChoiceArePlainRows() {
        val view = PatternView(Fixtures.sampleRows, combine = false)
        assertTrue(view.canCombine)
        assertEquals(listOf("Row 1", "Row 2", "Row 3", "Row 4"), view.rows.map { it.label })
    }

    @Test
    fun lengthsDifferingByOneCombineEitherWayRound() {
        assertEquals("C A D B", beads(PatternView(listOf(row(1, "B A"), row(2, "C D")), true).rows[0].steps))
        assertEquals("C B D A E", beads(PatternView(listOf(row(1, "A B"), row(2, "C D E")), true).rows[0].steps))
        assertEquals("D C E B A", beads(PatternView(listOf(row(1, "A B C"), row(2, "D E")), true).rows[0].steps))
    }

    @Test
    fun aPositionOutsideTheRowsIsPulledInside() {
        val view = PatternView(Fixtures.sampleRows, combine = true)
        assertEquals(Position(0, 7), view.clamp(Position(1, 99)))
        assertEquals(Position(3, 1), view.clamp(Position(9, 99)))
    }
}

package com.techyshishy.rowguide2.acceptance

import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.fixtures.Fixtures.beads
import com.techyshishy.rowguide2.fixtures.Fixtures.row
import com.techyshishy.rowguide2.model.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CombinedRowsAcceptanceTest {
    @Test
    fun case01_rowsCombineAndToggleBack() {
        val rows = listOf(row(1, "A B C D"), row(2, "E F G H"))
        val combined = PatternView(rows, combine = true)
        assertEquals(listOf("Rows 1 & 2"), combined.rows.map { it.label })
        assertEquals("E D F C G B H A", beads(combined.rows[0].steps))

        val separate = PatternView(rows, combine = false)
        assertEquals(listOf("A B C D", "E F G H"), separate.rows.map { beads(it.steps) })
    }

    @Test
    fun case01_fiftyFourBeadPatternRoundTrips() {
        val first = row(1, "3C 1A 5C 1B 1C 1B 1C 1E 3C 1E 1C 1B 1C 1B 5C")
        val second = row(2, "1A 4C 4B 2E 2C 2E 4B 4C 2A 2C")
        val combined = PatternView(listOf(first, second), combine = true)
        val expected = row(0, "1A 9C 3B 1C 3B 1C 3E 5C 3E 1C 3B 1C 3B 9C 3A 5C")
        assertEquals(beads(expected.steps), beads(combined.rows[0].steps))

        val separate = PatternView(listOf(first, second), combine = false)
        assertEquals(listOf(beads(first.steps), beads(second.steps)), separate.rows.map { beads(it.steps) })
        // Toggling selects the combined step holding the current step's first bead: bead k of the
        // strand is bead k/2 of row 2 when even, bead (k-1)/2 of reversed row 1 when odd.
        val combinedStarts = expected.steps.runningFold(0) { total, step -> total + step.count }
        for ((rowIndex, stored) in listOf(first, second).withIndex()) {
            var bead = 0
            stored.steps.forEachIndexed { stepIndex, step ->
                val strand = if (rowIndex == 1) 2 * bead else 2 * (first.beads - 1 - bead) + 1
                val holding = combinedStarts.indexOfLast { it <= strand }
                assertEquals(
                    Position(0, holding),
                    PatternView.convert(Position(rowIndex, stepIndex), separate, combined),
                )
                bead += step.count
            }
        }
    }

    @Test
    fun case02_rowsDifferingByTwoStaySeparate() {
        val view = PatternView(listOf(row(1, "4A"), row(2, "6B"), row(3, "4A")), combine = true)
        assertFalse(view.canCombine)
        assertFalse(view.combined)
        assertEquals(listOf(4, 6, 4), view.rows.map { it.beads })
        assertTrue(view.rows.take(2).all { "separate" in it.label })
    }
}

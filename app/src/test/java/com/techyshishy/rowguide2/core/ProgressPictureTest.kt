package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.core.BeadState.AHEAD
import com.techyshishy.rowguide2.core.BeadState.CURRENT
import com.techyshishy.rowguide2.core.BeadState.DONE
import com.techyshishy.rowguide2.fixtures.Fixtures.row
import com.techyshishy.rowguide2.fixtures.Fixtures.sampleRows
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressPictureTest {
    private fun states(state: ProgressState) = beadStates(sampleRows, state).map { row ->
        row.joinToString("") {
            when (it) {
                DONE -> "d"
                CURRENT -> "C"
                AHEAD -> "."
            }
        }
    }

    @Test
    fun separateRowsAreDoneUpToTheCurrentStep() {
        val state = ProgressState(position = Position(2, 1), combine = false)
        assertEquals(listOf("dddd", "dddd", "ddCC", "...."), states(state))
    }

    /** The strand is E D F C G B H A: row 2 in order interleaved with row 1 reversed. */
    @Test
    fun theCombinedStrandMarksEachBeadInItsStoredRow() {
        val state = ProgressState(position = Position(0, 2), combine = true)
        assertEquals(listOf("...d", "dC..", "....", "...."), states(state))
    }

    @Test
    fun rowsAfterTheStrandFollowIt() {
        val state = ProgressState(position = Position(2, 0), combine = true)
        assertEquals(listOf("dddd", "dddd", "CC..", "...."), states(state))
    }

    @Test
    fun aCompletedPatternIsAllDone() {
        val state = ProgressState(position = Position(3, 1), complete = true, combine = false)
        assertEquals(List(4) { "dddd" }, states(state))
    }

    private val red = 0xFFC00000.toInt()
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val colors = mapOf("R" to red, "W" to white, "K" to black)
    private val scale = 4

    /** The middle of the bead at [column] of visual row [line], inside the outline margin. */
    private fun PixelImage.bead(column: Int, line: Int, odd: Boolean = false) =
        get(scale + column * 3 * scale + 6, scale + line * 4 * scale + (if (odd) 2 * scale else 0) + 8)

    private fun chroma(argb: Int): Int {
        val channels = listOf(argb shr 16 and 255, argb shr 8 and 255, argb and 255)
        return channels.max() - channels.min()
    }

    private fun light(argb: Int) = ((argb shr 16 and 255) + (argb shr 8 and 255) + (argb and 255)) / 3

    @Test
    fun beadsAheadLoseSaturationAndNearWhiteAndBlackStillStandApart() {
        val rows = listOf(row(1, "R W K R W K"))
        val states = listOf(listOf(DONE, DONE, DONE, AHEAD, AHEAD, AHEAD))
        val image = renderProgress(rows, states, colors::get, scale)
        assertEquals(red, image.bead(0, 0))
        assertEquals(white, image.bead(2, 0))
        assertEquals(black, image.bead(4, 0))
        assertTrue(chroma(image.bead(6, 0)) < chroma(red) / 4)
        assertTrue(light(white) - light(image.bead(8, 0)) >= 30)
        assertTrue(light(image.bead(10, 0)) - light(black) >= 60)
    }

    @Test
    fun theCurrentBeadKeepsItsColorInsideAWhiteAndBlackOutline() {
        val rows = listOf(row(1, "W K R"))
        val states = listOf(listOf(DONE, CURRENT, AHEAD))
        val image = renderProgress(rows, states, colors::get, scale)
        // The second bead of row 1 is drawn two columns along.
        val left = scale + 2 * 3 * scale
        val middle = scale + 8
        assertEquals(black, image.bead(2, 0))
        assertEquals(white, image[left - 1, middle])
        assertEquals(black, image[left - scale, middle])
        assertEquals(white, image[left + 3 * scale, middle])
        assertEquals(black, image[left + 3 * scale + scale - 1, middle])
    }

    /** Apart from the margin that leaves the outline room, a finished piece draws as the picture does. */
    @Test
    fun aCompletedPatternMatchesTheFinishedPicture() {
        val argb = { key: String -> if (key == "H") null else 0xFF000000.toInt() or key.first().code * 0x030507 }
        val state = ProgressState(complete = true)
        val finished = renderPreview(sampleRows, argb)
        val image = renderProgress(sampleRows, beadStates(sampleRows, state), argb, scale)
        assertEquals(finished.width * scale + 2 * scale, image.width)
        assertEquals(finished.height * scale + 2 * scale, image.height)
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                val inside = x in scale until image.width - scale && y in scale until image.height - scale
                val expected = if (inside) finished[(x - scale) / scale, (y - scale) / scale] else 0
                assertEquals("$x,$y", expected, image[x, y])
            }
        }
    }

    @Test
    fun largePatternsAreDrawnSmaller() {
        assertEquals(4, progressScale(sampleRows))
        assertEquals(2, progressScale(List(500) { row(it + 1, "200A") }))
    }
}

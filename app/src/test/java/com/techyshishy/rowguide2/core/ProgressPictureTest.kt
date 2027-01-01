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

    /** The middle of the bead at [column] of the first visual row, past [margin] blank pixels. */
    private fun PixelImage.bead(column: Int, margin: Int = 0) =
        get(margin + column * 3 * scale + 6, margin + 8)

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
        assertEquals(red, image.bead(0))
        assertEquals(white, image.bead(2))
        assertEquals(black, image.bead(4))
        assertTrue(chroma(image.bead(6)) < chroma(red) / 4)
        assertTrue(light(white) - light(image.bead(8)) >= 30)
        assertTrue(light(image.bead(10)) - light(black) >= 60)
    }

    @Test
    fun theCurrentBeadKeepsItsColorInsideAWhiteAndBlackOutline() {
        val rows = listOf(row(1, "W K R"))
        val states = listOf(listOf(DONE, CURRENT, AHEAD))
        val image = renderProgress(rows, states, colors::get, scale)
        // The second bead of row 1 is drawn two columns along.
        val left = scale + 2 * 3 * scale
        val middle = scale + 8
        assertEquals(black, image.bead(2, margin = scale))
        assertEquals(white, image[left - 1, middle])
        assertEquals(black, image[left - scale, middle])
        assertEquals(white, image[left + 3 * scale, middle])
        assertEquals(black, image[left + 3 * scale + scale - 1, middle])
    }

    /** A finished piece has no current step, so it draws exactly as the finished picture does. */
    @Test
    fun aCompletedPatternMatchesTheFinishedPicture() {
        val argb = { key: String -> if (key == "H") null else 0xFF000000.toInt() or key.first().code * 0x030507 }
        val state = ProgressState(complete = true)
        val finished = renderPreview(sampleRows, argb)
        val image = renderProgress(sampleRows, beadStates(sampleRows, state), argb, scale)
        assertEquals(finished.width * scale, image.width)
        assertEquals(finished.height * scale, image.height)
        for (y in 0 until image.height) {
            for (x in 0 until image.width) {
                assertEquals("$x,$y", finished[x / scale, y / scale], image[x, y])
            }
        }
    }

    @Test
    fun largePatternsAreDrawnSmaller() {
        assertEquals(4, progressScale(sampleRows))
        assertEquals(2, progressScale(List(500) { row(it + 1, "200A") }))
    }
}

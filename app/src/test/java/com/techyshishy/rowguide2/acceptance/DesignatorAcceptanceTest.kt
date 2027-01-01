package com.techyshishy.rowguide2.acceptance

import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.core.Side
import com.techyshishy.rowguide2.core.SidePattern
import com.techyshishy.rowguide2.core.designator
import com.techyshishy.rowguide2.fixtures.Fixtures.row
import org.junit.Assert.assertEquals
import org.junit.Test

class DesignatorAcceptanceTest {
    private val rows = (1..5).map { row(it, "4A") }

    private fun labels(combine: Boolean, start: Side, pattern: SidePattern): List<Side> =
        PatternView(rows, combine).rows.map { designator(it.index, start, pattern) }

    @Test
    fun case03_startingLeftAlternates() = assertEquals(
        listOf(Side.L, Side.R, Side.L, Side.R),
        labels(true, Side.L, SidePattern.ALTERNATING),
    )

    @Test
    fun case03_startingRightAlternates() = assertEquals(
        listOf(Side.R, Side.L, Side.R),
        labels(true, Side.R, SidePattern.ALTERNATING).take(3),
    )

    @Test
    fun case03_separateRowsOneAndTwoShareTheStartingSide() = assertEquals(
        listOf(Side.L, Side.L, Side.R),
        labels(false, Side.L, SidePattern.ALTERNATING).take(3),
    )

    @Test
    fun case03_constantShowsStartingSideEverywhere() = assertEquals(
        List(4) { Side.L },
        labels(true, Side.L, SidePattern.CONSTANT),
    )
}

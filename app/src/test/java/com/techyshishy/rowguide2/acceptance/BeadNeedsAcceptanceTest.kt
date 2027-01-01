package com.techyshishy.rowguide2.acceptance

import com.techyshishy.rowguide2.core.beadNeeds
import com.techyshishy.rowguide2.fixtures.Fixtures.row
import com.techyshishy.rowguide2.model.Pattern
import org.junit.Assert.assertEquals
import org.junit.Test

class BeadNeedsAcceptanceTest {
    @Test
    fun case15_needIsBeadsPer208AndHexColorsAreUnmatched() {
        val pattern = Pattern(
            listOf(row(1, "208A 104B 104C 3H"), row(2, "104A")),
            mapOf("A" to "DB0001", "B" to "DB0002", "C" to "DB0002", "H" to "#ff0000ff"),
        )
        val report = beadNeeds(pattern, mapOf("DB0001" to 1.0, "DB0002" to 5.0))

        assertEquals(listOf("DB0001", "DB0002"), report.needs.map { it.code })
        val (first, second) = report.needs
        assertEquals(312 / 208.0, first.need, 1e-9)
        assertEquals(1.0, first.have, 1e-9)
        assertEquals(0.5, first.short, 1e-9)
        assertEquals(208 / 208.0, second.need, 1e-9)
        assertEquals(0.0, second.short, 1e-9)
        assertEquals(listOf("H"), report.unmatchedKeys)
    }
}

package com.techyshishy.rowguide2.acceptance

import com.techyshishy.rowguide2.core.renderPreview
import com.techyshishy.rowguide2.fixtures.Fixtures.row
import org.junit.Assert.assertEquals
import org.junit.Test

class PreviewAcceptanceTest {
    private val colors = mapOf("A" to 0xFF110000.toInt(), "B" to 0xFF002200.toInt(), "H" to 0xFF000033.toInt())

    /**
     * Expected output derived from Bead Manager's GenerateProjectPreviewUseCase: cells 3 by 4,
     * odd columns dropped 2, the second row reversed into the odd columns.
     */
    @Test
    fun case11_pictureMatchesBeadManagerGeometry() {
        // Row 2 is stored right to left, so it draws as H (col 1), blank "Z" (col 3).
        val image = renderPreview(listOf(row(1, "A B"), row(2, "Z H")), colors::get)
        val expected = listOf(
            "AAA...BBB...",
            "AAA...BBB...",
            "AAAHHHBBB...",
            "AAAHHHBBB...",
            "...HHH......",
            "...HHH......",
        )
        assertEquals(12, image.width)
        assertEquals(6, image.height)
        val actual = (0 until image.height).map { y ->
            (0 until image.width).joinToString("") { x ->
                val argb = image[x, y]
                if (argb == 0) "." else colors.entries.single { it.value == argb }.key
            }
        }
        assertEquals(expected, actual)
    }
}

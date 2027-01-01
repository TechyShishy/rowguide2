package com.techyshishy.rowguide2.acceptance

import com.techyshishy.rowguide2.core.Rgp
import com.techyshishy.rowguide2.core.RgpException
import com.techyshishy.rowguide2.core.RgpFile
import com.techyshishy.rowguide2.fixtures.Fixtures
import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Pattern
import com.techyshishy.rowguide2.model.Position
import java.util.zip.GZIPInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RgpAcceptanceTest {
    @Test
    fun case04_unversionedFileKeepsMarksOnTheSameBeadsAndPosition() {
        val file = Rgp.decode(Fixtures.unversionedRgp)
        // Index keys 0/1, 2/0 and row 1 become the ids of the same beads.
        assertEquals(mapOf("10" to mapOf("101" to 2), "12" to mapOf("120" to 5)), file.marks.steps)
        assertEquals(mapOf("11" to 3), file.marks.rows)
        assertEquals(Position(1, 1), file.position)
    }

    @Test
    fun case05_pdfIsRefusedWithAPointerToBeadManager() {
        val error = assertThrows(RgpException::class.java) { Rgp.decode(Fixtures.pdf) }
        assertTrue(error.message, "Bead Manager" in error.message!!)
    }

    @Test
    fun case05_truncatedGzipAndRowlessJsonAreRefused() {
        for (bytes in listOf(Fixtures.truncatedGzip, Fixtures.gzipNoRows)) {
            val error = assertThrows(RgpException::class.java) { Rgp.decode(bytes) }
            assertTrue(error.message!!.isNotBlank())
        }
    }

    @Test
    fun case06_exportIsVersionedAndRoundTrips() {
        val file = RgpFile(
            name = "Sample: 1/2?",
            pattern = Pattern(Fixtures.sampleRows, Fixtures.sampleColors),
            position = Position(2, 1),
            marks = Marks(mapOf("3" to mapOf("2" to 4)), mapOf("1" to 6)),
        )
        val bytes = Rgp.encode(file)
        val json = GZIPInputStream(bytes.inputStream()).bufferedReader().readText()
        assertTrue(json, """"version":2""" in json)
        assertFalse(json, """"image"""" in json)
        assertFalse(json, json.startsWith("""{"id"""))
        assertEquals("Sample_ 1_2_.rgp", Rgp.fileName(file.name))
        assertEquals(file, Rgp.decode(bytes))
    }
}

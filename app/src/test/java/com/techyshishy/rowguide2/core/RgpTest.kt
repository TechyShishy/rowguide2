package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.fixtures.Fixtures.gzip
import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Position
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RgpTest {
    private val rows = """[{"id":1,"steps":[{"id":1,"count":2,"description":"A"},{"id":2,"count":1,"description":"#00000000"}]}]"""

    private fun decode(extra: String = "", rows: String = this.rows, name: String = "N") =
        Rgp.decode(gzip("""{"name":"$name","rows":$rows$extra}"""))

    private fun refused(extra: String = "", rows: String = this.rows, name: String = "N") {
        val error = assertThrows(RgpException::class.java) { decode(extra, rows, name) }
        assertTrue(error.message!!.isNotBlank())
    }

    @Test
    fun pxlpxlFileWithoutPositionOrColors() {
        val file = decode(""","id":123""")
        assertNull(file.position)
        assertEquals(emptyMap<String, String>(), file.pattern.colors)
        assertEquals("#00000000", file.pattern.rows[0].steps[1].key)
    }

    @Test
    fun emptyImageObjectAndAppearanceMapAreIgnored() {
        assertEquals("N", decode(""","image":{},"firstLastAppearanceMap":{"A":{}}""").name)
    }

    @Test
    fun versionedMarksAreKeyedById() {
        val file = decode(""","version":2,"markedSteps":{"1":{"2":3}},"markedRows":{"1":4}""")
        assertEquals(Marks(mapOf("1" to mapOf("2" to 3)), mapOf("1" to 4)), file.marks)
    }

    @Test
    fun unmarkedZeroEntriesAreNotMarks() {
        assertEquals(Marks(), decode(""","markedSteps":{"0":{"0":0}},"markedRows":{"0":0}""").marks)
    }

    @Test
    fun missingPositionStepsAndMarksAreValid() {
        assertEquals(Position(0, 1), decode(""","position":{"row":0,"step":1}""").position)
    }

    @Test
    fun invalidContentIsRefusedRatherThanRepaired() {
        refused(rows = "[]")
        refused(rows = """[{"id":1,"steps":[]}]""")
        refused(rows = """[{"id":1,"steps":[{"id":1,"count":0,"description":"A"}]}]""")
        refused(rows = """[{"id":1,"steps":[{"id":1,"count":1.5,"description":"A"}]}]""")
        refused(rows = """[{"id":1,"steps":[{"id":1,"count":1,"description":""}]}]""")
        refused(rows = """[{"id":1,"steps":[{"id":1,"count":1,"description":"A"},{"id":1,"count":1,"description":"B"}]}]""")
        refused(rows = """[{"id":1,"steps":[{"id":1,"count":1,"description":"A"}]},{"id":1,"steps":[{"id":1,"count":1,"description":"A"}]}]""")
        refused(""","version":3""")
        refused(""","position":{"row":1,"step":0}""")
        refused(""","position":{"row":0,"step":2}""")
        refused(""","markedRows":{"5":1}""")
        refused(""","markedSteps":{"0":{"9":1}}""")
        refused(""","markedRows":{"0":7}""")
        refused(""","version":2,"markedRows":{"0":1}""")
        refused(""","colorMapping":{"A":"blue"}""")
        refused(""","colorMapping":{"A":"DB1"}""")
        refused(name = " ")
    }

    @Test
    fun delicaCodesWithAFinishSuffixAreCodes() {
        val colors = decode(""","colorMapping":{"A":"DB1844F","#00000000":"DB0022L"}""").pattern.colors
        assertEquals("DB1844F", colors["A"])
    }

    @Test
    fun absurdlyNestedJsonIsRefusedRatherThanCrashing() {
        assertThrows(RgpException::class.java) { Rgp.decode(gzip("[".repeat(2_000_000))) }
    }

    @Test
    fun gzippedNonJsonIsRefused() {
        assertThrows(RgpException::class.java) { Rgp.decode(gzip("not json")) }
        assertThrows(RgpException::class.java) { Rgp.decode(gzip("[1]")) }
        assertThrows(RgpException::class.java) { Rgp.decode(ByteArray(0)) }
    }

    @Test
    fun oversizedContentIsRefused() {
        assertThrows(RgpException::class.java) { Rgp.decode(gzip(" ".repeat(33 * 1024 * 1024))) }
    }

    @Test
    fun fileNameReplacesEveryReservedCharacter() {
        assertEquals("a_b_c_d_e_f_g_h_i_j.rgp", Rgp.fileName("a/b\\c:d*e?f\"g<h>i|j"))
    }
}

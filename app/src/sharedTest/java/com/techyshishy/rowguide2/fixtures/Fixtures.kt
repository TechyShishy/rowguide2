package com.techyshishy.rowguide2.fixtures

import com.techyshishy.rowguide2.model.Row
import com.techyshishy.rowguide2.model.Step
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/** Synthetic patterns; no purchased designs. */
object Fixtures {
    /** Builds a row from runs such as "3C 1A B" (a bare key is one bead). Step ids count from 1. */
    fun row(id: Int, runs: String): Row = Row(
        id,
        runs.trim().split(" ").mapIndexed { index, run ->
            val digits = run.takeWhile { it.isDigit() }
            Step(index + 1, if (digits.isEmpty()) 1 else digits.toInt(), run.drop(digits.length))
        },
    )

    fun beads(steps: List<Step>): String =
        steps.flatMap { step -> List(step.count) { step.key } }.joinToString(" ")

    fun gzip(text: String): ByteArray = ByteArrayOutputStream().also { out ->
        GZIPOutputStream(out).use { it.write(text.toByteArray()) }
    }.toByteArray()

    private fun stepsJson(row: Row): String = row.steps.joinToString(",") {
        """{"id":${it.id},"count":${it.count},"description":"${it.key}"}"""
    }

    fun rowsJson(rows: List<Row>): String =
        rows.joinToString(",", "[", "]") { """{"id":${it.id},"steps":[${stepsJson(it)}]}""" }

    /** Four rows; rows 1 and 2 are both four beads, so they combine. */
    val sampleRows = listOf(row(1, "A B C D"), row(2, "E F G H"), row(3, "2A 2B"), row(4, "C 3D"))

    val sampleColors = mapOf(
        "A" to "DB0001", "B" to "DB0002", "C" to "DB0003", "D" to "DB0004",
        "E" to "DB0005", "F" to "DB0006", "G" to "DB0007", "H" to "#ff0000ff",
    )

    fun colorsJson(colors: Map<String, String> = sampleColors): String =
        colors.entries.joinToString(",", "{", "}") { """"${it.key}":"${it.value}"""" }

    fun sampleRgp(name: String = "Sample"): ByteArray = gzip(
        """{"version":2,"name":"$name","rows":${rowsJson(sampleRows)},"colorMapping":${colorsJson()}}""",
    )

    /** An old-style file: id, image, and marks keyed by 0-based row and step index. */
    val unversionedRgp: ByteArray
        get() {
            val rows = listOf(
                Row(10, listOf(Step(100, 2, "A"), Step(101, 2, "B"))),
                Row(11, listOf(Step(110, 1, "C"), Step(111, 3, "D"))),
                Row(12, listOf(Step(120, 4, "E"))),
            )
            return gzip(
                """{"id":42,"name":"Old","image":"data:image/png;base64,AAAA",""" +
                    """"rows":${rowsJson(rows)},"position":{"row":1,"step":1},""" +
                    """"markedSteps":{"0":{"1":2},"2":{"0":5}},"markedRows":{"1":3}}""",
            )
        }

    val pdf: ByteArray = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n%%EOF".toByteArray()
    val truncatedGzip: ByteArray = sampleRgp().copyOf(20)
    val gzipNoRows: ByteArray = gzip("""{"id":1,"name":"Nothing"}""")
}

package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Pattern
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.Row
import com.techyshishy.rowguide2.model.Step
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** The contents of a `.rgp` file, with position and marks in separate-row terms. */
data class RgpFile(
    val name: String,
    val pattern: Pattern,
    val position: Position? = null,
    val marks: Marks = Marks(),
)

/** [message] is shown to the user as is. */
class RgpException(message: String) : Exception(message)

/**
 * Gzipped JSON pattern files. Version 2 keys marks by row and step id; unversioned files key
 * them by 0-based index. A file is either read in full or refused; nothing is repaired.
 */
object Rgp {
    private const val VERSION = 2
    private const val MAX_BYTES = 32 * 1024 * 1024
    // Some Miyuki codes carry a finish suffix, such as DB1844F or DB0022L.
    private val DELICA = Regex("DB\\d{4}[A-Z]?")
    private val HEX = Regex("#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})")
    private val RESERVED = Regex("""[/\\:*?"<>|]""")

    fun fileName(projectName: String): String = projectName.replace(RESERVED, "_") + ".rgp"

    fun decode(bytes: ByteArray): RgpFile {
        val root = parse(decompress(bytes))
        val versioned = when (val version = root["version"]) {
            null -> false
            else -> {
                if (int(version, "version") != VERSION) {
                    refuse("This file was made by a newer version of Rowguide. Update the app to open it.")
                }
                true
            }
        }
        val name = string(root["name"], "name")
        if (!isValidName(name)) refuse("The pattern's name is blank, too long or has control characters.")
        val rows = rows(root["rows"])
        return RgpFile(
            name = name,
            pattern = Pattern(rows, colors(root.optional("colorMapping"))),
            position = root.optional("position")?.let { position(it, rows) },
            marks = marks(root, rows, versioned),
        )
    }

    fun encode(file: RgpFile): ByteArray {
        val json = buildJsonObject {
            put("version", VERSION)
            put("name", file.name)
            put(
                "rows",
                buildJsonArray {
                    for (row in file.pattern.rows) {
                        add(
                            buildJsonObject {
                                put("id", row.id)
                                putJsonArray("steps") {
                                    for (step in row.steps) {
                                        add(
                                            buildJsonObject {
                                                put("id", step.id)
                                                put("count", step.count)
                                                put("description", step.key)
                                            },
                                        )
                                    }
                                }
                            },
                        )
                    }
                },
            )
            putJsonObject("colorMapping") { file.pattern.colors.forEach { (key, value) -> put(key, value) } }
            file.position?.let {
                putJsonObject("position") {
                    put("row", it.row)
                    put("step", it.step)
                }
            }
            if (file.marks.steps.isNotEmpty()) {
                putJsonObject("markedSteps") {
                    file.marks.steps.forEach { (row, steps) ->
                        putJsonObject(row) { steps.forEach { (step, color) -> put(step, color) } }
                    }
                }
            }
            if (file.marks.rows.isNotEmpty()) {
                putJsonObject("markedRows") { file.marks.rows.forEach { (row, color) -> put(row, color) } }
            }
        }
        val out = ByteArrayOutputStream()
        GZIPOutputStream(out).use { it.write(json.toString().toByteArray()) }
        return out.toByteArray()
    }

    private fun decompress(bytes: ByteArray): String {
        if (bytes.size >= 4 && String(bytes, 0, 4, Charsets.US_ASCII) == "%PDF") {
            refuse("This is a PDF. Rowguide opens .rgp files; import PDF patterns with Bead Manager.")
        }
        if (bytes.size < 2 || bytes[0] != 0x1f.toByte() || bytes[1] != 0x8b.toByte()) {
            refuse("This is not an .rgp pattern file. Bead Manager can import other pattern formats.")
        }
        val out = ByteArrayOutputStream()
        try {
            GZIPInputStream(bytes.inputStream()).use { input ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    if (out.size() > MAX_BYTES) refuse("This file is too large to be a pattern.")
                }
            }
        } catch (e: IOException) {
            refuse("This file is damaged or incomplete.")
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun parse(text: String): JsonObject = try {
        Json.parseToJsonElement(text) as? JsonObject
    } catch (e: SerializationException) {
        null
    } catch (e: StackOverflowError) {
        // The parser recurses once per level of nesting.
        null
    } ?: refuse("This file does not contain a pattern.")

    private fun rows(element: JsonElement?): List<Row> {
        val rows = (element as? JsonArray)?.takeIf { it.isNotEmpty() } ?: refuse("This file has no pattern rows.")
        val parsed = rows.mapIndexed { index, row ->
            val where = "row ${index + 1}"
            val fields = row as? JsonObject ?: refuse("The file is invalid at $where.")
            val steps = (fields["steps"] as? JsonArray)?.takeIf { it.isNotEmpty() }
                ?: refuse("The file has no steps in $where.")
            val parsedSteps = steps.map { step ->
                val values = step as? JsonObject ?: refuse("The file is invalid in $where.")
                val count = int(values["count"], "a bead count in $where")
                val key = string(values["description"], "a color in $where")
                if (count < 1) refuse("The file has a bead count below 1 in $where.")
                if (key.isEmpty()) refuse("The file has a step without a color in $where.")
                Step(int(values["id"], "a step id in $where"), count, key)
            }
            if (parsedSteps.distinctBy { it.id }.size != parsedSteps.size) refuse("The file repeats a step id in $where.")
            Row(int(fields["id"], "the id of $where"), parsedSteps)
        }
        if (parsed.distinctBy { it.id }.size != parsed.size) refuse("The file repeats a row id.")
        return parsed
    }

    private fun colors(element: JsonElement?): Map<String, String> {
        if (element == null) return emptyMap()
        val fields = element as? JsonObject ?: refuse("The file's color list is invalid.")
        return fields.mapValues { (key, value) ->
            val color = string(value, "the color of $key")
            if (!DELICA.matches(color) && !HEX.matches(color)) {
                refuse("Color $key is neither a Delica code nor a hex color.")
            }
            color
        }
    }

    private fun position(element: JsonElement, rows: List<Row>): Position {
        val fields = element as? JsonObject ?: refuse("The file's saved position is invalid.")
        val row = int(fields["row"], "the saved row")
        val step = int(fields["step"], "the saved step")
        if (row !in rows.indices || step !in rows[row].steps.indices) {
            refuse("The file's saved position is outside the pattern.")
        }
        return Position(row, step)
    }

    private fun marks(root: JsonObject, rows: List<Row>, versioned: Boolean): Marks {
        fun outside(): Nothing = refuse("The file has a mark outside the pattern.")
        fun row(key: String): Row {
            val number = key.toIntOrNull() ?: outside()
            return (if (versioned) rows.firstOrNull { it.id == number } else rows.getOrNull(number)) ?: outside()
        }
        fun color(value: JsonElement): Int =
            int(value, "a mark").also { if (it !in 0..MARK_COLOR_NAMES.size) refuse("The file has an unknown mark color.") }

        val rowMarks = objectOrEmpty(root.optional("markedRows")).entries
            .map { (key, value) -> row(key).id.toString() to color(value) }
            .filter { it.second != 0 }
            .toMap()
        val stepMarks = objectOrEmpty(root.optional("markedSteps")).entries
            .map { (rowKey, steps) ->
                val row = row(rowKey)
                row.id.toString() to objectOrEmpty(steps).entries
                    .map { (key, value) ->
                        val number = key.toIntOrNull() ?: outside()
                        val step = (if (versioned) row.steps.firstOrNull { it.id == number } else row.steps.getOrNull(number))
                            ?: outside()
                        step.id.toString() to color(value)
                    }
                    .filter { it.second != 0 }
                    .toMap()
            }
            .filter { it.second.isNotEmpty() }
            .toMap()
        return Marks(stepMarks, rowMarks)
    }

    private fun objectOrEmpty(element: JsonElement?): JsonObject = when (element) {
        null, JsonNull -> JsonObject(emptyMap())
        is JsonObject -> element
        else -> refuse("The file's marks are invalid.")
    }

    private fun JsonObject.optional(name: String): JsonElement? = get(name)?.takeIf { it != JsonNull }

    private fun int(element: JsonElement?, what: String): Int =
        (element as? JsonPrimitive)?.takeIf { !it.isString }?.content?.toIntOrNull()
            ?: refuse("The file is invalid: $what is not a whole number.")

    private fun string(element: JsonElement?, what: String): String =
        (element as? JsonPrimitive)?.takeIf { it.isString }?.content
            ?: refuse("The file is invalid: $what is missing.")

    private fun refuse(message: String): Nothing = throw RgpException(message)
}

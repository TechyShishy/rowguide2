package com.techyshishy.rowguide2.data.cloud

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.techyshishy.rowguide2.core.RemoteProgress
import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import com.techyshishy.rowguide2.model.Row
import com.techyshishy.rowguide2.model.Step

/** A Bead Manager project. [rows] is null until its grid has been read. */
data class CloudProject(
    val id: String,
    val name: String,
    val addedAt: Long,
    val rowCount: Int,
    val colors: Map<String, String>,
    /** Progress stored on the project document itself, in separate-row terms. */
    val seedPosition: Position,
    val seedMarks: Marks,
    val rows: List<Row>? = null,
)

// The schema is shared with Bead Manager; documents are read field by field so that
// unexpected content is skipped instead of crashing the app.

private fun Any?.int(): Int? = (this as? Number)?.toInt()

private fun Any?.map(): Map<String, Any?> =
    (this as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value }.orEmpty()

private fun Any?.colorMap(): Map<String, Int> =
    map().mapNotNull { (key, value) -> value.int()?.let { key to it } }.toMap()

private fun Any?.stepMarks(): Map<String, Map<String, Int>> =
    map().mapValues { it.value.colorMap() }.filterValues { it.isNotEmpty() }

private fun position(value: Any?): Position {
    val fields = value.map()
    return Position(fields["row"].int() ?: 0, fields["step"].int() ?: 0)
}

fun toCloudProject(document: DocumentSnapshot): CloudProject? {
    val rowCount = document.get("rowCount").int() ?: 0
    if (rowCount <= 0) return null
    val created = document.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) ?: Timestamp(0, 0)
    return CloudProject(
        id = document.id,
        name = document.getString("name").orEmpty(),
        addedAt = created.toDate().time,
        rowCount = rowCount,
        colors = document.get("colorMapping").map().mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap(),
        seedPosition = position(document.get("position")),
        seedMarks = Marks(document.get("markedSteps").stepMarks(), document.get("markedRows").colorMap()),
    )
}

/** Rows from one `grid/` chunk document; null if the chunk is malformed. */
fun toRows(chunk: DocumentSnapshot): List<Row>? = (chunk.get("rows") as? List<*>)?.map { row ->
    val fields = row.map()
    val steps = (fields["steps"] as? List<*>)?.map { step ->
        val values = step.map()
        val count = values["count"].int()?.takeIf { it > 0 } ?: return null
        Step(values["id"].int() ?: return null, count, values["description"] as? String ?: return null)
    }
    if (steps.isNullOrEmpty()) return null
    Row(fields["id"].int() ?: return null, steps)
}

fun toRemoteProgress(document: DocumentSnapshot): RemoteProgress? {
    if (!document.exists()) return null
    return RemoteProgress(
        state = ProgressState(
            position = position(document.get("position")),
            complete = document.getBoolean("complete") ?: false,
            marks = Marks(document.get("markedSteps").stepMarks(), document.get("markedRows").colorMap()),
            combinedMarks = Marks(
                document.get("combinedMarkedSteps").stepMarks(),
                document.get("combinedMarkedRows").colorMap(),
            ),
            combine = document.getBoolean("combine") ?: true,
        ),
        revision = document.getLong("revision") ?: 0,
        deviceId = document.getString("deviceId").orEmpty(),
        changedAt = document.getLong("changedAt") ?: 0,
    )
}

fun RemoteProgress.toDocument(): Map<String, Any> = mapOf(
    "position" to mapOf("row" to state.position.row, "step" to state.position.step),
    "complete" to state.complete,
    "markedSteps" to state.marks.steps,
    "markedRows" to state.marks.rows,
    "combinedMarkedSteps" to state.combinedMarks.steps,
    "combinedMarkedRows" to state.combinedMarks.rows,
    "combine" to state.combine,
    "revision" to revision,
    "deviceId" to deviceId,
    "changedAt" to changedAt,
)

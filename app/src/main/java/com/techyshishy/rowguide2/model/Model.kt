package com.techyshishy.rowguide2.model

import kotlinx.serialization.Serializable

/** A run of [count] beads of the color named by [key]. */
@Serializable
data class Step(val id: Int, val count: Int, val key: String)

@Serializable
data class Row(val id: Int, val steps: List<Step>) {
    val beads: Int get() = steps.sumOf { it.count }
}

/** A project's rows and its key-to-color mapping (Delica code or hex). */
data class Pattern(val rows: List<Row>, val colors: Map<String, String>)

/** 0-based row and step indexes in the terms of the view that is showing. */
@Serializable
data class Position(val row: Int, val step: Int)

/** Mark colors 1..6, keyed by row id, then step id, as strings. */
@Serializable
data class Marks(
    val steps: Map<String, Map<String, Int>> = emptyMap(),
    val rows: Map<String, Int> = emptyMap(),
)

@Serializable
data class ProgressState(
    val position: Position = Position(0, 0),
    val complete: Boolean = false,
    val marks: Marks = Marks(),
    val combinedMarks: Marks = Marks(),
    val combine: Boolean = true,
)

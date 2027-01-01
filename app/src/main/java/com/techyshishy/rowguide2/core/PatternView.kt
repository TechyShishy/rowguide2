package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.Row
import com.techyshishy.rowguide2.model.Step

/** A row as shown; [index] is the row index that positions use. */
data class ViewRow(val index: Int, val id: Int, val label: String, val steps: List<Step>) {
    val beads: Int get() = steps.sumOf { it.count }
}

/** The stored [source] rows as shown with rows 1 and 2 combined or separate. */
class PatternView(val source: List<Row>, combine: Boolean) {
    /** Whether the first two rows can be strung as one. */
    val canCombine: Boolean get() = TODO()
    val combined: Boolean get() = TODO()
    val rows: List<ViewRow> get() = TODO()

    /** The nearest position that names a step of this view. */
    fun clamp(position: Position): Position = TODO()

    companion object {
        /** The same bead's position after moving from [from] to [to]. */
        fun convert(position: Position, from: PatternView, to: PatternView): Position = TODO()
    }
}

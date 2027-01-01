package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Marks

val MARK_COLOR_NAMES = listOf("rose", "amber", "yellow", "emerald", "sky", "violet")

/** None to [color], [color] to none, any other color to [color]. */
fun Marks.toggleStep(rowId: Int, stepId: Int, color: Int): Marks {
    val row = steps[rowId.toString()].orEmpty()
    val key = stepId.toString()
    val changed = if (row[key] == color) row - key else row + (key to color)
    return copy(
        steps = if (changed.isEmpty()) steps - rowId.toString() else steps + (rowId.toString() to changed),
    )
}

fun Marks.toggleRow(rowId: Int, color: Int): Marks {
    val key = rowId.toString()
    return copy(rows = if (rows[key] == color) rows - key else rows + (key to color))
}

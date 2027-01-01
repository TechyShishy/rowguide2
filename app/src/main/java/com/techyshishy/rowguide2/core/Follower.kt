package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Position

/** The current step; [complete] means the beader has moved past the last one. */
data class Cursor(val position: Position, val complete: Boolean = false)

data class Counts(
    val runningBeads: Int,
    val rowBeads: Int,
    val rowsDone: Int,
    val rowsTotal: Int,
    val percent: Int,
)

/** Moves through a view. There is always exactly one current step. */
class Follower(val view: PatternView) {
    private val rows = view.rows

    private fun rowNumber(cursor: Cursor): Int = rows.indexOfFirst { it.index == cursor.position.row }

    private fun at(rowNumber: Int, step: Int) = Cursor(Position(rows[rowNumber].index, step))

    fun next(cursor: Cursor): Cursor {
        val row = rowNumber(cursor)
        val step = cursor.position.step
        return when {
            cursor.complete -> cursor
            step < rows[row].steps.lastIndex -> at(row, step + 1)
            row < rows.lastIndex -> at(row + 1, 0)
            else -> cursor.copy(complete = true)
        }
    }

    fun previous(cursor: Cursor): Cursor {
        val row = rowNumber(cursor)
        val step = cursor.position.step
        return when {
            cursor.complete -> cursor.copy(complete = false)
            step > 0 -> at(row, step - 1)
            row > 0 -> at(row - 1, rows[row - 1].steps.lastIndex)
            else -> cursor
        }
    }

    /** From a row's first step, that step counts as one of [steps], though it always moves. */
    fun forward(cursor: Cursor, steps: Int): Cursor {
        if (cursor.complete) return cursor
        val row = rowNumber(cursor)
        val step = cursor.position.step
        val target = if (step == 0) maxOf(steps - 1, 1) else step + steps
        return at(row, minOf(target, rows[row].steps.lastIndex))
    }

    fun back(cursor: Cursor, steps: Int): Cursor =
        at(rowNumber(cursor), maxOf(cursor.position.step - steps, 0))

    fun nextRow(cursor: Cursor): Cursor {
        val row = rowNumber(cursor)
        return if (row < rows.lastIndex) at(row + 1, 0) else cursor
    }

    fun previousRow(cursor: Cursor): Cursor {
        val row = rowNumber(cursor)
        return if (row > 0) at(row - 1, 0) else cursor
    }

    /** Rows are counted as stored rows, so the numbers agree between the two views. */
    fun counts(cursor: Cursor): Counts {
        val row = rowNumber(cursor)
        val running = rows[row].steps.take(cursor.position.step + 1).sumOf { it.count }
        val total = rows.sumOf { it.beads }
        val done = rows.take(row).sumOf { it.beads } + running
        return Counts(
            runningBeads = running,
            rowBeads = rows[row].beads,
            rowsDone = if (cursor.complete) view.source.size else cursor.position.row,
            rowsTotal = view.source.size,
            percent = if (cursor.complete) 100 else (done * 100L / total).toInt(),
        )
    }
}

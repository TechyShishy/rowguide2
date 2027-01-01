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

class Follower(val view: PatternView) {
    fun next(cursor: Cursor): Cursor = TODO()
    fun previous(cursor: Cursor): Cursor = TODO()
    fun forward(cursor: Cursor, steps: Int): Cursor = TODO()
    fun back(cursor: Cursor, steps: Int): Cursor = TODO()
    fun nextRow(cursor: Cursor): Cursor = TODO()
    fun previousRow(cursor: Cursor): Cursor = TODO()
    fun counts(cursor: Cursor): Counts = TODO()
}

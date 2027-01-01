package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import com.techyshishy.rowguide2.model.Row

/** The state after switching rows 1 and 2 between combined and separate, on the same bead. */
fun toggleCombine(rows: List<Row>, state: ProgressState): ProgressState = TODO()

/** The state for a position and marks given in separate-row terms. */
fun importedState(rows: List<Row>, position: Position, marks: Marks): ProgressState = TODO()

fun separatePosition(rows: List<Row>, state: ProgressState): Position = TODO()

fun ProgressState.stepMark(view: PatternView, rowIndex: Int, stepId: Int): Int = TODO()

fun ProgressState.rowMark(view: PatternView, rowIndex: Int): Int = TODO()

fun ProgressState.toggleStepMark(view: PatternView, rowIndex: Int, stepId: Int, color: Int): ProgressState = TODO()

fun ProgressState.toggleRowMark(view: PatternView, rowIndex: Int, color: Int): ProgressState = TODO()

/** A step by position row index and 0-based step index. */
data class StepRef(val row: Int, val step: Int)

data class ColorStat(val key: String, val beads: Int, val first: StepRef, val last: StepRef)

/** Each color's bead count and where it first and last appears in [view]. */
fun colorStats(view: PatternView): List<ColorStat> = TODO()

fun isValidName(name: String): Boolean = TODO()

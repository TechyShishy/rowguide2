package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.ProgressState
import com.techyshishy.rowguide2.model.Row

/**
 * The state after switching rows 1 and 2 between combined and separate, on the same bead. A
 * pattern not yet started stays at the start.
 */
fun toggleCombine(rows: List<Row>, state: ProgressState): ProgressState {
    if (state.position == Position(0, 0) && !state.complete) return state.copy(combine = !state.combine)
    val from = PatternView(rows, state.combine)
    val to = PatternView(rows, !state.combine)
    return state.copy(combine = !state.combine, position = PatternView.convert(state.position, from, to))
}

/**
 * The state for a position and marks given in separate-row terms. Row 1, step 1 means not
 * started, so it stays the start of whichever view shows.
 */
fun importedState(rows: List<Row>, position: Position, marks: Marks): ProgressState {
    val combined = ProgressState(marks = marks)
    if (position == Position(0, 0)) return combined
    return combined.copy(
        position = PatternView.convert(position, PatternView(rows, false), PatternView(rows, true)),
    )
}

fun separatePosition(rows: List<Row>, state: ProgressState): Position =
    PatternView.convert(state.position, PatternView(rows, state.combine), PatternView(rows, false))

/** The combined strand keeps its own marks; every other row's marks are shared by both views. */
private fun ProgressState.marksFor(view: PatternView, rowIndex: Int): Marks =
    if (view.combined && rowIndex == 0) combinedMarks else marks

private fun ProgressState.withMarks(view: PatternView, rowIndex: Int, changed: Marks): ProgressState =
    if (view.combined && rowIndex == 0) copy(combinedMarks = changed) else copy(marks = changed)

fun ProgressState.stepMark(view: PatternView, rowIndex: Int, stepId: Int): Int =
    marksFor(view, rowIndex).steps[view.row(rowIndex).id.toString()]?.get(stepId.toString()) ?: 0

fun ProgressState.rowMark(view: PatternView, rowIndex: Int): Int =
    marksFor(view, rowIndex).rows[view.row(rowIndex).id.toString()] ?: 0

fun ProgressState.toggleStepMark(view: PatternView, rowIndex: Int, stepId: Int, color: Int): ProgressState =
    withMarks(view, rowIndex, marksFor(view, rowIndex).toggleStep(view.row(rowIndex).id, stepId, color))

fun ProgressState.toggleRowMark(view: PatternView, rowIndex: Int, color: Int): ProgressState =
    withMarks(view, rowIndex, marksFor(view, rowIndex).toggleRow(view.row(rowIndex).id, color))

/** A step by position row index and 0-based step index. */
data class StepRef(val row: Int, val step: Int)

data class ColorStat(val key: String, val beads: Int, val first: StepRef, val last: StepRef)

/** Each color's bead count and where it first and last appears in [view]. */
fun colorStats(view: PatternView): List<ColorStat> {
    val stats = mutableMapOf<String, ColorStat>()
    for (row in view.rows) {
        row.steps.forEachIndexed { index, step ->
            val here = StepRef(row.index, index)
            val seen = stats[step.key]
            stats[step.key] = seen?.copy(beads = seen.beads + step.count, last = here)
                ?: ColorStat(step.key, step.count, here, here)
        }
    }
    return stats.values.sortedBy { it.key }
}

/** Each color's beads in [view] through the current step, or all of them once complete. */
fun usedBeads(view: PatternView, cursor: Cursor): Map<String, Int> {
    val used = mutableMapOf<String, Int>()
    for (row in view.rows) {
        row.steps.forEachIndexed { index, step ->
            val reached = cursor.complete || row.index < cursor.position.row ||
                (row.index == cursor.position.row && index <= cursor.position.step)
            if (reached) used.merge(step.key, step.count, Int::plus)
        }
    }
    return used
}

fun isValidName(name: String): Boolean =
    name.isNotBlank() && name.length <= 255 && name.none { it.isISOControl() }

enum class BeadState { DONE, CURRENT, AHEAD }

/**
 * Where each bead stands against the saved position, by stored row and place in that row's working
 * order. Beads before the current step are done; once complete, all are.
 */
fun beadStates(rows: List<Row>, state: ProgressState): List<List<BeadState>> {
    val view = PatternView(rows, state.combine)
    val current = view.clamp(state.position)
    val states = rows.map { MutableList(it.beads) { BeadState.DONE } }
    if (state.complete) return states
    for (row in view.rows) {
        val addresses = view.addresses(row.index).iterator()
        row.steps.forEachIndexed { index, step ->
            val here = when {
                row.index < current.row || (row.index == current.row && index < current.step) -> BeadState.DONE
                row.index == current.row && index == current.step -> BeadState.CURRENT
                else -> BeadState.AHEAD
            }
            repeat(step.count) {
                val address = addresses.next()
                states[address.row][address.bead] = here
            }
        }
    }
    return states
}

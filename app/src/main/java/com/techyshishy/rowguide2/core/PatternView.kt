package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Position
import com.techyshishy.rowguide2.model.Row
import com.techyshishy.rowguide2.model.Step
import kotlin.math.abs

/** A row as shown; [index] is the row index that positions use. */
data class ViewRow(val index: Int, val id: Int, val label: String, val steps: List<Step>) {
    val beads: Int get() = steps.sumOf { it.count }
}

/** A bead by stored row and 0-based place in that row's working order. */
data class BeadAddress(val row: Int, val bead: Int)

/**
 * The stored [source] rows as shown with rows 1 and 2 combined or separate.
 *
 * Peyote strings rows 1 and 2 as one strand: its even beads are row 2 in order and its odd
 * beads are row 1 reversed. While combined, position row 0 is that strand, row 1 is unused
 * and later rows keep their indexes.
 */
class PatternView(val source: List<Row>, combine: Boolean) {
    /** Whether the first two rows can be strung as one. */
    val canCombine: Boolean = source.size >= 2 && abs(source[0].beads - source[1].beads) <= 1

    val combined: Boolean = combine && canCombine

    private val strand: List<BeadAddress> = if (!canCombine) {
        emptyList()
    } else {
        val first = source[0].beads
        val second = source[1].beads
        buildList {
            for (i in 0 until maxOf(first, second)) {
                if (i < second) add(BeadAddress(1, i))
                if (i < first) add(BeadAddress(0, first - 1 - i))
            }
        }
    }

    val rows: List<ViewRow> = if (combined) {
        listOf(ViewRow(0, source[0].id, "Rows 1 & 2", strandSteps())) +
            source.drop(2).mapIndexed { i, row -> ViewRow(i + 2, row.id, "Row ${i + 3}", row.steps) }
    } else {
        source.mapIndexed { i, row ->
            val separate = if (i < 2 && source.size >= 2 && !canCombine) " (separate)" else ""
            ViewRow(i, row.id, "Row ${i + 1}$separate", row.steps)
        }
    }

    private fun keys(row: Int): List<String> = source[row].steps.flatMap { step -> List(step.count) { step.key } }

    private fun strandSteps(): List<Step> {
        val keys = listOf(keys(0), keys(1))
        val steps = mutableListOf<Step>()
        for (address in strand) {
            val key = keys[address.row][address.bead]
            val last = steps.lastOrNull()
            if (last != null && last.key == key) {
                steps[steps.lastIndex] = last.copy(count = last.count + 1)
            } else {
                steps += Step(steps.size + 1, 1, key)
            }
        }
        return steps
    }

    /** The row shown for position row index [index]. */
    fun row(index: Int): ViewRow = rows.first { it.index == index }

    /** The nearest position that names a step of this view. */
    fun clamp(position: Position): Position {
        val row = rows.lastOrNull { it.index <= position.row } ?: rows.first()
        return Position(row.index, position.step.coerceIn(0, row.steps.lastIndex))
    }

    /** The beads of the row shown for position row index [index], in the order they are strung. */
    fun addresses(index: Int): List<BeadAddress> =
        if (combined && index == 0) strand else List(source[index].beads) { BeadAddress(index, it) }

    /** The first bead of the step at [position]. */
    fun beadAt(position: Position): BeadAddress {
        val at = clamp(position)
        val before = row(at.row).steps.take(at.step).sumOf { it.count }
        return if (combined && at.row == 0) strand[before] else BeadAddress(at.row, before)
    }

    /** The step holding [address]. */
    fun positionOf(address: BeadAddress): Position {
        val inStrand = combined && address.row < 2
        val row = if (inStrand) row(0) else row(address.row)
        var remaining = if (inStrand) strand.indexOf(address) else address.bead
        val step = row.steps.indexOfFirst { step ->
            remaining -= step.count
            remaining < 0
        }
        return Position(row.index, step)
    }

    /** Where [address] falls in stringing order, for telling which of two places is further on. */
    fun order(address: BeadAddress, strung: Boolean): Pair<Int, Int> =
        if (strung && canCombine && address.row < 2) 0 to strand.indexOf(address) else address.row to address.bead

    companion object {
        /** The step of [to] holding the first bead of the step at [position] in [from]. */
        fun convert(position: Position, from: PatternView, to: PatternView): Position =
            to.positionOf(from.beadAt(position))
    }
}

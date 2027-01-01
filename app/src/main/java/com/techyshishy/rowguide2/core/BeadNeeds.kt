package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Pattern

/** Bead Manager's approximation for Delica 11/0. */
const val BEADS_PER_GRAM = 208

data class BeadNeed(val code: String, val beads: Int, val need: Double, val have: Double, val short: Double)

data class NeedReport(val needs: List<BeadNeed>, val unmatchedKeys: List<String>)

/** [inventory] maps Delica codes to grams on hand. */
fun beadNeeds(pattern: Pattern, inventory: Map<String, Double>): NeedReport {
    val beadsByKey = pattern.rows.flatMap { it.steps }.groupBy { it.key }
        .mapValues { (_, steps) -> steps.sumOf { it.count } }
    val (matched, unmatched) = beadsByKey.keys.partition { pattern.colors[it]?.startsWith("DB") == true }
    val needs = matched.groupBy { pattern.colors.getValue(it) }.map { (code, keys) ->
        val beads = keys.sumOf { beadsByKey.getValue(it) }
        val need = beads.toDouble() / BEADS_PER_GRAM
        val have = inventory[code] ?: 0.0
        BeadNeed(code, beads, need, have, maxOf(0.0, need - have))
    }
    return NeedReport(needs.sortedBy { it.code }, unmatched.sorted())
}

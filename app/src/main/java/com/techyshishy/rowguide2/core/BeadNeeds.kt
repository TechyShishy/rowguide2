package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Pattern

/** Bead Manager's approximation for Delica 11/0. */
const val BEADS_PER_GRAM = 208

data class BeadNeed(val code: String, val beads: Int, val need: Double, val have: Double, val short: Double)

data class NeedReport(val needs: List<BeadNeed>, val unmatchedKeys: List<String>)

/** [inventory] maps Delica codes to grams on hand. */
fun beadNeeds(pattern: Pattern, inventory: Map<String, Double>): NeedReport = TODO()

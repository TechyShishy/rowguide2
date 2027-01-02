package com.techyshishy.rowguide2.core

/**
 * Where next row left from, so that previous row can go back there. It holds only while the beader
 * is where the last row move put them, in the same view; a move made elsewhere drops it.
 */
class RowMemory private constructor(
    private val trail: List<Cursor>,
    private val landed: Cursor?,
    private val combined: Boolean,
) {
    constructor() : this(emptyList(), null, false)

    private fun holds(follower: Follower, here: Cursor) = here == landed && follower.view.combined == combined

    fun next(follower: Follower, here: Cursor): Pair<Cursor, RowMemory> {
        val there = follower.nextRow(here)
        if (there == here) return here to this
        val before = if (holds(follower, here)) trail else emptyList()
        return there to RowMemory(before + here, there, follower.view.combined)
    }

    fun previous(follower: Follower, here: Cursor): Pair<Cursor, RowMemory> {
        if (!holds(follower, here) || trail.isEmpty()) return follower.previousRow(here) to RowMemory()
        val back = trail.last()
        return back to RowMemory(trail.dropLast(1), back, combined)
    }
}

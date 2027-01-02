package com.techyshishy.rowguide2.core

/** Where next row left from, so that previous row can go back there. */
class RowMemory {
    fun next(follower: Follower, here: Cursor): Pair<Cursor, RowMemory> = TODO()
    fun previous(follower: Follower, here: Cursor): Pair<Cursor, RowMemory> = TODO()
}

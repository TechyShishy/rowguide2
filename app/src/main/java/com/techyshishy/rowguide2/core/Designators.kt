package com.techyshishy.rowguide2.core

enum class Side { L, R }

enum class SidePattern { ALTERNATING, CONSTANT }

/** The side to hold the project for the row at position row index [rowIndex]. */
fun designator(rowIndex: Int, start: Side, pattern: SidePattern): Side = TODO()

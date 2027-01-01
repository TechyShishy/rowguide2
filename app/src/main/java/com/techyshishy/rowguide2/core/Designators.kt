package com.techyshishy.rowguide2.core

enum class Side { L, R }

enum class SidePattern { ALTERNATING, CONSTANT }

/**
 * The side to hold the project for the row at position row index [rowIndex]. Rows 1 and 2 are
 * one pass, so both take the starting side.
 */
fun designator(rowIndex: Int, start: Side, pattern: SidePattern): Side = when {
    pattern == SidePattern.CONSTANT || rowIndex < 2 || rowIndex % 2 == 1 -> start
    start == Side.L -> Side.R
    else -> Side.L
}

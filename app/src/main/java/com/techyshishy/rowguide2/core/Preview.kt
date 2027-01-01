package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Row

const val BEAD_WIDTH = 3
private const val BEAD_HEIGHT = 4

/** ARGB pixels, row by row; 0 is blank. */
class PixelImage(val width: Int, val height: Int, val pixels: IntArray) {
    operator fun get(x: Int, y: Int): Int = pixels[y * width + x]
}

/**
 * Draws flat peyote as Bead Manager does: two stored rows make one visual row, the second of
 * each pair is stored right to left and fills the odd columns, dropped by half a bead.
 */
fun renderPreview(rows: List<Row>, argbForKey: (String) -> Int?): PixelImage {
    val width = rows.maxOf { it.beads } * 2 * BEAD_WIDTH
    val height = ((rows.size + 1) / 2) * BEAD_HEIGHT + BEAD_HEIGHT / 2
    val pixels = IntArray(width * height)
    rows.forEachIndexed { index, row ->
        val odd = index % 2 == 1
        val keys = row.steps.flatMap { step -> List(step.count) { step.key } }
        (if (odd) keys.asReversed() else keys).forEachIndexed { bead, key ->
            val argb = argbForKey(key) ?: return@forEachIndexed
            val left = (bead * 2 + if (odd) 1 else 0) * BEAD_WIDTH
            val top = index / 2 * BEAD_HEIGHT + if (odd) BEAD_HEIGHT / 2 else 0
            for (y in top until top + BEAD_HEIGHT) {
                pixels.fill(argb, y * width + left, y * width + left + BEAD_WIDTH)
            }
        }
    }
    return PixelImage(width, height, pixels)
}

fun progressScale(rows: List<Row>): Int = 1

fun renderProgress(
    rows: List<Row>,
    states: List<List<BeadState>>,
    argbForKey: (String) -> Int?,
    scale: Int = progressScale(rows),
): PixelImage = renderPreview(rows, argbForKey)

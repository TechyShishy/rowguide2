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
    val image = PixelImage(width, height, IntArray(width * height))
    forEachBead(rows) { _, _, key, left, top ->
        val argb = argbForKey(key) ?: return@forEachBead
        image.fill(left, top, BEAD_WIDTH, BEAD_HEIGHT, argb)
    }
    return image
}

/** Calls [draw] with each bead's stored row, place in working order, key and top left corner. */
private fun forEachBead(rows: List<Row>, draw: (row: Int, bead: Int, key: String, left: Int, top: Int) -> Unit) {
    rows.forEachIndexed { index, row ->
        val odd = index % 2 == 1
        val keys = row.steps.flatMap { step -> List(step.count) { step.key } }
        keys.forEachIndexed { bead, key ->
            val place = if (odd) keys.lastIndex - bead else bead
            val left = (place * 2 + if (odd) 1 else 0) * BEAD_WIDTH
            val top = index / 2 * BEAD_HEIGHT + if (odd) BEAD_HEIGHT / 2 else 0
            draw(index, bead, key, left, top)
        }
    }
}

private fun PixelImage.fill(left: Int, top: Int, width: Int, height: Int, argb: Int) {
    for (y in top until top + height) pixels.fill(argb, y * this.width + left, y * this.width + left + width)
}

/** The most pixels a progress picture is given to draw its outline finely. */
private const val FINE_PIXELS = 8_000_000L
private const val FINE_SCALE = 4
private const val COARSE_SCALE = 2

/** How many times larger than the finished picture the progress picture is drawn. */
fun progressScale(rows: List<Row>): Int {
    val width = rows.maxOf { it.beads } * 2L * BEAD_WIDTH
    val height = (rows.size + 1) / 2 * BEAD_HEIGHT + BEAD_HEIGHT / 2L
    return if (width * height * FINE_SCALE * FINE_SCALE <= FINE_PIXELS) FINE_SCALE else COARSE_SCALE
}

/** How much of its own color a bead still ahead keeps, and the gray it is then mixed half with. */
private const val AHEAD_SATURATION = 0.15
private const val AHEAD_GRAY = 168

/**
 * Washed out, and pulled toward a light gray so that white and black beads, which have no
 * saturation to lose, change too.
 */
private fun washedOut(argb: Int): Int {
    val red = argb shr 16 and 255
    val green = argb shr 8 and 255
    val blue = argb and 255
    val luminance = 0.299 * red + 0.587 * green + 0.114 * blue
    fun channel(value: Int) = ((luminance + (value - luminance) * AHEAD_SATURATION + AHEAD_GRAY) / 2).toInt()
    return (argb and 0xFF000000.toInt()) or (channel(red) shl 16) or (channel(green) shl 8) or channel(blue)
}

private const val OUTLINE_INNER = 0xFFFFFFFF.toInt()
private const val OUTLINE_OUTER = 0xFF000000.toInt()

/**
 * The picture [scale] times larger with beads still ahead washed out and the current step ringed in
 * white inside black, so the ring shows on any color. While there is a current step, a blank margin
 * of [scale] pixels gives the ring room at the edges. [states] is indexed as [beadStates] gives it.
 */
fun renderProgress(
    rows: List<Row>,
    states: List<List<BeadState>>,
    argbForKey: (String) -> Int?,
    scale: Int = progressScale(rows),
): PixelImage {
    val beadWidth = BEAD_WIDTH * scale
    val beadHeight = BEAD_HEIGHT * scale
    val margin = if (states.any { BeadState.CURRENT in it }) scale else 0
    val width = rows.maxOf { it.beads } * 2 * beadWidth + 2 * margin
    val height = ((rows.size + 1) / 2) * beadHeight + beadHeight / 2 + 2 * margin
    val image = PixelImage(width, height, IntArray(width * height))
    val current = mutableListOf<Triple<Int, Int, Int>>()
    forEachBead(rows) { row, bead, key, x, y ->
        val left = x * scale + margin
        val top = y * scale + margin
        val argb = argbForKey(key)
        when (states[row][bead]) {
            BeadState.CURRENT -> current += Triple(left, top, argb ?: 0)
            BeadState.DONE -> if (argb != null) image.fill(left, top, beadWidth, beadHeight, argb)
            BeadState.AHEAD -> if (argb != null) image.fill(left, top, beadWidth, beadHeight, washedOut(argb))
        }
    }
    // Whole layers at a time, so neighboring beads of the step share one outline.
    for ((reach, color) in listOf(scale to OUTLINE_OUTER, scale / 2 to OUTLINE_INNER)) {
        for ((left, top) in current) {
            image.fill(left - reach, top - reach, beadWidth + 2 * reach, beadHeight + 2 * reach, color)
        }
    }
    for ((left, top, argb) in current) image.fill(left, top, beadWidth, beadHeight, argb)
    return image
}

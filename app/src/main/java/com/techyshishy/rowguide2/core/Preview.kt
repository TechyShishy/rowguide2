package com.techyshishy.rowguide2.core

import com.techyshishy.rowguide2.model.Row

/** ARGB pixels, row by row; 0 is blank. */
class PixelImage(val width: Int, val height: Int, val pixels: IntArray) {
    operator fun get(x: Int, y: Int): Int = pixels[y * width + x]
}

fun renderPreview(rows: List<Row>, argbForKey: (String) -> Int?): PixelImage = TODO()

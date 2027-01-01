package com.techyshishy.rowguide2.core

private val HEX = Regex("#([0-9a-fA-F]{6})([0-9a-fA-F]{2})?")

/** The ARGB value of a color mapping entry: a Delica code or `#rrggbb[aa]`. */
fun argbOf(color: String?, catalogHex: (String) -> String?): Int? {
    val hex = if (color?.startsWith("#") == false) catalogHex(color) else color
    val match = hex?.let(HEX::matchEntire) ?: return null
    val alpha = match.groupValues[2].ifEmpty { "ff" }.toInt(16)
    // A fully transparent color is an empty cell.
    return if (alpha == 0) 0 else (alpha shl 24) or match.groupValues[1].toInt(16)
}

/** The mapping entry for [key]; PXLPXL keys may be colors themselves. */
fun colorFor(key: String, colors: Map<String, String>): String? = colors[key] ?: key.takeIf(HEX::matches)

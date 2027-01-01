package com.techyshishy.rowguide2.core

/** The ARGB value of a color mapping entry: a Delica code or `#rrggbb[aa]`. */
fun argbOf(color: String?, catalogHex: (String) -> String?): Int? = TODO()

/** The mapping entry for [key]; PXLPXL keys may be colors themselves. */
fun colorFor(key: String, colors: Map<String, String>): String? = TODO()

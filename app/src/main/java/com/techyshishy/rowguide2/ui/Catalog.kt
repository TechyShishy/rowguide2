package com.techyshishy.rowguide2.ui

import android.content.Context
import com.techyshishy.rowguide2.core.argbOf
import com.techyshishy.rowguide2.core.colorFor
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class CatalogBead(
    val code: String,
    val hex: String,
    @SerialName("color_group") val colorGroup: List<String> = emptyList(),
    @SerialName("glass_group") val glassGroup: String = "",
    val finish: List<String>? = null,
    val dyed: String = "",
    val galvanized: String = "",
    val plating: String = "",
)

/** The bundled Delica color catalog. */
class Catalog(context: Context) {
    val beads: List<CatalogBead> by lazy {
        val text = context.assets.open("delica-catalog.json").bufferedReader().use { it.readText() }
        Json.decodeFromString<List<CatalogBead>>(text)
    }

    private val byCode by lazy { beads.associateBy { it.code } }

    operator fun get(code: String): CatalogBead? = byCode[code]

    /** The color to draw for [key], or null if it has none. */
    fun argb(key: String, colors: Map<String, String>): Int? = argbOf(colorFor(key, colors)) { byCode[it]?.hex }
}

package com.techyshishy.rowguide2.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.techyshishy.rowguide2.core.MARK_COLOR_NAMES

// The page is a shade off the step pills: darker than them in light mode, lighter in dark.
private val lightPage = Color(0xFFF3EDF7)
private val darkPage = Color(0xFF211F26)
private val light = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    secondary = Color(0xFF475569),
    background = lightPage,
    surface = lightPage,
)
private val dark = darkColorScheme(
    primary = Color(0xFF93C5FD),
    secondary = Color(0xFFCBD5E1),
    background = darkPage,
    surface = darkPage,
)

/** The fill of a step that is neither current, done nor marked. */
val stepPillColor: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFF141218) else Color(0xFFFEF7FF)

/** Mark fills, in the order of [MARK_COLOR_NAMES]. All read with black text. */
private val markColors = listOf(0xFFFDA4AF, 0xFFFCD34D, 0xFFFDE047, 0xFF6EE7B7, 0xFF7DD3FC, 0xFFC4B5FD).map(::Color)

fun markColor(mark: Int): Color = markColors[mark - 1]

fun markName(mark: Int): String = MARK_COLOR_NAMES[mark - 1]

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun RowguideTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) dark else light) {
        // Test tags double as resource ids, so the app can be driven from outside.
        Surface(Modifier.semantics { testTagsAsResourceId = true }, content = content)
    }
}

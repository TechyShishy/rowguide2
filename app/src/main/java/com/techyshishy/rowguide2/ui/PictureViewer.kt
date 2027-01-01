package com.techyshishy.rowguide2.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsPropertyKey
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Where the viewer draws its picture, in the viewer's own pixels; it may reach past the edges. */
val PictureBounds = SemanticsPropertyKey<Rect>("PictureBounds")

/** How wide one bead grows at the closest zoom. */
private val CLOSEST_BEAD = 64.dp

/** Zoom that is always on offer, however large the beads already are when fitted. */
private const val LEAST_MAX_ZOOM = 4f

/**
 * A picture over the whole screen: pinch to zoom, drag to move, double-tap to fit again. Only the
 * close button and Back leave it. [beadWidth] is the width of one bead in the picture's pixels.
 */
@Composable
fun PictureViewer(picture: ImageBitmap, description: String, beadWidth: Int, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    var view by remember { mutableStateOf(Size.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    // How far the picture's center sits from the screen's center.
    var pan by remember { mutableStateOf(Offset.Zero) }
    val closestBead = with(LocalDensity.current) { CLOSEST_BEAD.toPx() }

    fun fit() = min(view.width / picture.width, view.height / picture.height)
    fun drawn(at: Float) = Size(picture.width * fit() * at, picture.height * fit() * at)

    /** Keeps an axis that overflows covering the screen, and one that does not centered. */
    fun held(offset: Offset, at: Float): Offset {
        val x = max(0f, (drawn(at).width - view.width) / 2)
        val y = max(0f, (drawn(at).height - view.height) / 2)
        return Offset(offset.x.coerceIn(-x, x), offset.y.coerceIn(-y, y))
    }

    // A change of screen size can leave the last position out of bounds.
    fun bounds(): Rect {
        val size = drawn(zoom)
        val center = Offset(view.width / 2, view.height / 2) + held(pan, zoom)
        return Rect(center - Offset(size.width / 2, size.height / 2), size)
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier.fillMaxSize()
                .clipToBounds()
                .onSizeChanged { view = it.toSize() }
                .testTag("viewer")
                .semantics {
                    contentDescription = description
                    this[PictureBounds] = bounds()
                }
                .pointerInput(picture) {
                    detectTransformGestures { centroid, drag, factor, _ ->
                        val closest = max(LEAST_MAX_ZOOM, closestBead / (beadWidth * fit()))
                        val next = (zoom * factor).coerceIn(1f, closest)
                        // The point under the fingers stays under them.
                        val from = centroid - Offset(view.width / 2, view.height / 2)
                        pan = held(from - (from - pan) * (next / zoom) + drag, next)
                        zoom = next
                    }
                }
                .pointerInput(picture) {
                    detectTapGestures(
                        onDoubleTap = {
                            zoom = 1f
                            pan = Offset.Zero
                        },
                    )
                },
        ) {
            val at = bounds()
            drawImage(
                picture,
                dstOffset = IntOffset(at.left.roundToInt(), at.top.roundToInt()),
                dstSize = IntSize(at.width.roundToInt(), at.height.roundToInt()),
                filterQuality = FilterQuality.None,
            )
        }
        FilledIconButton(onClose, Modifier.align(Alignment.TopEnd).padding(16.dp).testTag("close-viewer")) {
            Icon(Icons.Default.Close, "Close")
        }
    }
}

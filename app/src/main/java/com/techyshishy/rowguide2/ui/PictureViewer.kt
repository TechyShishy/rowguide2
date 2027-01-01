package com.techyshishy.rowguide2.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsPropertyKey

/** Where the viewer draws its picture, in the viewer's own pixels; it may reach past the edges. */
val PictureBounds = SemanticsPropertyKey<Rect>("PictureBounds")

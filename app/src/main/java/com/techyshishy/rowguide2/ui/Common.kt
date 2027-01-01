package com.techyshishy.rowguide2.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.techyshishy.rowguide2.core.renderPreview
import com.techyshishy.rowguide2.model.Pattern

@Composable
fun BackButton(onClick: () -> Unit) {
    IconButton(onClick, Modifier.testTag("back")) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
}

/** A bead color; a hatched-looking empty outline when the key has none. */
@Composable
fun Swatch(argb: Int?, size: Dp = 14.dp) {
    val shape = RoundedCornerShape(3.dp)
    Box(
        Modifier.size(size).clip(shape)
            .background(if (argb == null) Color.Transparent else Color(argb))
            .border(1.dp, MaterialTheme.colorScheme.outline, shape),
    )
}

@Composable
fun Confirm(title: String, text: String, action: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onConfirm()
                },
                modifier = Modifier.testTag("confirm"),
            ) { Text(action) }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun InfoDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { content() } },
        confirmButton = { TextButton(onDismiss) { Text("Close") } },
    )
}

/** The whole row toggles, so the switch is read out with its label. */
@Composable
fun SwitchRow(label: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = 48.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .testTag("switch:$label"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, Modifier.weight(1f).padding(end = 12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

const val PICTURE_DESCRIPTION = "Picture of the pattern"

/** The pattern drawn from its rows, one pixel block per bead. */
@Composable
fun rememberPatternBitmap(pattern: Pattern, catalog: Catalog): ImageBitmap =
    remember(pattern) {
        val image = renderPreview(pattern.rows) { catalog.argb(it, pattern.colors) }
        android.graphics.Bitmap.createBitmap(
            image.pixels,
            image.width,
            image.height,
            android.graphics.Bitmap.Config.ARGB_8888,
        ).asImageBitmap()
    }

@Composable
fun PatternPicture(picture: ImageBitmap, modifier: Modifier = Modifier) {
    Image(
        picture,
        PICTURE_DESCRIPTION,
        modifier.testTag("picture"),
        contentScale = ContentScale.Fit,
        filterQuality = FilterQuality.None,
    )
}

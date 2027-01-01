package com.techyshishy.rowguide2.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.data.ProgressConflict
import com.techyshishy.rowguide2.model.ProgressState
import com.techyshishy.rowguide2.model.Row

private fun place(rows: List<Row>, state: ProgressState): String {
    if (state.complete) return "complete"
    val view = PatternView(rows, state.combine)
    val position = view.clamp(state.position)
    return "${view.row(position.row).label}, step ${position.step + 1}"
}

/** Asked when keeping the newest change would move a position backwards. */
@Composable
fun ConflictDialog(rows: List<Row>, conflict: ProgressConflict, onKeepThis: () -> Unit, onKeepOther: () -> Unit) {
    AlertDialog(
        // A choice is required: neither position is dropped silently.
        onDismissRequest = {},
        title = { Text("Which position should be kept?") },
        text = {
            Text(
                "This device is at ${place(rows, conflict.thisDevice)}.\n" +
                    "Another device is at ${place(rows, conflict.otherDevice)}.",
                Modifier.testTag("conflict"),
            )
        },
        confirmButton = {
            TextButton(onKeepThis, Modifier.testTag("keep-this")) { Text("Keep this device's") }
        },
        dismissButton = {
            TextButton(onKeepOther, Modifier.testTag("keep-other")) { Text("Use the other") }
        },
    )
}

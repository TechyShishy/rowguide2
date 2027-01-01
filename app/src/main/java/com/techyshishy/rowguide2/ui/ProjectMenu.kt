package com.techyshishy.rowguide2.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.core.Side
import com.techyshishy.rowguide2.core.SidePattern
import com.techyshishy.rowguide2.core.isValidName
import com.techyshishy.rowguide2.core.toggleCombine
import com.techyshishy.rowguide2.data.Project
import com.techyshishy.rowguide2.data.ProjectOptions
import com.techyshishy.rowguide2.data.ProjectSource
import com.techyshishy.rowguide2.data.exportToDownloads
import com.techyshishy.rowguide2.model.Marks
import com.techyshishy.rowguide2.model.ProgressState

private enum class Dialog { OPTIONS, RENAME, DELETE, RESET, CLEAR_MARKS }

@Composable
fun ProjectMenu(
    model: AppViewModel,
    project: Project,
    view: PatternView,
    state: ProgressState,
    open: Boolean,
    onClose: () -> Unit,
) {
    var dialog by remember { mutableStateOf<Dialog?>(null) }
    val context = LocalContext.current
    val services = model.services
    val local = project.source == ProjectSource.LOCAL

    fun export() = model.run {
        val file = services.projects.export(project.id)
        exportToDownloads(context, file)
        model.show("Saved ${file.name} to Downloads.")
    }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) export() else model.show("Exporting needs permission to save to Downloads.")
    }

    DropdownMenu(open, onClose) {
        @Composable
        fun item(tag: String, label: String, action: () -> Unit) = DropdownMenuItem(
            text = { Text(label) },
            onClick = {
                onClose()
                action()
            },
            modifier = Modifier.testTag(tag),
        )
        item("options", "Project options") { dialog = Dialog.OPTIONS }
        item("details", "Details") { model.open(Screen(ScreenKind.DETAILS, project.id)) }
        item("colors", "Colors and beads") { model.open(Screen(ScreenKind.COLORS, project.id)) }
        item("export", "Export to Downloads") {
            val needsPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
                context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
            if (needsPermission) permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) else export()
        }
        item("reset", "Reset position") { dialog = Dialog.RESET }
        item("clear-marks", "Clear all marks") { dialog = Dialog.CLEAR_MARKS }
        if (local) {
            item("rename", "Rename") { dialog = Dialog.RENAME }
            item("delete", "Delete") { dialog = Dialog.DELETE }
        }
    }

    val close = { dialog = null }
    when (dialog) {
        Dialog.OPTIONS -> OptionsDialog(model, project, view, close)
        Dialog.RENAME -> RenameDialog(project.name, { model.run { services.projects.rename(project.id, it) } }, close)
        Dialog.DELETE -> Confirm(
            "Delete ${project.name}?",
            "The pattern, its position and its marks are removed from this device.",
            "Delete",
            onConfirm = {
                model.run {
                    model.back()
                    services.projects.delete(project.id)
                }
            },
            onDismiss = close,
        )
        Dialog.RESET -> Confirm(
            "Reset position?",
            "Go back to row 1, step 1. Marks stay.",
            "Reset",
            onConfirm = { model.change(project.id) { it.copy(position = view.clamp(ProgressState().position), complete = false) } },
            onDismiss = close,
        )
        Dialog.CLEAR_MARKS -> Confirm(
            "Clear all marks?",
            "Every row and step mark in this project is removed.",
            "Clear",
            onConfirm = { model.change(project.id) { it.copy(marks = Marks(), combinedMarks = Marks()) } },
            onDismiss = close,
        )
        null -> Unit
    }
}

@Composable
private fun RenameDialog(name: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf(name) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename project") },
        text = {
            OutlinedTextField(
                text,
                { text = it },
                Modifier.testTag("name"),
                label = { Text("Name") },
                singleLine = true,
                isError = !isValidName(text),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onRename(text)
                    onDismiss()
                },
                enabled = isValidName(text),
                modifier = Modifier.testTag("confirm"),
            ) { Text("Rename") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

/** The per-project choices: combined rows and side designators. */
@Composable
private fun OptionsDialog(model: AppViewModel, project: Project, view: PatternView, onDismiss: () -> Unit) {
    val settings = model.services.settings
    val options by remember(project.id) { settings.options(project.id) }.collectAsStateWithLifecycle(ProjectOptions())
    val save = { changed: ProjectOptions -> model.run { settings.saveOptions(project.id, changed) } }
    InfoDialog("Project options", onDismiss) {
        Column {
            SwitchRow("Combine rows 1 & 2", view.combined, enabled = view.canCombine) {
                model.change(project.id) { toggleCombine(project.pattern.rows, it) }
            }
            if (!view.canCombine) Text("Rows 1 and 2 differ by more than one bead, so they stay separate.")
            SwitchRow("Show L/R", options.designators) { save(options.copy(designators = it)) }
            if (options.designators) {
                SwitchRow("Start on the right", options.startSide == Side.R) {
                    save(options.copy(startSide = if (it) Side.R else Side.L))
                }
                SwitchRow("Same side every row", options.sidePattern == SidePattern.CONSTANT) {
                    save(options.copy(sidePattern = if (it) SidePattern.CONSTANT else SidePattern.ALTERNATING))
                }
            }
        }
    }
}

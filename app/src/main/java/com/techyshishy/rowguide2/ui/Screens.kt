package com.techyshishy.rowguide2.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun RowguideScreens(model: AppViewModel) {
    val screens by model.screens.collectAsStateWithLifecycle()
    val message by model.message.collectAsStateWithLifecycle()
    val screen = Screen.restore(screens.last())
    val holder = rememberSaveableStateHolder()

    BackHandler(enabled = screens.size > 1) { model.back() }
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        holder.SaveableStateProvider(screens.last()) {
            when (screen.kind) {
                ScreenKind.LIST -> ProjectListScreen(model)
                ScreenKind.FOLLOW -> FollowScreen(model, screen.projectId)
                ScreenKind.DETAILS -> DetailsScreen(model, screen.projectId)
                ScreenKind.COLORS -> ColorsScreen(model, screen.projectId)
                ScreenKind.SETTINGS -> SettingsScreen(model)
            }
        }
    }
    message?.let {
        AlertDialog(
            onDismissRequest = model::dismissMessage,
            text = { Text(it, Modifier.testTag("message")) },
            confirmButton = {
                TextButton(model::dismissMessage, Modifier.testTag("dismiss-message")) { Text("OK") }
            },
        )
    }
}

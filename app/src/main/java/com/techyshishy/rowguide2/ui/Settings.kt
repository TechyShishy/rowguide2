package com.techyshishy.rowguide2.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.techyshishy.rowguide2.data.Settings

private const val PRIVACY_URL = "https://techyshishy.github.io/rowguide-v2/privacy"

@Composable
fun SettingsScreen(model: AppViewModel) {
    val settings by model.settings.collectAsStateWithLifecycle()
    val services = model.services
    val change = { change: (Settings) -> Settings -> model.run { services.settings.update(change) } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(model::back)
            Text("Settings", style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.widthIn(max = 640.dp).padding(16.dp)) {
            val current = settings ?: return@Column
            SwitchRow("Mark first and last use of each color", current.firstLastMarkers) { on ->
                change { it.copy(firstLastMarkers = on) }
            }
            SwitchRow("Enlarge the current step", current.zoomCurrent) { on -> change { it.copy(zoomCurrent = on) } }
            Stepper("Steps for back and forward", "jump", current.jumpSize, Settings.JUMP_SIZES) { n ->
                change { it.copy(jumpSize = n) }
            }
            Stepper("Scroll offset (top row, relative to current)", "scroll", current.scrollOffset, Settings.SCROLL_OFFSETS) { n ->
                change { it.copy(scrollOffset = n) }
            }
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            Account(model)
            HorizontalDivider(Modifier.padding(vertical = 16.dp))
            About()
        }
    }
}

@Composable
private fun Stepper(label: String, tag: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        IconButton({ onChange(value - 1) }, Modifier.testTag("$tag-less"), enabled = value > range.first) {
            Icon(Icons.Filled.Remove, "Decrease: $label")
        }
        Text("$value", Modifier.testTag("$tag-value"))
        IconButton({ onChange(value + 1) }, Modifier.testTag("$tag-more"), enabled = value < range.last) {
            Icon(Icons.Filled.Add, "Increase: $label")
        }
    }
}

@Composable
private fun Account(model: AppViewModel) {
    val account = model.services.account
    val user by remember { account.userId }.collectAsStateWithLifecycle(null)
    val context = LocalContext.current
    var deleting by remember { mutableStateOf(false) }

    Text("Bead Manager account", style = MaterialTheme.typography.titleMedium)
    if (!model.cloudConfigured) {
        Text("This build has no cloud configuration, so signing in is unavailable.")
    } else if (user == null) {
        Text("Sign in with the Google account you use in Bead Manager to follow its projects.")
        Button(
            onClick = { model.run { account.signInWithGoogleIdToken(googleIdToken(context)) } },
            modifier = Modifier.testTag("sign-in"),
        ) { Text("Sign in with Google") }
    } else {
        Text("Signed in.")
        Row {
            OutlinedButton({ model.run { account.signOut() } }, Modifier.padding(end = 12.dp).testTag("sign-out")) {
                Text("Sign out")
            }
            OutlinedButton({ deleting = true }, Modifier.testTag("delete-account")) { Text("Delete account") }
        }
    }
    if (deleting) {
        Confirm(
            "Delete your account?",
            "This permanently deletes the account you share with Bead Manager: its bead inventory, " +
                "projects with their patterns and progress, orders, pins, favorites, preferences, " +
                "stored images and the sign-in itself. Projects you imported into Rowguide stay on " +
                "this device. This cannot be undone.",
            "Delete everything",
            onConfirm = {
                model.run {
                    account.deleteAccount(googleIdToken(context))
                    model.show("Your account and its data have been deleted.")
                }
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun About() {
    val links = LocalUriHandler.current
    Text("About", style = MaterialTheme.typography.titleMedium)
    Text(
        "Rowguide is released under the MIT license. Bead color information describes Miyuki Delica " +
            "beads and comes from Miyuki's public directory. Miyuki and Delica are trademarks of " +
            "Miyuki Co., Ltd. Rowguide is not affiliated with or endorsed by Miyuki.",
    )
    TextButton({ links.openUri(PRIVACY_URL) }) { Text("Privacy policy") }
}

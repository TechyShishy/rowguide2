package com.techyshishy.rowguide2.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.techyshishy.rowguide2.data.ProjectSource
import com.techyshishy.rowguide2.data.ProjectSummary

private enum class Sort(val label: String, val order: Comparator<ProjectSummary>) {
    NAME("Name", compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }),
    ADDED("Date added", compareByDescending { it.addedAt }),
    ROWS("Row count", compareByDescending { it.rowCount }),
    COLORS("Color count", compareByDescending { it.colorCount }),
}

@Composable
fun ProjectListScreen(model: AppViewModel) {
    val projects by remember { model.services.projects.projects() }.collectAsStateWithLifecycle(null)
    var sort by rememberSaveable { mutableStateOf(Sort.NAME) }
    var sorting by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(model::import)
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Rowguide", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            Button(onClick = { picker.launch(arrayOf("*/*")) }, modifier = Modifier.testTag("import")) {
                Icon(Icons.Filled.FileOpen, null, Modifier.padding(end = 8.dp))
                Text("Import")
            }
            Box {
                IconButton({ sorting = true }, Modifier.testTag("sort")) {
                    Icon(Icons.AutoMirrored.Filled.Sort, "Sort projects")
                }
                DropdownMenu(sorting, { sorting = false }) {
                    for (option in Sort.entries) {
                        DropdownMenuItem(
                            text = { Text(if (option == sort) "✓ ${option.label}" else option.label) },
                            onClick = {
                                sort = option
                                sorting = false
                            },
                        )
                    }
                }
            }
            IconButton({ model.open(Screen(ScreenKind.SETTINGS)) }, Modifier.testTag("settings")) {
                Icon(Icons.Filled.Settings, "Settings and account")
            }
        }
        val list = projects ?: return@Column
        if (list.isEmpty()) {
            Text(
                "No projects yet. Tap Import to open a .rgp pattern file, or sign in under Settings " +
                    "to see your shared projects.",
                Modifier.padding(24.dp),
            )
        }
        LazyColumn(Modifier.fillMaxSize().testTag("project-list"), verticalArrangement = Arrangement.Top) {
            items(list.sortedWith(sort.order), key = { it.id }) { project ->
                val shared = project.source == ProjectSource.BEAD_MANAGER
                ListItem(
                    headlineContent = { Text(project.name) },
                    supportingContent = {
                        val origin = if (shared) "Bead Manager" else "On this device"
                        Text("$origin · ${project.rowCount} rows · ${project.colorCount} colors")
                    },
                    trailingContent = {
                        IconButton({ model.open(Screen(ScreenKind.DETAILS, project.id)) }) {
                            Icon(Icons.Filled.Info, "Details of ${project.name}")
                        }
                    },
                    modifier = Modifier.testTag("project:${project.name}")
                        .clickable { model.openProject(project.id) },
                )
                HorizontalDivider()
            }
        }
    }
}

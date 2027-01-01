package com.techyshishy.rowguide2.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.techyshishy.rowguide2.core.PatternView

@Composable
fun DetailsScreen(model: AppViewModel, projectId: String) {
    val project by remember(projectId) { model.services.projects.observe(projectId) }.collectAsStateWithLifecycle(null)
    val state by remember(projectId) { model.services.projects.progress(projectId) }.collectAsStateWithLifecycle(null)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(model::back)
            Text(project?.name.orEmpty(), style = MaterialTheme.typography.titleLarge)
        }
        val shown = project ?: return@Column
        val rows = shown.pattern.rows
        Column(Modifier.padding(16.dp)) {
            Text("Rows: ${rows.size}")
            Text("Widest row: ${rows.maxOf { it.beads }} beads")
            Text("Total beads: ${rows.sumOf { it.beads }}")
            Text("Colors: ${rows.flatMap { it.steps }.distinctBy { it.key }.size}")
            state?.let {
                val view = PatternView(rows, it.combine)
                val position = view.clamp(it.position)
                Text(
                    if (it.complete) {
                        "Saved position: complete"
                    } else {
                        "Saved position: ${view.row(position.row).label}, step ${position.step + 1}"
                    },
                )
            }
            PatternPicture(shown.pattern, model.catalog, Modifier.fillMaxWidth().heightIn(max = 420.dp).padding(vertical = 16.dp))
            Row {
                Button({ model.openProject(shown.id) }, Modifier.padding(end = 12.dp)) { Text("Follow") }
                OutlinedButton({ model.open(Screen(ScreenKind.COLORS, shown.id)) }) { Text("Colors and beads") }
            }
        }
    }
}

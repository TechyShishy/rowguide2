package com.techyshishy.rowguide2.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.techyshishy.rowguide2.core.BEAD_WIDTH
import com.techyshishy.rowguide2.core.PatternView

@Composable
fun DetailsScreen(model: AppViewModel, projectId: String) {
    val project by remember(projectId) { model.services.projects.observe(projectId) }.collectAsStateWithLifecycle(null)
    val state by remember(projectId) { model.services.projects.progress(projectId) }.collectAsStateWithLifecycle(null)
    val scroll = rememberScrollState()
    var viewing by rememberSaveable { mutableStateOf(false) }
    val picture = project?.let { rememberPatternBitmap(it.pattern, model.catalog) }
    if (viewing && picture != null) {
        PictureViewer(picture, PICTURE_DESCRIPTION, BEAD_WIDTH) { viewing = false }
        return
    }
    Column(Modifier.fillMaxSize().verticalScroll(scroll)) {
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
            picture?.let {
                PatternPicture(
                    it,
                    Modifier.fillMaxWidth().height(420.dp).padding(vertical = 16.dp)
                        .clickable(onClickLabel = "Enlarge") { viewing = true },
                )
            }
            Row {
                Button({ model.openProject(shown.id) }, Modifier.padding(end = 12.dp)) { Text("Follow") }
                OutlinedButton({ model.open(Screen(ScreenKind.COLORS, shown.id)) }) { Text("Colors and beads") }
            }
        }
    }
}

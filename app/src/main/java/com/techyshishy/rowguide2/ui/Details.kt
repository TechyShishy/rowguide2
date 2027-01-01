package com.techyshishy.rowguide2.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.techyshishy.rowguide2.core.BEAD_WIDTH
import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.core.beadStates
import com.techyshishy.rowguide2.core.progressScale

private enum class Shown { FINISHED, PROGRESS }

/** The narrowest a picture gets beside the other one before the two stack. */
private val LEAST_PICTURE_WIDTH = 300.dp

/** The finished piece and the progress so far, side by side where both fit. */
@Composable
private fun Pictures(finished: ImageBitmap?, progress: ImageBitmap?, onOpen: (Shown) -> Unit) {
    @Composable
    fun Labelled(label: String, shown: Shown, picture: ImageBitmap?, modifier: Modifier) {
        Column(modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.titleMedium)
            val size = Modifier.fillMaxWidth().height(380.dp).padding(8.dp)
            if (picture == null) {
                Spacer(size)
            } else {
                PatternPicture(
                    picture,
                    size.clickable(onClickLabel = "Enlarge") { onOpen(shown) },
                    if (shown == Shown.FINISHED) PICTURE_DESCRIPTION else PROGRESS_DESCRIPTION,
                    if (shown == Shown.FINISHED) "picture" else "progress-picture",
                )
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= LEAST_PICTURE_WIDTH * 2) {
            Row {
                Labelled("Finished", Shown.FINISHED, finished, Modifier.weight(1f))
                Labelled("Progress", Shown.PROGRESS, progress, Modifier.weight(1f))
            }
        } else {
            Column {
                Labelled("Finished", Shown.FINISHED, finished, Modifier)
                Labelled("Progress", Shown.PROGRESS, progress, Modifier)
            }
        }
    }
}

@Composable
fun DetailsScreen(model: AppViewModel, projectId: String) {
    val project by remember(projectId) { model.services.projects.observe(projectId) }.collectAsStateWithLifecycle(null)
    val state by remember(projectId) { model.services.projects.progress(projectId) }.collectAsStateWithLifecycle(null)
    val scroll = rememberScrollState()
    var viewing by rememberSaveable { mutableStateOf<Shown?>(null) }
    val picture = project?.let { rememberPatternBitmap(it.pattern, model.catalog) }
    val progress = project?.let { shown ->
        val rows = shown.pattern.rows
        state?.let { saved ->
            val states = remember(rows, saved) { beadStates(rows, saved) }
            rememberProgressBitmap(shown.pattern, model.catalog, states)
        }
    }
    val close = { viewing = null }
    if (viewing == Shown.FINISHED && picture != null) {
        PictureViewer(picture, PICTURE_DESCRIPTION, BEAD_WIDTH, close)
        return
    }
    val shownRows = project?.pattern?.rows
    if (viewing == Shown.PROGRESS && progress != null && shownRows != null) {
        PictureViewer(progress, PROGRESS_DESCRIPTION, BEAD_WIDTH * progressScale(shownRows), close)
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
            Pictures(picture, progress) { viewing = it }
            Row {
                Button({ model.openProject(shown.id) }, Modifier.padding(end = 12.dp)) { Text("Follow") }
                OutlinedButton({ model.open(Screen(ScreenKind.COLORS, shown.id)) }) { Text("Colors and beads") }
            }
        }
    }
}

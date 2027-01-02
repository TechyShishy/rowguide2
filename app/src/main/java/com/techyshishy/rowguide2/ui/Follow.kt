package com.techyshishy.rowguide2.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.techyshishy.rowguide2.core.ColorStat
import com.techyshishy.rowguide2.core.Cursor
import com.techyshishy.rowguide2.core.Follower
import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.core.StepRef
import com.techyshishy.rowguide2.core.ViewRow
import com.techyshishy.rowguide2.core.colorStats
import com.techyshishy.rowguide2.core.designator
import com.techyshishy.rowguide2.core.rowMark
import com.techyshishy.rowguide2.core.stepMark
import com.techyshishy.rowguide2.core.toggleRowMark
import com.techyshishy.rowguide2.core.toggleStepMark
import com.techyshishy.rowguide2.data.Project
import com.techyshishy.rowguide2.data.ProjectOptions
import com.techyshishy.rowguide2.data.Settings
import com.techyshishy.rowguide2.model.ProgressState

@Composable
fun FollowScreen(model: AppViewModel, projectId: String) {
    val services = model.services
    val project by remember(projectId) { services.projects.observe(projectId) }.collectAsStateWithLifecycle(Loading)
    val state by remember(projectId) { services.projects.progress(projectId) }.collectAsStateWithLifecycle(null)
    val options by remember(projectId) { services.settings.options(projectId) }.collectAsStateWithLifecycle(null)
    val conflict by remember(projectId) { services.projects.conflict(projectId) }.collectAsStateWithLifecycle(null)
    val settings by model.settings.collectAsStateWithLifecycle()

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val shown = project
    if (shown === Loading) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(model::back)
            // A shared pattern never read on this device needs a connection the first time.
            Text("Waiting for the pattern…")
        }
        return
    }
    if (shown !is Project) {
        Column {
            BackButton(model::back)
            Text("This project is not available any more.", Modifier.padding(24.dp))
        }
        return
    }
    val progress = state ?: return
    val chosen = options ?: return
    val global = settings ?: return

    Following(model, shown, progress, chosen, global)

    conflict?.let {
        ConflictDialog(
            rows = shown.pattern.rows,
            conflict = it,
            onKeepThis = { model.run { services.projects.resolveConflict(projectId, true) } },
            onKeepOther = { model.run { services.projects.resolveConflict(projectId, false) } },
        )
    }
}

/** Marks a project that has not been read yet. */
private object Loading

@Composable
private fun Following(
    model: AppViewModel,
    project: Project,
    state: ProgressState,
    options: ProjectOptions,
    settings: Settings,
) {
    val rows = project.pattern.rows
    val view = remember(rows, state.combine) { PatternView(rows, state.combine) }
    val follower = remember(view) { Follower(view) }
    val cursor = Cursor(view.clamp(state.position), state.complete)
    val counts = follower.counts(cursor)
    val markers = remember(view, settings.firstLastMarkers) {
        if (settings.firstLastMarkers) colorStats(view) else emptyList()
    }
    val marking by model.marking.collectAsStateWithLifecycle()
    val markChoice by model.markChoice.collectAsStateWithLifecycle()
    val markMode = if (marking) markChoice else 0
    val currentRow = view.rows.indexOfFirst { it.index == cursor.position.row }
    // Rows the beader opened or closed by hand, by row index.
    val opened = remember(view) { mutableStateMapOf<Int, Boolean>() }
    val list = rememberLazyListState()

    // Scrolls only when the current row changes, so it never fights the beader's own scrolling.
    LaunchedEffect(currentRow, settings.scrollOffset) {
        list.scrollToItem((currentRow + settings.scrollOffset).coerceAtLeast(0))
    }

    Column(Modifier.fillMaxSize()) {
        TopLine(model, project, view, state)
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Rows ${counts.rowsDone} / ${counts.rowsTotal} · ${counts.percent}% of beads",
                Modifier.testTag("progress"),
            )
            Spacer(Modifier.width(16.dp))
            LinearProgressIndicator(progress = { counts.percent / 100f }, modifier = Modifier.weight(1f))
            if (state.complete) {
                Text(
                    "Complete",
                    Modifier.padding(start = 16.dp).testTag("complete"),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth().testTag("rows"), state = list) {
            itemsIndexed(view.rows, key = { _, row -> row.index }) { number, row ->
                val isCurrent = number == currentRow
                val done = state.complete || number < currentRow
                val expanded = opened[row.index] ?: isCurrent
                val rowMark = state.rowMark(view, row.index)
                val side = if (options.designators) {
                    designator(row.index, options.startSide, options.sidePattern)
                } else {
                    null
                }
                RowHeader(row, side?.name, rowMark, done, expanded) {
                    if (markMode == 0) {
                        opened[row.index] = !expanded
                    } else {
                        model.change(project.id) { it.toggleRowMark(view, row.index, markMode) }
                    }
                }
                if (expanded) {
                    Steps(
                        model = model,
                        project = project,
                        row = row,
                        view = view,
                        state = state,
                        currentStep = if (isCurrent) cursor.position.step else null,
                        done = done,
                        markers = markers,
                        zoom = settings.zoomCurrent,
                        markMode = markMode,
                    )
                }
            }
        }
        ControlBar(model, project, settings.jumpSize, counts.runningBeads, counts.rowBeads)
    }
}

@Composable
private fun TopLine(model: AppViewModel, project: Project, view: PatternView, state: ProgressState) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        BackButton(model::back)
        Text(
            project.name,
            Modifier.weight(1f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
        )
        MarkButton(model)
        Box {
            IconButton({ menu = true }, Modifier.testTag("menu")) { Icon(Icons.Filled.MoreVert, "Project menu") }
            ProjectMenu(model, project, view, state, menu) { menu = false }
        }
    }
}

/** Filled with the mark color: the switch inside turns marking on, a tap elsewhere changes the color. */
@Composable
private fun MarkButton(model: AppViewModel) {
    val marking by model.marking.collectAsStateWithLifecycle()
    val choice by model.markChoice.collectAsStateWithLifecycle()
    // Faded while off, where the theme's own ink stays readable in light and dark.
    val fill = markColor(choice).let { if (marking) it else it.copy(alpha = 0.3f) }
    val ink = if (marking) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant
    Surface(color = fill, contentColor = ink, shape = RoundedCornerShape(24.dp)) {
        Row(
            Modifier
                .clickable(enabled = marking, onClickLabel = "Next color", role = Role.Button) {
                    model.nextMarkColor()
                }
                .testTag("mark-mode")
                .heightIn(min = 48.dp)
                .padding(start = 16.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Brush, null, Modifier.padding(end = 6.dp))
            // Wide enough for any color name, so the button holds still while cycling.
            Text(
                "Mark: ${markName(choice)}",
                Modifier.widthIn(min = 112.dp).padding(end = 12.dp),
                style = MaterialTheme.typography.labelLarge,
            )
            Switch(
                checked = marking,
                onCheckedChange = model::setMarking,
                modifier = Modifier.testTag("mark-switch").semantics { contentDescription = "Marking" },
                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color.Black),
            )
        }
    }
}

@Composable
private fun RowHeader(
    row: ViewRow,
    side: String?,
    mark: Int,
    done: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val description = listOfNotNull(
        row.label,
        side?.let { if (it == "L") "hold left" else "hold right" },
        "${row.beads} beads",
        if (done) "done" else null,
        if (mark != 0) "marked ${markName(mark)}" else null,
        if (expanded) "open" else "closed",
    ).joinToString(", ")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .background(if (mark != 0) markColor(mark) else Color.Transparent)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description }
            .testTag("row:${row.index}")
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (mark != 0) Color.Black else MaterialTheme.colorScheme.onSurface
        val faded = Modifier.alpha(if (done && mark == 0) 0.55f else 1f)
        Text(
            listOfNotNull(if (done) "✓" else null, row.label, side?.let { "($it)" }).joinToString(" "),
            faded.weight(1f),
            color = color,
            fontWeight = FontWeight.SemiBold,
        )
        if (mark != 0) Text(markName(mark), Modifier.padding(end = 12.dp), color = color)
        Text("${row.beads} beads", faded, color = color)
        Icon(
            if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
            null,
            tint = color,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun Steps(
    model: AppViewModel,
    project: Project,
    row: ViewRow,
    view: PatternView,
    state: ProgressState,
    currentStep: Int?,
    done: Boolean,
    markers: List<ColorStat>,
    zoom: Boolean,
    markMode: Int,
) {
    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        row.steps.forEachIndexed { index, step ->
            val current = index == currentStep
            val completed = done || (currentStep != null && index < currentStep)
            val mark = state.stepMark(view, row.index, step.id)
            val here = StepRef(row.index, index)
            val first = markers.any { it.key == step.key && it.first == here }
            val last = markers.any { it.key == step.key && it.last == here }
            val enlarged = zoom && currentStep != null && index in currentStep - 2..currentStep
            val requester = remember { BringIntoViewRequester() }
            if (current) LaunchedEffect(currentStep) { requester.bringIntoView() }

            val scheme = MaterialTheme.colorScheme
            val pill = stepPillColor
            val fill = when {
                mark != 0 -> markColor(mark)
                current -> scheme.primary
                completed -> scheme.surfaceVariant
                else -> pill
            }
            val ink = when {
                mark != 0 -> Color.Black
                current -> scheme.onPrimary
                completed -> scheme.onSurfaceVariant.copy(alpha = 0.7f)
                else -> scheme.onSurface
            }
            val description = listOfNotNull(
                "Step ${index + 1}, ${step.count} of color ${step.key}",
                if (current) "current" else null,
                if (completed) "done" else null,
                if (mark != 0) "marked ${markName(mark)}" else null,
                if (first) "first appearance" else null,
                if (last) "last appearance" else null,
            ).joinToString(", ")
            val text = if (enlarged) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium

            Surface(
                color = fill,
                contentColor = ink,
                // A pill: fully round ends set neighboring steps apart.
                shape = RoundedCornerShape(percent = 50),
                border = if (current) BorderStroke(4.dp, scheme.onSurface) else BorderStroke(1.dp, scheme.outline),
                modifier = Modifier
                    .bringIntoViewRequester(requester)
                    .clickable {
                        if (markMode == 0) {
                            model.move(project) { Cursor(com.techyshishy.rowguide2.model.Position(row.index, index)) }
                        } else {
                            model.change(project.id) { it.toggleStepMark(view, row.index, step.id, markMode) }
                        }
                    }
                    .semantics {
                        contentDescription = description
                        selected = current
                    }
                    .testTag("step:${row.index}:$index"),
            ) {
                Row(
                    Modifier.heightIn(min = 48.dp).padding(horizontal = if (enlarged) 22.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (first) Text("▶", style = MaterialTheme.typography.labelMedium)
                    Text(
                        "(${step.count})${step.key}",
                        style = text,
                        fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                    )
                    Swatch(model.catalog.argb(step.key, project.pattern.colors), if (enlarged) 28.dp else 16.dp)
                    if (mark != 0) Text(markName(mark), style = MaterialTheme.typography.labelSmall)
                    if (last) Text("■", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun ControlBar(model: AppViewModel, project: Project, jump: Int, running: Int, total: Int) {
    Surface(tonalElevation = 3.dp) {
        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val button = Modifier.weight(1f).heightIn(min = 64.dp)
            Control("prev-row", "Previous row", Icons.Filled.KeyboardArrowUp, button) {
                model.previousRow(project)
            }
            Control("back-n", "Back $jump steps", Icons.Filled.FastRewind, button, "$jump") {
                model.move(project) { back(it, jump) }
            }
            Control("prev-step", "Previous step", Icons.AutoMirrored.Filled.ArrowBack, button) {
                model.move(project) { previous(it) }
            }
            Column(
                Modifier.weight(1.2f).semantics(mergeDescendants = true) {
                    contentDescription = "$running of $total beads in this row"
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$running / $total", Modifier.testTag("bead-count"), style = MaterialTheme.typography.headlineSmall)
                Text("beads", style = MaterialTheme.typography.labelSmall)
            }
            Control("next-step", "Next step", Icons.AutoMirrored.Filled.ArrowForward, button) {
                model.move(project) { next(it) }
            }
            Control("forward-n", "Forward $jump steps", Icons.Filled.FastForward, button, "$jump") {
                model.move(project) { forward(it, jump) }
            }
            Control("next-row", "Next row", Icons.Filled.KeyboardArrowDown, button) {
                model.nextRow(project)
            }
        }
    }
}

@Composable
private fun Control(
    tag: String,
    label: String,
    icon: ImageVector,
    modifier: Modifier,
    text: String? = null,
    onClick: () -> Unit,
) {
    // The solid primary fill stands out from the bar in light and dark.
    Button(
        onClick = onClick,
        modifier = modifier.testTag(tag).semantics { contentDescription = label },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
    ) {
        Icon(icon, null)
        if (text != null) Text(text)
    }
}

package com.techyshishy.rowguide2.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.techyshishy.rowguide2.core.ColorStat
import com.techyshishy.rowguide2.core.Cursor
import com.techyshishy.rowguide2.core.NeedReport
import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.core.StepRef
import com.techyshishy.rowguide2.core.beadNeeds
import com.techyshishy.rowguide2.core.colorFor
import com.techyshishy.rowguide2.core.colorStats
import com.techyshishy.rowguide2.core.usedBeads
import com.techyshishy.rowguide2.data.Project
import com.techyshishy.rowguide2.data.ProjectSource
import java.util.Locale

private enum class ColorSort(val label: String) { KEY("Color"), FIRST("First"), LAST("Last"), BEADS("Used"), CODE("Code") }

private fun StepRef.text() = "${row + 1}:${step + 1}"

private fun grams(value: Double) = String.format(Locale.US, "%.2f g", value)

@Composable
fun ColorsScreen(model: AppViewModel, projectId: String) {
    val project by remember(projectId) { model.services.projects.observe(projectId) }.collectAsStateWithLifecycle(null)
    val state by remember(projectId) { model.services.projects.progress(projectId) }.collectAsStateWithLifecycle(null)
    val inventory by remember { model.services.inventory }.collectAsStateWithLifecycle(emptyMap())
    val user by remember { model.services.account.userId }.collectAsStateWithLifecycle(null)
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BackButton(model::back)
            Text("Colors and beads", style = MaterialTheme.typography.titleLarge)
        }
        val shown = project ?: return@Column
        val progress = state ?: return@Column
        val view = PatternView(shown.pattern.rows, progress.combine)
        ColorTable(
            model,
            shown,
            view,
            usedBeads(view, Cursor(view.clamp(progress.position), progress.complete)),
            if (user == null) null else beadNeeds(shown.pattern, inventory),
        )
    }
}

@Composable
private fun ColorTable(
    model: AppViewModel,
    project: Project,
    view: PatternView,
    used: Map<String, Int>,
    report: NeedReport?,
) {
    val colors = project.pattern.colors
    val local = project.source == ProjectSource.LOCAL
    var sort by rememberSaveable { mutableStateOf(ColorSort.KEY) }
    var picking by rememberSaveable { mutableStateOf<String?>(null) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var clearing by remember { mutableStateOf(false) }
    val stats = colorStats(view).sortedWith(order(sort, colors))

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                for (column in ColorSort.entries) {
                    TextButton({ sort = column }, Modifier.weight(if (column == ColorSort.CODE) 2f else 1f)) {
                        Text(if (column == sort) "${column.label} ▼" else column.label)
                    }
                }
            }
            HorizontalDivider()
        }
        items(stats, key = { it.key }) { stat ->
            val code = colorFor(stat.key, colors)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable { if (local) picking = stat.key else detail = code }
                    .testTag("color:${stat.key}"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stat.key, Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(stat.first.text(), Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(stat.last.text(), Modifier.weight(1f), textAlign = TextAlign.Center)
                Text("${used[stat.key] ?: 0} of ${stat.beads}", Modifier.weight(1f), textAlign = TextAlign.Center)
                Row(
                    Modifier.weight(2f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.testTag("swatch:${stat.key}")) { Swatch(model.catalog.argb(stat.key, colors), 24.dp) }
                    Text(code ?: "none")
                    if (local && code != null && model.catalog[code] != null) {
                        TextButton({ detail = code }) { Text("Info") }
                    }
                }
            }
        }
        item {
            Text("Rows and steps are shown as row:step.", style = MaterialTheme.typography.labelSmall)
            if (local) TextButton({ clearing = true }, Modifier.testTag("clear-codes")) { Text("Clear all colors") }
            if (report != null) Needs(report)
        }
    }

    picking?.let { key ->
        CatalogPicker(
            model.catalog,
            key,
            onPick = { code -> model.run { model.services.projects.setColor(project.id, key, code) } },
            onDismiss = { picking = null },
        )
    }
    detail?.let { code -> BeadDetail(model.catalog, code) { detail = null } }
    if (clearing) {
        Confirm(
            "Clear all colors?",
            "Every color assignment in this project is removed.",
            "Clear",
            onConfirm = { model.run { model.services.projects.clearColors(project.id) } },
            onDismiss = { clearing = false },
        )
    }
}

private fun order(sort: ColorSort, colors: Map<String, String>): Comparator<ColorStat> = when (sort) {
    ColorSort.KEY -> compareBy { it.key }
    ColorSort.FIRST -> compareBy<ColorStat> { it.first.row }.thenBy { it.first.step }
    ColorSort.LAST -> compareBy<ColorStat> { it.last.row }.thenBy { it.last.step }
    ColorSort.BEADS -> compareByDescending { it.beads }
    ColorSort.CODE -> compareBy { colorFor(it.key, colors).orEmpty() }
}

@Composable
private fun Needs(report: NeedReport) {
    Column(Modifier.padding(vertical = 16.dp).testTag("needs")) {
        Text("Beads needed (estimate)", style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth()) {
            for (heading in listOf("Code", "Need", "Have", "Short")) {
                Text(heading, Modifier.weight(1f), textAlign = TextAlign.Center)
            }
        }
        HorizontalDivider()
        for (need in report.needs) {
            Row(Modifier.fillMaxWidth().testTag("need:${need.code}")) {
                Text(need.code, Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(grams(need.need), Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(grams(need.have), Modifier.weight(1f), textAlign = TextAlign.Center)
                Text(if (need.short > 0) grams(need.short) else "—", Modifier.weight(1f), textAlign = TextAlign.Center)
            }
        }
        if (report.unmatchedKeys.isNotEmpty()) {
            Text("Not matched to inventory (no Delica code): ${report.unmatchedKeys.joinToString(", ")}")
        }
    }
}

@Composable
private fun CatalogPicker(catalog: Catalog, key: String, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    var search by remember { mutableStateOf("") }
    val matches = catalog.beads.filter { bead ->
        bead.code.contains(search, ignoreCase = true) ||
            bead.colorGroup.any { it.contains(search, ignoreCase = true) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bead for color $key") },
        text = {
            Column {
                OutlinedTextField(
                    search,
                    { search = it },
                    Modifier.fillMaxWidth().testTag("search"),
                    label = { Text("Code or color") },
                    singleLine = true,
                )
                LazyColumn(Modifier.height(360.dp)) {
                    items(matches, key = { it.code }) { bead ->
                        Row(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable {
                                    onPick(bead.code)
                                    onDismiss()
                                }
                                .testTag("bead:${bead.code}"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Swatch(catalog.argb(bead.code, mapOf(bead.code to bead.code)), 24.dp)
                            Text("${bead.code} ${bead.colorGroup.joinToString("/")}")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton({
                onPick(null)
                onDismiss()
            }) { Text("No bead") }
        },
        dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BeadDetail(catalog: Catalog, code: String, onDismiss: () -> Unit) {
    val bead = catalog[code]
    InfoDialog(code, onDismiss) {
        Swatch(catalog.argb(code, mapOf(code to code)), 48.dp)
        if (bead == null) {
            Text("Not in the Delica catalog.")
        } else {
            Text("Color group: ${bead.colorGroup.joinToString(", ")}")
            Text("Glass group: ${bead.glassGroup}")
            Text("Finish: ${bead.finish?.joinToString(", ") ?: "not listed"}")
            Text("Dyed: ${bead.dyed}")
            Text("Galvanized: ${bead.galvanized}")
            Text("Plating: ${bead.plating}")
        }
    }
}

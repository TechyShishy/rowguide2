package com.techyshishy.rowguide2.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techyshishy.rowguide2.FirebaseSetup
import com.techyshishy.rowguide2.core.Cursor
import com.techyshishy.rowguide2.core.Follower
import com.techyshishy.rowguide2.core.MARK_COLOR_NAMES
import com.techyshishy.rowguide2.core.PatternView
import com.techyshishy.rowguide2.core.RowMemory
import com.techyshishy.rowguide2.core.RgpException
import com.techyshishy.rowguide2.data.Project
import com.techyshishy.rowguide2.data.RowguideServices
import com.techyshishy.rowguide2.model.ProgressState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val SCREENS = "screens"
private const val MAX_IMPORT_BYTES = 16 * 1024 * 1024

enum class ScreenKind { LIST, FOLLOW, DETAILS, COLORS, SETTINGS }

data class Screen(val kind: ScreenKind, val projectId: String = "") {
    fun save() = "${kind.name}|$projectId"

    companion object {
        fun restore(text: String) = text.split('|', limit = 2).let { Screen(ScreenKind.valueOf(it[0]), it[1]) }
    }
}

@HiltViewModel
class AppViewModel @Inject constructor(
    val services: RowguideServices,
    @ApplicationContext private val context: Context,
    private val saved: SavedStateHandle,
) : ViewModel() {
    val catalog = Catalog(context)
    val cloudConfigured = FirebaseSetup.isConfigured(context)

    /** The back stack; the project list is always at the bottom. */
    val screens: StateFlow<ArrayList<String>> =
        saved.getStateFlow(SCREENS, arrayListOf(Screen(ScreenKind.LIST).save()))

    private val mutableMessage = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = mutableMessage

    val settings = services.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The chosen mark color, numbered from 1. It is kept while marking is off. */
    val markChoice = saved.getStateFlow("markChoice", 1)

    /** Whether tapping a step or row header marks it. */
    val marking = saved.getStateFlow("marking", false)

    private val progressChanges = Mutex()

    /** Not saved: it lasts only while the beader stays in the project. */
    private var rowMemory = RowMemory()

    fun setMarking(on: Boolean) {
        saved["marking"] = on
    }

    fun nextMarkColor() {
        saved["markChoice"] = markChoice.value % MARK_COLOR_NAMES.size + 1
    }

    fun open(screen: Screen) {
        show(screens.value + screen.save())
    }

    fun back() {
        if (screens.value.size > 1) show(screens.value.dropLast(1))
    }

    /** Marking ends on leaving the followed project, so a tap never marks by surprise. */
    private fun show(stack: List<String>) {
        if (followed(stack) != followed(screens.value)) {
            setMarking(false)
            rowMemory = RowMemory()
        }
        saved[SCREENS] = ArrayList(stack)
    }

    private fun followed(stack: List<String>) =
        stack.map(Screen::restore).lastOrNull { it.kind == ScreenKind.FOLLOW }?.projectId

    fun openProject(id: String) = run {
        services.settings.setLastOpenProject(id)
        show(listOf(screens.value.first(), Screen(ScreenKind.FOLLOW, id).save()))
    }

    fun openLastProject() = run {
        val id = services.settings.lastOpenProject().first() ?: return@run
        if (screens.value.size == 1) open(Screen(ScreenKind.FOLLOW, id))
    }

    /** Runs an action, showing any failure to the user; the screen stays usable. */
    fun run(action: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                show(e.message ?: "That did not work.")
            }
        }
    }

    fun show(text: String) {
        mutableMessage.value = text
    }

    fun dismissMessage() {
        mutableMessage.value = null
    }

    fun import(uri: Uri) = run {
        val bytes = withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { it.readNBytesCompat(MAX_IMPORT_BYTES + 1) }
        } ?: throw RgpException("The file could not be read.")
        if (bytes.size > MAX_IMPORT_BYTES) throw RgpException("This file is too large to be a pattern.")
        openProject(services.projects.import(bytes))
    }

    /**
     * Applies a change to the stored progress. Changes queue up, so quick taps each build on
     * the one before.
     */
    fun change(id: String, transform: (ProgressState) -> ProgressState) = run {
        progressChanges.withLock {
            val before = services.projects.progress(id).first()
            val after = transform(before)
            // Any move forgets where next row came from; marking is not a move.
            if (after.position != before.position || after.complete != before.complete || after.combine != before.combine) {
                rowMemory = RowMemory()
            }
            if (after != before) services.projects.saveProgress(id, after)
        }
    }

    fun nextRow(project: Project) = moveRow(project, RowMemory::next)

    /** Goes back to where next row left from, if nothing has moved since. */
    fun previousRow(project: Project) = moveRow(project, RowMemory::previous)

    private fun moveRow(project: Project, move: RowMemory.(Follower, Cursor) -> Pair<Cursor, RowMemory>) = run {
        progressChanges.withLock {
            val state = services.projects.progress(project.id).first()
            val view = PatternView(project.pattern.rows, state.combine)
            val here = Cursor(view.clamp(state.position), state.complete)
            val (there, kept) = rowMemory.move(Follower(view), here)
            rowMemory = kept
            if (there != here) {
                services.projects.saveProgress(project.id, state.copy(position = there.position, complete = there.complete))
            }
        }
    }

    /** Moves the current step. */
    fun move(project: Project, action: Follower.(Cursor) -> Cursor) = change(project.id) { state ->
        val view = PatternView(project.pattern.rows, state.combine)
        val here = Cursor(view.clamp(state.position), state.complete)
        val there = Follower(view).action(here)
        if (there == here) state else state.copy(position = there.position, complete = there.complete)
    }
}

private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (out.size() < limit) {
        val read = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

package com.zxn.wallet.ui.notes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.NoteEntity
import com.zxn.wallet.data.local.entity.NoteItemEntity
import com.zxn.wallet.data.notes.NotesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** [key] is a stable UI key; database ids are re-created on every save. */
data class EditableItem(val key: Long, val text: String, val checked: Boolean = false)

data class NoteEditorUiState(
    val loaded: Boolean = false,
    val title: String = "",
    val body: String = "",
    val isChecklist: Boolean = false,
    val pinned: Boolean = false,
    val items: List<EditableItem> = emptyList(),
    /** Item that should take keyboard focus (newly added). */
    val focusKey: Long? = null,
    val isNew: Boolean = true,
) {
    val isEmpty: Boolean get() = title.isBlank() && body.isBlank() && items.all { it.text.isBlank() }
    val open: List<EditableItem> get() = items.filter { !it.checked }
    val done: List<EditableItem> get() = items.filter { it.checked }
}

@OptIn(FlowPreview::class)
@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    private val repo: NotesRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private var noteId: Long = savedStateHandle["id"] ?: -1L
    private var createdAt = System.currentTimeMillis()
    private val startAsChecklist: Boolean = savedStateHandle["checklist"] ?: false
    private val _state = MutableStateFlow(NoteEditorUiState())
    val state: StateFlow<NoteEditorUiState> = _state
    private var nextKey = 1L
    private val saveLock = Mutex()
    private val events = Channel<Unit>(Channel.BUFFERED)
    val done = events.receiveAsFlow()

    init {
        viewModelScope.launch {
            val existing = if (noteId > 0) repo.get(noteId) else null
            _state.value = if (existing == null) {
                noteId = -1
                val start = if (startAsChecklist) listOf(EditableItem(nextKey++, "")) else emptyList()
                NoteEditorUiState(loaded = true, isChecklist = startAsChecklist, items = start, focusKey = start.firstOrNull()?.key)
            } else {
                createdAt = existing.note.createdAt
                NoteEditorUiState(
                    loaded = true,
                    title = existing.note.title,
                    body = existing.note.body,
                    isChecklist = existing.note.isChecklist,
                    pinned = existing.note.pinned,
                    items = existing.items.sortedBy { it.position }.map { EditableItem(nextKey++, it.text, it.checked) },
                    isNew = false,
                )
            }
            // Autosave shortly after the user stops typing.
            _state.drop(1).debounce(600).collect { persist() }
        }
    }

    fun setTitle(t: String) = _state.update { it.copy(title = t.take(NotesRepository.MAX_TITLE)) }
    fun setBody(b: String) = _state.update { it.copy(body = b.take(NotesRepository.MAX_BODY)) }
    fun togglePinned() = _state.update { it.copy(pinned = !it.pinned) }

    /** Text <-> checklist. Lines become items and back, so nothing is lost. */
    fun toggleChecklist() = _state.update { s ->
        if (s.isChecklist) {
            s.copy(isChecklist = false, body = s.items.filter { it.text.isNotBlank() }.joinToString("\n") { it.text }, items = emptyList(), focusKey = null)
        } else {
            val lines = s.body.lines().map { it.trim() }.filter { it.isNotEmpty() }
            val items = (if (lines.isEmpty()) listOf("") else lines).map { EditableItem(nextKey++, it.take(NotesRepository.MAX_ITEM)) }
            s.copy(isChecklist = true, body = "", items = items, focusKey = if (lines.isEmpty()) items.first().key else null)
        }
    }

    fun setItemText(key: Long, text: String) = _state.update { s ->
        s.copy(items = s.items.map { if (it.key == key) it.copy(text = text.replace("\n", " ").take(NotesRepository.MAX_ITEM)) else it })
    }

    fun setItemChecked(key: Long, checked: Boolean) = _state.update { s -> s.copy(items = s.items.map { if (it.key == key) it.copy(checked = checked) else it }) }

    /** Adds an empty item after [afterKey] (or at the end of the open items) and focuses it. */
    fun addItem(afterKey: Long? = null) = _state.update { s ->
        if (s.items.size >= NotesRepository.MAX_ITEMS) return@update s
        val item = EditableItem(nextKey++, "")
        val index = afterKey?.let { k -> s.items.indexOfFirst { it.key == k } }?.takeIf { it >= 0 }?.plus(1)
            ?: (s.items.indexOfLast { !it.checked } + 1)
        s.copy(items = s.items.toMutableList().apply { add(index, item) }, focusKey = item.key)
    }

    fun removeItem(key: Long) = _state.update { s -> s.copy(items = s.items.filter { it.key != key }) }
    fun clearCompleted() = _state.update { s -> s.copy(items = s.items.filter { !it.checked }) }
    fun focusHandled() = _state.update { it.copy(focusKey = null) }

    fun close() {
        viewModelScope.launch {
            persist()
            events.send(Unit)
        }
    }

    fun delete() {
        viewModelScope.launch {
            saveLock.withLock {
                if (noteId > 0) repo.delete(noteId)
                noteId = -2
            }
            events.send(Unit)
        }
    }

    private suspend fun persist(): Unit = saveLock.withLock {
        if (noteId == -2L) return@withLock // deleted
        val s = _state.value
        if (!s.loaded) return@withLock
        if (s.isEmpty) {
            // An empty note is not worth keeping.
            if (noteId > 0) { repo.delete(noteId); noteId = -1 }
            return@withLock
        }
        val note = NoteEntity(
            id = if (noteId > 0) noteId else 0,
            title = s.title.trim(),
            body = if (s.isChecklist) "" else s.body,
            isChecklist = s.isChecklist,
            pinned = s.pinned,
            createdAt = createdAt,
            updatedAt = System.currentTimeMillis(),
        )
        val items = if (s.isChecklist) {
            // Open items first, then completed ones; blank rows are dropped.
            (s.open + s.done).filter { it.text.isNotBlank() }.map { NoteItemEntity(noteId = 0, text = it.text.trim(), checked = it.checked) }
        } else emptyList()
        noteId = repo.save(note, items)
        Unit
    }
}

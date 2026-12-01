package com.zxn.wallet.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.NoteWithItems
import com.zxn.wallet.data.notes.NotesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class NotesUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val pinned: List<NoteWithItems> = emptyList(),
    val others: List<NoteWithItems> = emptyList(),
    val totalCount: Int = 0,
)

@HiltViewModel
class NotesViewModel @Inject constructor(private val repo: NotesRepository) : ViewModel() {
    private val query = MutableStateFlow("")

    val state: StateFlow<NotesUiState> = combine(repo.observeAll(), query) { all, q ->
        val filtered = if (q.isBlank()) all else all.filter { it.matches(q.trim()) }
        NotesUiState(
            isLoading = false,
            query = q,
            pinned = filtered.filter { it.note.pinned },
            others = filtered.filter { !it.note.pinned },
            totalCount = all.size,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotesUiState())

    fun setQuery(q: String) { query.value = q.take(100) }
    fun toggleItem(itemId: Long, checked: Boolean) { viewModelScope.launch { repo.setItemChecked(itemId, checked) } }
    fun togglePin(id: Long, pinned: Boolean) { viewModelScope.launch { repo.setPinned(id, pinned) } }
}

internal fun NoteWithItems.matches(q: String): Boolean =
    note.title.contains(q, ignoreCase = true) || note.body.contains(q, ignoreCase = true) ||
        items.any { it.text.contains(q, ignoreCase = true) }

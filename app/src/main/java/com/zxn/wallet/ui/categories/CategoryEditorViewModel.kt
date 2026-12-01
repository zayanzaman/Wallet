package com.zxn.wallet.ui.categories

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.ui.common.Palette
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CategoryForm(
    val name: String = "",
    val type: TransactionType = TransactionType.EXPENSE,
    val iconKey: String = "more",
    val colorArgb: Int = Palette[1],
)

data class CategoryEditorUiState(val form: CategoryForm = CategoryForm(), val isEditing: Boolean = false, val canSave: Boolean = false)

@HiltViewModel
class CategoryEditorViewModel @Inject constructor(
    private val repo: WalletRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val editId: Long = savedStateHandle["id"] ?: -1L
    private val argType: TransactionType =
        runCatching { TransactionType.valueOf(savedStateHandle["type"] ?: "EXPENSE") }.getOrDefault(TransactionType.EXPENSE)
    private val form = MutableStateFlow(CategoryForm(type = argType))
    private var original: CategoryEntity? = null
    private val events = Channel<Unit>(Channel.BUFFERED)
    val done = events.receiveAsFlow()

    init {
        if (editId > 0) viewModelScope.launch {
            val c = repo.getCategory(editId) ?: return@launch
            original = c
            form.value = CategoryForm(c.name, c.type, c.iconKey, c.colorArgb)
        }
    }

    val uiState: StateFlow<CategoryEditorUiState> = form.map {
        CategoryEditorUiState(it, editId > 0, it.name.isNotBlank())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CategoryEditorUiState())

    fun setName(v: String) = form.update { it.copy(name = v.take(30)) }
    fun setIcon(k: String) = form.update { it.copy(iconKey = k) }
    fun setColor(c: Int) = form.update { it.copy(colorArgb = c) }

    fun save() {
        val f = form.value
        if (f.name.isBlank()) return
        viewModelScope.launch {
            val base = original
            val order = base?.sortOrder ?: repo.observeAllCategories().first().size
            repo.saveCategory(
                CategoryEntity(
                    id = base?.id ?: 0,
                    name = f.name.trim(),
                    type = base?.type ?: f.type,
                    iconKey = f.iconKey,
                    colorArgb = f.colorArgb,
                    defaultKey = base?.defaultKey,
                    isArchived = false,
                    sortOrder = order,
                ),
            )
            events.send(Unit)
        }
    }

    fun archive() {
        if (editId <= 0) return
        viewModelScope.launch { repo.archiveCategory(editId); events.send(Unit) }
    }
}

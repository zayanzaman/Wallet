package com.zxn.wallet.ui.activity

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.model.TransactionType
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DayGroup(val date: LocalDate, val items: List<TransactionWithDetails>)

data class ActivityUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    val typeFilter: TransactionType? = null,
    val groups: List<DayGroup> = emptyList(),
)

@HiltViewModel
class ActivityViewModel @Inject constructor(private val repo: WalletRepository) : ViewModel() {
    private val query = MutableStateFlow("")
    private val typeFilter = MutableStateFlow<TransactionType?>(null)
    private var lastDeleted: TransactionEntity? = null

    val uiState: StateFlow<ActivityUiState> =
        combine(repo.observeAll(), query, typeFilter) { all, q, type ->
            val needle = q.trim().lowercase()
            val zone = ZoneId.systemDefault()
            val filtered = all.filter { item ->
                (type == null || item.transaction.type == type) &&
                    (needle.isEmpty() ||
                        item.transaction.note.lowercase().contains(needle) ||
                        item.category?.name?.lowercase()?.contains(needle) == true ||
                        item.account.name.lowercase().contains(needle))
            }
            val groups = filtered
                .groupBy { Instant.ofEpochMilli(it.transaction.timestamp).atZone(zone).toLocalDate() }
                .map { (date, items) -> DayGroup(date, items) }
                .sortedByDescending { it.date }
            ActivityUiState(false, q, type, groups)
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ActivityUiState())

    fun setQuery(q: String) { query.value = q }
    fun setTypeFilter(t: TransactionType?) { typeFilter.value = t }

    fun delete(item: TransactionWithDetails) {
        lastDeleted = item.transaction
        viewModelScope.launch { repo.deleteTransaction(item.transaction.id) }
    }

    fun undoDelete() {
        val t = lastDeleted ?: return
        lastDeleted = null
        viewModelScope.launch { repo.restoreTransaction(t) }
    }
}

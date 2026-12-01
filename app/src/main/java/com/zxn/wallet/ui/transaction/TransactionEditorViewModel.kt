package com.zxn.wallet.ui.transaction

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.ai.suggest.CategorySuggester
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.defaultCurrencyCode
import com.zxn.wallet.util.fractionDigits
import com.zxn.wallet.util.parseMinor
import com.zxn.wallet.util.toPlain
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorForm(
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    val accountId: Long? = null,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val note: String = "",
)

data class EditorUiState(
    val form: EditorForm = EditorForm(),
    val isEditing: Boolean = false,
    val accounts: List<AccountEntity> = emptyList(),
    /** Categories matching the current type (empty for transfers). */
    val categories: List<CategoryEntity> = emptyList(),
    val account: AccountEntity? = null,
    val toAccount: AccountEntity? = null,
    val category: CategoryEntity? = null,
    val currencyCode: String = defaultCurrencyCode(),
    val canSave: Boolean = false,
)

@HiltViewModel
class TransactionEditorViewModel @Inject constructor(
    private val repo: WalletRepository,
    private val suggester: CategorySuggester,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val editId: Long = savedStateHandle["id"] ?: -1L
    private val form = MutableStateFlow(EditorForm())
    private var original: TransactionEntity? = null
    private val events = Channel<Unit>(Channel.BUFFERED)
    /** Emits once when the screen should close (saved / deleted). */
    val done = events.receiveAsFlow()

    init {
        if (editId > 0) viewModelScope.launch {
            val t = repo.getTransaction(editId) ?: return@launch
            original = t
            val code = repo.getAccount(t.accountId)?.currencyCode ?: defaultCurrencyCode()
            form.value = EditorForm(t.type, Money.toPlain(t.amountMinor, code), t.accountId, t.toAccountId, t.categoryId, t.timestamp, t.note)
        }
    }

    val uiState: StateFlow<EditorUiState> =
        combine(form, repo.observeAccounts(), repo.observeAllCategories()) { f, accs, cats ->
            val accounts = accs.map { it.account }
            val account = accounts.firstOrNull { it.id == f.accountId } ?: accounts.firstOrNull()
            val toAccount = accounts.firstOrNull { it.id == f.toAccountId }
            val code = account?.currencyCode ?: defaultCurrencyCode()
            val minor = Money.parseMinor(f.amountText, code) ?: 0L
            EditorUiState(
                form = f,
                isEditing = editId > 0,
                accounts = accounts,
                categories = if (f.type == TransactionType.TRANSFER) emptyList() else cats.filter { it.type == f.type },
                account = account,
                toAccount = toAccount,
                category = cats.firstOrNull { it.id == f.categoryId },
                currencyCode = code,
                canSave = minor > 0 && account != null &&
                    (f.type != TransactionType.TRANSFER || (toAccount != null && toAccount.id != account.id)),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EditorUiState())

    /** Category ids suggested from the note text (on-device model); empty once a category is chosen. */
    @OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
    val suggestionIds: StateFlow<List<Long>> = form
        .map { Triple(it.note, it.type, it.categoryId) }
        .distinctUntilChanged()
        .debounce(250)
        .mapLatest { (note, type, categoryId) ->
            if (categoryId != null) emptyList() else suggester.suggest(note, type).map { it.categoryId }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setType(t: TransactionType) = form.update { if (it.type == t) it else it.copy(type = t, categoryId = null) }
    fun setAccount(id: Long) = form.update { it.copy(accountId = id) }
    fun setToAccount(id: Long) = form.update { it.copy(toAccountId = id) }
    fun setCategory(id: Long?) = form.update { it.copy(categoryId = id) }
    fun setNote(n: String) = form.update { it.copy(note = n.take(200)) }

    /** [utcMillis] comes from the Material date picker (UTC midnight); keeps the existing time of day. */
    fun setDate(utcMillis: Long) = form.update {
        val date = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val zone = ZoneId.systemDefault()
        val time = Instant.ofEpochMilli(it.timestamp).atZone(zone).toLocalTime()
        it.copy(timestamp = date.atTime(time).atZone(zone).toInstant().toEpochMilli())
    }

    fun onKey(key: String) {
        val digits = Money.fractionDigits(uiState.value.currencyCode)
        form.update { f ->
            val t = f.amountText
            val next = when (key) {
                "back" -> t.dropLast(1)
                "." -> when {
                    digits == 0 || t.contains('.') -> t
                    t.isEmpty() -> "0."
                    else -> "$t."
                }
                else -> when {
                    t == "0" -> key
                    t.contains('.') && t.substringAfter('.').length >= digits -> t
                    t.length >= 12 -> t
                    else -> t + key
                }
            }
            f.copy(amountText = next)
        }
    }

    fun save() {
        val s = uiState.value
        val account = s.account ?: return
        if (!s.canSave) return
        val f = s.form
        viewModelScope.launch {
            val minor = Money.parseMinor(f.amountText, s.currencyCode) ?: return@launch
            val base = original
            val isTransfer = f.type == TransactionType.TRANSFER
            repo.saveTransaction(
                TransactionEntity(
                    id = base?.id ?: 0,
                    accountId = account.id,
                    toAccountId = if (isTransfer) s.toAccount?.id else null,
                    categoryId = if (isTransfer) null else f.categoryId,
                    type = f.type,
                    amountMinor = minor,
                    timestamp = f.timestamp,
                    note = f.note.trim(),
                    recurringRuleId = base?.recurringRuleId,
                    createdAt = base?.createdAt ?: System.currentTimeMillis(),
                ),
            )
            events.send(Unit)
        }
    }

    fun delete() {
        if (editId <= 0) return
        viewModelScope.launch {
            repo.deleteTransaction(editId)
            events.send(Unit)
        }
    }
}

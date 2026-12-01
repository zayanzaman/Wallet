package com.zxn.wallet.ui.accounts

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.model.AccountType
import com.zxn.wallet.ui.common.Palette
import com.zxn.wallet.ui.common.iconKey
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.defaultCurrencyCode
import com.zxn.wallet.util.parseMinor
import com.zxn.wallet.util.toPlain
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountForm(
    val name: String = "",
    val type: AccountType = AccountType.CASH,
    val initialText: String = "",
    val colorArgb: Int = Palette.first(),
    val includeInTotal: Boolean = true,
    val negative: Boolean = false,
)

data class AccountEditorUiState(
    val form: AccountForm = AccountForm(),
    val isEditing: Boolean = false,
    val currencyCode: String = defaultCurrencyCode(),
    val canArchive: Boolean = false,
    val canSave: Boolean = false,
)

@HiltViewModel
class AccountEditorViewModel @Inject constructor(
    private val repo: WalletRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val editId: Long = savedStateHandle["id"] ?: -1L
    private val form = MutableStateFlow(AccountForm())
    private var original: AccountEntity? = null
    private val events = Channel<Unit>(Channel.BUFFERED)
    val done = events.receiveAsFlow()

    init {
        if (editId > 0) viewModelScope.launch {
            val a = repo.getAccount(editId) ?: return@launch
            original = a
            form.value = AccountForm(a.name, a.type, Money.toPlain(kotlin.math.abs(a.initialBalanceMinor), a.currencyCode).takeIf { a.initialBalanceMinor != 0L } ?: "", a.colorArgb, a.includeInTotal, a.initialBalanceMinor < 0)
        }
    }

    val uiState: StateFlow<AccountEditorUiState> = combine(form, repo.observeAccounts()) { f, accs ->
        AccountEditorUiState(
            form = f,
            isEditing = editId > 0,
            currencyCode = original?.currencyCode ?: accs.firstOrNull()?.account?.currencyCode ?: defaultCurrencyCode(),
            canArchive = editId > 0 && accs.size > 1,
            canSave = f.name.isNotBlank(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AccountEditorUiState())

    fun setName(v: String) = form.update { it.copy(name = v.take(40)) }
    fun setInitial(v: String) = form.update { if (v.matches(Regex("""\d{0,10}([.]\d{0,4})?"""))) it.copy(initialText = v) else it }
    fun setNegative(v: Boolean) = form.update { it.copy(negative = v) }
    fun setColor(c: Int) = form.update { it.copy(colorArgb = c) }
    fun setIncludeInTotal(v: Boolean) = form.update { it.copy(includeInTotal = v) }
    fun setType(t: AccountType) = form.update {
        it.copy(type = t, includeInTotal = if (editId > 0) it.includeInTotal else t != AccountType.TRANSIT)
    }

    fun save() {
        val s = uiState.value
        if (!s.canSave) return
        val f = s.form
        val initial = if (f.initialText.isBlank()) 0L else Money.parseMinor(f.initialText, s.currencyCode) ?: return
        viewModelScope.launch {
            val base = original
            repo.saveAccount(
                AccountEntity(
                    id = base?.id ?: 0,
                    name = f.name.trim(),
                    type = f.type,
                    currencyCode = s.currencyCode,
                    initialBalanceMinor = if (f.negative) -initial else initial,
                    colorArgb = f.colorArgb,
                    iconKey = f.type.iconKey(),
                    includeInTotal = f.includeInTotal,
                    isArchived = false,
                    sortOrder = base?.sortOrder ?: 100,
                    createdAt = base?.createdAt ?: System.currentTimeMillis(),
                ),
            )
            events.send(Unit)
        }
    }

    fun archive() {
        if (!uiState.value.canArchive) return
        viewModelScope.launch { repo.archiveAccount(editId); events.send(Unit) }
    }
}

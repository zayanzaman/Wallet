package com.zxn.wallet.ui.recurring

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.RecurringRuleEntity
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.model.Frequency
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.domain.recurrence.Recurrence
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.defaultCurrencyCode
import com.zxn.wallet.util.parseMinor
import com.zxn.wallet.util.toPlain
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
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

data class RecurringForm(
    val type: TransactionType = TransactionType.EXPENSE,
    val amountText: String = "",
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val frequency: Frequency = Frequency.MONTHLY,
    val interval: Int = 1,
    val startEpochDay: Long = LocalDate.now().toEpochDay(),
    val endEpochDay: Long? = null,
    val isActive: Boolean = true,
)

data class RecurringEditorUiState(
    val form: RecurringForm = RecurringForm(),
    val isEditing: Boolean = false,
    val accounts: List<AccountEntity> = emptyList(),
    val categories: List<CategoryEntity> = emptyList(),
    val account: AccountEntity? = null,
    val category: CategoryEntity? = null,
    val currencyCode: String = defaultCurrencyCode(),
    val canSave: Boolean = false,
)

@HiltViewModel
class RecurringEditorViewModel @Inject constructor(
    private val repo: WalletRepository,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {
    private val editId: Long = savedStateHandle["id"] ?: -1L
    private val form = MutableStateFlow(RecurringForm())
    private var original: RecurringRuleEntity? = null
    private val events = Channel<Unit>(Channel.BUFFERED)
    val done = events.receiveAsFlow()

    init {
        if (editId > 0) viewModelScope.launch {
            val r = repo.getRecurring(editId) ?: return@launch
            original = r
            val code = repo.getAccount(r.accountId)?.currencyCode ?: defaultCurrencyCode()
            form.value = RecurringForm(r.type, Money.toPlain(r.amountMinor, code), r.accountId, r.categoryId, r.note, r.frequency, r.intervalCount, r.startEpochDay, r.endEpochDay, r.isActive)
        }
    }

    val uiState: StateFlow<RecurringEditorUiState> =
        combine(form, repo.observeAccounts(), repo.observeAllCategories()) { f, accs, cats ->
            val accounts = accs.map { it.account }
            val account = accounts.firstOrNull { it.id == f.accountId } ?: accounts.firstOrNull()
            val code = account?.currencyCode ?: defaultCurrencyCode()
            val minor = Money.parseMinor(f.amountText, code) ?: 0L
            RecurringEditorUiState(
                form = f,
                isEditing = editId > 0,
                accounts = accounts,
                categories = cats.filter { it.type == f.type },
                account = account,
                category = cats.firstOrNull { it.id == f.categoryId },
                currencyCode = code,
                canSave = minor > 0 && account != null && (f.endEpochDay == null || f.endEpochDay >= f.startEpochDay),
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecurringEditorUiState())

    fun setType(t: TransactionType) = form.update { if (it.type == t) it else it.copy(type = t, categoryId = null) }
    fun setAmount(v: String) = form.update { if (v.matches(Regex("""\d{0,10}([.]\d{0,4})?"""))) it.copy(amountText = v) else it }
    fun setAccount(id: Long) = form.update { it.copy(accountId = id) }
    fun setCategory(id: Long?) = form.update { it.copy(categoryId = id) }
    fun setNote(v: String) = form.update { it.copy(note = v.take(100)) }
    fun setFrequency(f: Frequency) = form.update { it.copy(frequency = f) }
    fun stepInterval(delta: Int) = form.update { it.copy(interval = (it.interval + delta).coerceIn(1, 99)) }
    fun setStart(epochDay: Long) = form.update { it.copy(startEpochDay = epochDay) }
    fun setEnd(epochDay: Long?) = form.update { it.copy(endEpochDay = epochDay) }
    fun setActive(v: Boolean) = form.update { it.copy(isActive = v) }

    fun save() {
        val s = uiState.value
        val account = s.account ?: return
        if (!s.canSave) return
        val f = s.form
        val minor = Money.parseMinor(f.amountText, s.currencyCode) ?: return
        viewModelScope.launch {
            val base = original
            val start = LocalDate.ofEpochDay(f.startEpochDay)
            val rescheduled = base == null || base.startEpochDay != f.startEpochDay ||
                base.frequency != f.frequency || base.intervalCount != f.interval || (!base.isActive && f.isActive)
            val nextDue = when {
                base == null -> f.startEpochDay            // new rule: missed past occurrences are back-filled
                rescheduled -> Recurrence.firstOnOrAfter(start, f.frequency, f.interval, LocalDate.now()).toEpochDay()
                else -> base.nextDueEpochDay
            }
            repo.saveRecurring(
                RecurringRuleEntity(
                    id = base?.id ?: 0,
                    accountId = account.id,
                    categoryId = f.categoryId,
                    type = f.type,
                    amountMinor = minor,
                    note = f.note.trim(),
                    frequency = f.frequency,
                    intervalCount = f.interval,
                    startEpochDay = f.startEpochDay,
                    endEpochDay = f.endEpochDay,
                    nextDueEpochDay = nextDue,
                    isActive = f.isActive,
                ),
            )
            events.send(Unit)
        }
    }

    fun delete() {
        if (editId <= 0) return
        viewModelScope.launch { repo.deleteRecurring(editId); events.send(Unit) }
    }
}

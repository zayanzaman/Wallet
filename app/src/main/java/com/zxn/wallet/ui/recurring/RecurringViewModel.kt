package com.zxn.wallet.ui.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.RecurringRuleEntity
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.recurrence.Recurrence
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RecurringItem(val rule: RecurringRuleEntity, val account: AccountEntity?, val category: CategoryEntity?) {
    val isEnded: Boolean get() = rule.endEpochDay != null && rule.nextDueEpochDay > rule.endEpochDay
}

@HiltViewModel
class RecurringViewModel @Inject constructor(private val repo: WalletRepository) : ViewModel() {
    val items: StateFlow<List<RecurringItem>> =
        combine(repo.observeRecurring(), repo.observeAccounts(), repo.observeAllCategories()) { rules, accs, cats ->
            rules.map { r -> RecurringItem(r, accs.firstOrNull { it.account.id == r.accountId }?.account, cats.firstOrNull { it.id == r.categoryId }) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setActive(rule: RecurringRuleEntity, active: Boolean) {
        viewModelScope.launch {
            // Resuming must not back-fill the paused period: jump to the next occurrence from today.
            val next = if (active && !rule.isActive) {
                Recurrence.firstOnOrAfter(LocalDate.ofEpochDay(rule.startEpochDay), rule.frequency, rule.intervalCount, LocalDate.now()).toEpochDay()
            } else rule.nextDueEpochDay
            repo.saveRecurring(rule.copy(isActive = active, nextDueEpochDay = next))
        }
    }
}

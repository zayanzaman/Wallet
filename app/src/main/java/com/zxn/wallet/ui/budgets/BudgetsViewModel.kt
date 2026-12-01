package com.zxn.wallet.ui.budgets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.BudgetEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.defaultCurrencyCode
import com.zxn.wallet.util.parseMinor
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BudgetProgress(
    val budgetId: Long,
    val categoryId: Long?,
    val name: String?,
    val iconKey: String,
    val colorArgb: Int,
    val limitMinor: Long,
    val spentMinor: Long,
) {
    val fraction: Float get() = if (limitMinor > 0) spentMinor.toFloat() / limitMinor else 0f
}

data class BudgetsUiState(
    val isLoading: Boolean = true,
    val monthLabel: String = "",
    val currencyCode: String = defaultCurrencyCode(),
    val totalSpent: Long = 0,
    val overall: BudgetProgress? = null,
    val items: List<BudgetProgress> = emptyList(),
    /** Expense categories that don't have a budget yet. */
    val available: List<CategoryEntity> = emptyList(),
)

@HiltViewModel
class BudgetsViewModel @Inject constructor(private val repo: WalletRepository) : ViewModel() {
    private val month = YearMonth.now()
    private val zone = ZoneId.systemDefault()
    private val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    private val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1

    val uiState: StateFlow<BudgetsUiState> = combine(
        repo.observeBudgets(), repo.observeAllCategories(), repo.observeBetween(start, end), repo.observeAccounts(),
    ) { budgets, cats, txs, accs ->
        compute(budgets, cats.filter { it.type == TransactionType.EXPENSE }, txs, accs.firstOrNull()?.account?.currencyCode)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    private fun compute(
        budgets: List<BudgetEntity>,
        cats: List<CategoryEntity>,
        txs: List<TransactionWithDetails>,
        currency: String?,
    ): BudgetsUiState {
        val expenses = txs.filter { it.transaction.type == TransactionType.EXPENSE }
        val total = expenses.sumOf { it.transaction.amountMinor }
        val byCat = expenses.groupBy { it.transaction.categoryId }.mapValues { (_, v) -> v.sumOf { it.transaction.amountMinor } }
        val overallB = budgets.firstOrNull { it.categoryId == null }
        val items = budgets.filter { it.categoryId != null }.mapNotNull { b ->
            val c = cats.firstOrNull { it.id == b.categoryId } ?: return@mapNotNull null
            BudgetProgress(b.id, c.id, c.name, c.iconKey, c.colorArgb, b.limitMinor, byCat[c.id] ?: 0L)
        }.sortedByDescending { it.fraction }
        return BudgetsUiState(
            isLoading = false,
            monthLabel = month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
            currencyCode = currency ?: defaultCurrencyCode(),
            totalSpent = total,
            overall = overallB?.let { BudgetProgress(it.id, null, null, "budget", 0xFF000000.toInt(), it.limitMinor, total) },
            items = items,
            available = cats.filter { c -> budgets.none { it.categoryId == c.id } },
        )
    }

    /** [limitText] is what the user typed; invalid / zero input is ignored. */
    fun save(categoryId: Long?, limitText: String) {
        val minor = Money.parseMinor(limitText, uiState.value.currencyCode) ?: return
        if (minor <= 0) return
        viewModelScope.launch { repo.saveBudget(categoryId, minor) }
    }

    fun delete(budgetId: Long) {
        viewModelScope.launch { repo.deleteBudget(budgetId) }
    }
}

package com.zxn.wallet.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.AccountWithBalance
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.util.defaultCurrencyCode
import dagger.hilt.android.lifecycle.HiltViewModel
import com.zxn.wallet.domain.model.TransactionType
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val isLoading: Boolean = true,
    val accounts: List<AccountWithBalance> = emptyList(),
    val recent: List<TransactionWithDetails> = emptyList(),
    val totalMinor: Long = 0,
    val currencyCode: String = defaultCurrencyCode(),
    val monthIncome: Long = 0,
    val monthExpense: Long = 0,
)

@HiltViewModel
class HomeViewModel @Inject constructor(repo: WalletRepository) : ViewModel() {
    val uiState: StateFlow<HomeUiState> =
        combine(repo.observeAccounts(), repo.observeRecent(10), monthTotals(repo)) { accounts, recent, totals ->
            HomeUiState(
                isLoading = false,
                accounts = accounts,
                recent = recent,
                // v1 assumption: single currency. Multi-currency totals come later.
                totalMinor = accounts.filter { it.account.includeInTotal }.sumOf { it.balanceMinor },
                currencyCode = accounts.firstOrNull()?.account?.currencyCode ?: defaultCurrencyCode(),
                monthIncome = totals.firstOrNull { it.type == TransactionType.INCOME }?.total ?: 0L,
                monthExpense = totals.firstOrNull { it.type == TransactionType.EXPENSE }?.total ?: 0L,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}

/** Income/expense totals for the current calendar month (all accounts, transfers excluded). */
private fun monthTotals(repo: WalletRepository) = YearMonth.now().let { ym ->
    val zone = ZoneId.systemDefault()
    val start = ym.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
    val end = ym.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
    repo.observeTotals(start, end)
}

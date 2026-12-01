package com.zxn.wallet.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.ai.insights.Insight
import com.zxn.wallet.ai.insights.InsightsEngine
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.util.defaultCurrencyCode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class InsightsUiState(val insights: List<Insight> = emptyList(), val currencyCode: String = defaultCurrencyCode())

@HiltViewModel
class InsightsViewModel @Inject constructor(repo: WalletRepository) : ViewModel() {
    val uiState: StateFlow<InsightsUiState> =
        combine(repo.observeAll(), repo.observeBudgets(), repo.observeAllCategories(), repo.observeAccounts()) { all, budgets, cats, accs ->
            InsightsUiState(InsightsEngine.compute(all, budgets, cats), accs.firstOrNull()?.account?.currencyCode ?: defaultCurrencyCode())
        }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsUiState())
}

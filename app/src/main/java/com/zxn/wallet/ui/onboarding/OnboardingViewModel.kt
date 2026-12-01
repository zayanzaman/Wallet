package com.zxn.wallet.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.data.settings.SettingsRepository
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.parseMinor
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val repo: WalletRepository,
    private val settings: SettingsRepository,
) : ViewModel() {
    fun finish(currencyCode: String, cashText: String) {
        viewModelScope.launch {
            repo.setCurrencyForAll(currencyCode)
            val cash = repo.allAccounts().firstOrNull()
            val minor = Money.parseMinor(cashText, currencyCode)
            if (cash != null && minor != null && minor > 0) repo.saveAccount(cash.copy(initialBalanceMinor = minor, currencyCode = currencyCode))
            settings.setOnboardingDone()
        }
    }
}

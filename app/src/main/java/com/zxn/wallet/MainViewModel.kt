package com.zxn.wallet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.settings.AppSettings
import com.zxn.wallet.data.settings.SettingsRepository
import com.zxn.wallet.security.AppLockManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class MainViewModel @Inject constructor(
    settingsRepository: SettingsRepository,
    private val lock: AppLockManager,
) : ViewModel() {
    /** null until DataStore has loaded (avoids flashing onboarding / lock screens). */
    val settings: StateFlow<AppSettings?> = settingsRepository.flow.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val locked: StateFlow<Boolean> = lock.locked
    fun unlock() = lock.unlock()
}

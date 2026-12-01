package com.zxn.wallet.security

import com.zxn.wallet.data.settings.SettingsRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Locks the app on cold start and after it has been in the background for [GRACE_MS]. */
@Singleton
class AppLockManager @Inject constructor(private val settings: SettingsRepository) {
    private val _locked = MutableStateFlow(true)
    val locked: StateFlow<Boolean> = _locked
    private var stoppedAt = 0L
    private var firstStart = true

    suspend fun onStart() {
        val enabled = settings.current().appLock
        if (!enabled) _locked.value = false
        else if (firstStart || System.currentTimeMillis() - stoppedAt > GRACE_MS) _locked.value = true
        firstStart = false
    }

    fun onStop() { stoppedAt = System.currentTimeMillis() }
    fun unlock() { _locked.value = false }

    private companion object { const val GRACE_MS = 30_000L }
}

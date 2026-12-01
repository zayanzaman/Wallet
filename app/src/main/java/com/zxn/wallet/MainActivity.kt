package com.zxn.wallet

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.zxn.wallet.data.recurring.RecurringEngine
import com.zxn.wallet.data.settings.ThemeMode
import com.zxn.wallet.security.AppLockManager
import com.zxn.wallet.ui.WalletRoot
import com.zxn.wallet.ui.lock.LockScreen
import com.zxn.wallet.ui.onboarding.OnboardingScreen
import com.zxn.wallet.ui.theme.WalletTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

// FragmentActivity (a ComponentActivity) is required by BiometricPrompt.
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var recurringEngine: RecurringEngine
    @Inject lateinit var appLock: AppLockManager
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Catch-up: every time the app comes to the foreground, add any recurring items that became due.
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { recurringEngine.runDue() } }

        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val locked by vm.locked.collectAsStateWithLifecycle()
            val s = settings
            val dark = when (s?.themeMode ?: ThemeMode.SYSTEM) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(
                        Color.argb(0xe6, 0xFF, 0xFF, 0xFF), Color.argb(0x80, 0x1b, 0x1b, 0x1b),
                    ) { dark },
                )
                onDispose {}
            }
            // With app lock on: hide content in the recent-apps switcher and block screenshots.
            LaunchedEffect(s?.appLock) {
                if (s?.appLock == true) window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            WalletTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when {
                        s == null -> Unit
                        !s.onboardingDone -> OnboardingScreen()
                        s.appLock && locked -> LockScreen(onUnlocked = vm::unlock)
                        else -> WalletRoot()
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch { appLock.onStart() }
    }

    override fun onStop() {
        super.onStop()
        appLock.onStop()
    }
}

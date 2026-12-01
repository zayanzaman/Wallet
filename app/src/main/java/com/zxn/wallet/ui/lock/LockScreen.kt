package com.zxn.wallet.ui.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zxn.wallet.R
import com.zxn.wallet.security.BiometricAuth
import com.zxn.wallet.security.findFragmentActivity
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.IconCircle

@Composable
fun LockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val title = stringResource(R.string.lock_prompt_title)
    fun prompt() { context.findFragmentActivity()?.let { BiometricAuth.prompt(it, title, onSuccess = onUnlocked) } }
    LaunchedEffect(Unit) { prompt() }

    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconCircle("lock", MaterialTheme.colorScheme.onSurface, size = 72.dp)
        Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 24.dp, bottom = 32.dp))
        BlackButton(stringResource(R.string.lock_unlock), ::prompt)
    }
}

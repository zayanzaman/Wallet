package com.zxn.wallet.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.zxn.wallet.R
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.FlatTextField
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.settings.CurrencySheet
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.defaultCurrencyCode
import com.zxn.wallet.util.symbol

@Composable
fun OnboardingScreen(vm: OnboardingViewModel = hiltViewModel()) {
    var step by remember { mutableIntStateOf(0) }
    var currency by remember { mutableStateOf(defaultCurrencyCode()) }
    var cash by remember { mutableStateOf("") }
    var showCurrency by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            if (step == 0) {
                AppLogo()
                Spacer(Modifier.height(28.dp))
                Text(stringResource(R.string.onb_title_1), style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.onb_body_1), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(32.dp))
                Feature("wallet", R.string.onb_f1, Color(0xFF05944F))
                Feature("budget", R.string.onb_f2, Color(0xFFC2570C))
                Feature("sparkle", R.string.onb_f3, Color(0xFF7356BF))
            } else {
                Text(stringResource(R.string.onb_title_2), style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.onb_body_2), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(24.dp))
                TextButton(onClick = { showCurrency = true }) {
                    Text("${stringResource(R.string.settings_currency)}: $currency (${Money.symbol(currency)})", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                FlatTextField(
                    value = cash,
                    onValueChange = { v -> if (v.matches(Regex("""\d{0,10}([.]\d{0,4})?"""))) cash = v },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.onb_cash) + " (" + Money.symbol(currency) + ")",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        }
        if (step == 0) BlackButton(stringResource(R.string.onb_continue), { step = 1 })
        else {
            BlackButton(stringResource(R.string.onb_start), { vm.finish(currency, cash) })
            TextButton(onClick = { step = 0 }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onb_back)) }
        }
    }
    if (showCurrency) CurrencySheet(currency, onPick = { currency = it; showCurrency = false }, onDismiss = { showCurrency = false })
}

/** The launcher icon (background + foreground layers), drawn as a circle like the splash screen. */
@Composable
private fun AppLogo() {
    Box(Modifier.size(88.dp).clip(CircleShape)) {
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.fillMaxSize())
        Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.fillMaxSize())
    }
}

@Composable
private fun Feature(icon: String, text: Int, color: Color) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        IconCircle(icon, color, size = 44.dp)
        Text(stringResource(text), style = MaterialTheme.typography.titleMedium)
    }
}

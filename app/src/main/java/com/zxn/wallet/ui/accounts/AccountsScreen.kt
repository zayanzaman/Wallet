package com.zxn.wallet.ui.accounts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.ui.common.label
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.components.ScreenHeader
import com.zxn.wallet.util.Money

@Composable
fun AccountsScreen(onBack: () -> Unit, onOpen: (Long) -> Unit, onAdd: () -> Unit, vm: AccountsViewModel = hiltViewModel()) {
    val accounts by vm.accounts.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.accounts_title), onBack)
        LazyColumn(Modifier.weight(1f)) {
            items(accounts, key = { it.account.id }) { item ->
                val a = item.account
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(a.id) }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    IconCircle(a.iconKey, Color(a.colorArgb))
                    Column(Modifier.weight(1f)) {
                        Text(a.name, style = MaterialTheme.typography.titleMedium)
                        val sub = a.type.label() + if (!a.includeInTotal) " • " + stringResource(R.string.account_excluded) else ""
                        Text(sub, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Money.format(item.balanceMinor, a.currencyCode), style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        BlackButton(stringResource(R.string.account_add), onAdd, Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
    }
}

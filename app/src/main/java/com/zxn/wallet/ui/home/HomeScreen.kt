package com.zxn.wallet.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import com.zxn.wallet.ui.theme.WalletTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.data.local.entity.AccountWithBalance
import com.zxn.wallet.ui.common.iconFor
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.components.TransactionRow
import com.zxn.wallet.ui.insights.InsightsSection
import com.zxn.wallet.ui.theme.flatGradient
import com.zxn.wallet.util.Money

@Composable
fun HomeScreen(
    onTransactionClick: (Long) -> Unit,
    onAccountClick: (Long) -> Unit,
    onManageAccounts: () -> Unit,
    onAskWallet: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    HomeContent(state, onTransactionClick, onAccountClick, onManageAccounts, onAskWallet, onOpenBudgets, onOpenRecurring, onOpenSettings)
}

@Composable
private fun HomeContent(
    state: HomeUiState,
    onTransactionClick: (Long) -> Unit,
    onAccountClick: (Long) -> Unit,
    onManageAccounts: () -> Unit,
    onAskWallet: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenRecurring: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 96.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 8.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_wordmark_glyph), null, Modifier.size(28.dp), colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, stringResource(R.string.nav_settings)) }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(
                    stringResource(R.string.home_total_balance),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(Money.format(state.totalMinor, state.currencyCode), style = MaterialTheme.typography.displayLarge)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MonthPill(stringResource(R.string.home_month_in), state.monthIncome, state.currencyCode, WalletTheme.colors.income, Modifier.weight(1f))
                    MonthPill(stringResource(R.string.home_month_out), state.monthExpense, state.currencyCode, WalletTheme.colors.expense, Modifier.weight(1f))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Box(Modifier.weight(1f)) { SectionTitle(stringResource(R.string.home_accounts)) }
                TextButton(onClick = onManageAccounts, modifier = Modifier.padding(end = 12.dp)) { Text(stringResource(R.string.home_manage)) }
            }
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) { items(state.accounts, key = { it.account.id }) { AccountCard(it) { onAccountClick(it.account.id) } } }
        }
        item { AskWalletRow(onAskWallet) }
        item { InsightsSection(onOpenBudgets, onOpenRecurring) }
        item { SectionTitle(stringResource(R.string.home_recent)) }
        if (state.recent.isEmpty() && !state.isLoading) {
            item { EmptyState() }
        } else {
            items(state.recent, key = { it.transaction.id }) { tx -> TransactionRow(tx, onClick = { onTransactionClick(tx.transaction.id) }) }
        }
    }
}

@Composable
private fun AskWalletRow(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp).clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconCircle("sparkle", MaterialTheme.colorScheme.onSurface, size = 36.dp)
        Text(stringResource(R.string.home_ask_wallet), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun MonthPill(label: String, value: Long, code: String, accent: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(flatGradient(accent)))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Money.format(value, code), style = MaterialTheme.typography.titleMedium, maxLines = 1)
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp))
}

@Composable
private fun AccountCard(item: AccountWithBalance, onClick: () -> Unit) {
    Box(
        Modifier
            .width(176.dp).height(108.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(flatGradient(Color(item.account.colorArgb)))
            .clickable(onClick = onClick)
            .padding(16.dp),
    ) {
        Icon(iconFor(item.account.iconKey), null, tint = Color.White, modifier = Modifier.size(24.dp))
        Column(Modifier.align(androidx.compose.ui.Alignment.BottomStart)) {
            Text(item.account.name, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.85f))
            Text(Money.format(item.balanceMinor, item.account.currencyCode), style = MaterialTheme.typography.titleLarge, color = Color.White)
        }
    }
}

@Composable
private fun EmptyState() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp)) {
        Text(stringResource(R.string.home_empty_title), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.home_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

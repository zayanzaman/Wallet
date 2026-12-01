package com.zxn.wallet.ui.recurring

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.notifications.Notifications
import com.zxn.wallet.ui.common.recurrenceLabel
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.components.ScreenHeader
import com.zxn.wallet.ui.theme.WalletTheme
import com.zxn.wallet.util.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun RecurringScreen(onBack: () -> Unit, onOpen: (Long) -> Unit, onAdd: () -> Unit, vm: RecurringViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(Notifications.canPost(context)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { canNotify = it }
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val extra = WalletTheme.colors

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.recurring_title), onBack)
        if (!canNotify && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).clip(MaterialTheme.shapes.large)
                    .background(MaterialTheme.colorScheme.surfaceContainer).padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.recurring_notif_banner), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.recurring_notif_allow)) }
            }
        }
        if (items.isEmpty()) {
            Column(Modifier.weight(1f).padding(24.dp)) {
                Text(stringResource(R.string.recurring_empty_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.recurring_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else LazyColumn(Modifier.weight(1f)) {
            items(items, key = { it.rule.id }) { item ->
                val r = item.rule
                val title = r.note.ifBlank { item.category?.name ?: stringResource(R.string.uncategorized) }
                val status = when {
                    item.isEnded -> stringResource(R.string.recurring_ended)
                    !r.isActive -> stringResource(R.string.recurring_paused)
                    else -> stringResource(R.string.recurring_next, LocalDate.ofEpochDay(r.nextDueEpochDay).format(fmt))
                }
                val sign = if (r.type == TransactionType.INCOME) "+" else "−"
                Row(
                    Modifier.fillMaxWidth().clickable { onOpen(r.id) }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    IconCircle(item.category?.iconKey ?: "repeat", item.category?.let { Color(it.colorArgb) } ?: MaterialTheme.colorScheme.outline)
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            recurrenceLabel(r.frequency, r.intervalCount) + " • " + status,
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            sign + Money.format(r.amountMinor, item.account?.currencyCode ?: "USD"),
                            style = MaterialTheme.typography.titleMedium,
                            color = if (r.type == TransactionType.INCOME) extra.income else MaterialTheme.colorScheme.onSurface,
                        )
                        if (!item.isEnded) Switch(r.isActive, { vm.setActive(r, it) })
                    }
                }
            }
        }
        BlackButton(stringResource(R.string.recurring_add), onAdd, Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
    }
}

package com.zxn.wallet.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zxn.wallet.R
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.ui.common.iconFor
import com.zxn.wallet.ui.theme.WalletTheme
import com.zxn.wallet.ui.theme.flatGradient
import com.zxn.wallet.util.Money
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun TransactionRow(item: TransactionWithDetails, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val t = item.transaction
    val extra = WalletTheme.colors
    val category = item.category
    val base = when {
        t.type == TransactionType.TRANSFER -> extra.transfer
        category != null -> Color(category.colorArgb)
        else -> MaterialTheme.colorScheme.outline
    }
    val iconKey = if (t.type == TransactionType.TRANSFER) "transfer" else category?.iconKey ?: "more"
    val title = when {
        t.type == TransactionType.TRANSFER -> stringResource(R.string.transfer)
        category != null -> category.name
        else -> stringResource(R.string.uncategorized)
    }
    val date = remember(t.timestamp) {
        Instant.ofEpochMilli(t.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }
    val subtitle = if (t.type == TransactionType.TRANSFER)
        "${item.account.name} → ${item.toAccount?.name ?: "?"} • $date"
    else "${item.account.name} • $date"

    val sign = when (t.type) { TransactionType.INCOME -> "+"; TransactionType.EXPENSE -> "−"; else -> "" }
    val amountColor = when (t.type) {
        TransactionType.INCOME -> extra.income
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            Modifier.size(44.dp).clip(CircleShape).background(flatGradient(base)),
            contentAlignment = Alignment.Center,
        ) { Icon(iconFor(iconKey), contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp)) }

        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                if (t.note.isBlank()) subtitle else "${t.note} • $subtitle",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            sign + Money.format(t.amountMinor, item.account.currencyCode),
            style = MaterialTheme.typography.titleMedium,
            color = amountColor,
        )
    }
}

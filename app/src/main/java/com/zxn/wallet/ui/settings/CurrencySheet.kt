package com.zxn.wallet.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zxn.wallet.R
import com.zxn.wallet.ui.components.FlatTextField
import java.util.Currency

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CurrencySheet(selected: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val all = remember { Currency.getAvailableCurrencies().sortedBy { it.currencyCode } }
    var query by remember { mutableStateOf("") }
    val shown = remember(query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) all else all.filter { it.currencyCode.lowercase().contains(q) || it.displayName.lowercase().contains(q) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        FlatTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 24.dp), placeholder = stringResource(R.string.currency_search))
        LazyColumn(Modifier.heightIn(max = 460.dp).padding(top = 8.dp, bottom = 24.dp)) {
            items(shown, key = { it.currencyCode }) { c ->
                Row(
                    Modifier.fillMaxWidth().clickable { onPick(c.currencyCode) }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(c.currencyCode, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(end = 4.dp))
                    Text(c.displayName, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                    if (c.currencyCode == selected) Icon(Icons.Rounded.Check, null)
                }
            }
        }
    }
}

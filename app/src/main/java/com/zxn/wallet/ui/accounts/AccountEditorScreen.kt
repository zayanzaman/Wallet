package com.zxn.wallet.ui.accounts

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.domain.model.AccountType
import com.zxn.wallet.ui.common.label
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.ColorPicker
import com.zxn.wallet.ui.components.FlatTextField
import com.zxn.wallet.ui.components.ScreenHeader
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.symbol

@Composable
fun AccountEditorScreen(onClose: () -> Unit, vm: AccountEditorViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.done.collect { onClose() } }
    var confirmArchive by remember { mutableStateOf(false) }
    val f = state.form

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(if (state.isEditing) R.string.account_edit else R.string.account_new), onClose) {
            if (state.canArchive) IconButton(onClick = { confirmArchive = true }) { Icon(Icons.Rounded.Archive, stringResource(R.string.archive)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            FlatTextField(f.name, vm::setName, Modifier.fillMaxWidth(), label = stringResource(R.string.account_name))
            Spacer(Modifier.height(20.dp))
            Label(stringResource(R.string.account_type))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AccountType.entries.forEach { t ->
                    FilterChip(f.type == t, { vm.setType(t) }, label = { Text(t.label()) })
                }
            }
            Spacer(Modifier.height(20.dp))
            FlatTextField(
                value = f.initialText,
                onValueChange = vm::setInitial,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.account_start_balance) + " (" + Money.symbol(state.currencyCode) + ")",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.account_negative), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(f.negative, vm::setNegative)
            }
            Spacer(Modifier.height(20.dp))
            Label(stringResource(R.string.account_color))
            ColorPicker(f.colorArgb, vm::setColor)
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.account_include_total), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.account_include_total_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(f.includeInTotal, vm::setIncludeInTotal)
            }
            Spacer(Modifier.height(24.dp))
        }
        BlackButton(stringResource(R.string.save), vm::save, Modifier.padding(horizontal = 24.dp, vertical = 12.dp), enabled = state.canSave)
    }

    if (confirmArchive) AlertDialog(
        onDismissRequest = { confirmArchive = false },
        title = { Text(stringResource(R.string.account_archive_title)) },
        text = { Text(stringResource(R.string.account_archive_body)) },
        confirmButton = { TextButton(onClick = { confirmArchive = false; vm.archive() }) { Text(stringResource(R.string.archive)) } },
        dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
}

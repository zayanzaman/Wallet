package com.zxn.wallet.ui.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.Row as SuggestionRow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.ui.common.label
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.FlatTextField
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.components.Keypad
import com.zxn.wallet.ui.components.ScreenHeader
import com.zxn.wallet.ui.theme.WalletTheme
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.symbol
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class Sheet { ACCOUNT, TO_ACCOUNT, CATEGORY, DATE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorScreen(onClose: () -> Unit, vm: TransactionEditorViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val suggestionIds by vm.suggestionIds.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.done.collect { onClose() } }

    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var noteFocused by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val f = state.form
    val isTransfer = f.type == TransactionType.TRANSFER
    val extra = WalletTheme.colors
    val types = TransactionType.entries

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(
            title = stringResource(if (state.isEditing) R.string.tx_edit else R.string.tx_new),
            onBack = onClose,
        ) {
            if (state.isEditing) IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.Delete, stringResource(R.string.delete))
            }
        }

        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                types.forEachIndexed { i, t ->
                    SegmentedButton(
                        selected = f.type == t,
                        onClick = { vm.setType(t) },
                        shape = SegmentedButtonDefaults.itemShape(i, types.size),
                    ) { Text(t.label()) }
                }
            }

            Text(
                text = Money.symbol(state.currencyCode) + f.amountText.ifEmpty { "0" },
                style = MaterialTheme.typography.displayMedium,
                color = if (f.type == TransactionType.INCOME) extra.income else MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            )

            FieldRow(
                label = stringResource(if (isTransfer) R.string.field_from else R.string.field_account),
                value = state.account?.name ?: "—",
                onClick = { sheet = Sheet.ACCOUNT },
            ) { state.account?.let { IconCircle(it.iconKey, Color(it.colorArgb), size = 40.dp) } }

            if (isTransfer) {
                FieldRow(
                    label = stringResource(R.string.field_to),
                    value = state.toAccount?.name ?: "—",
                    onClick = { sheet = Sheet.TO_ACCOUNT },
                ) { state.toAccount?.let { IconCircle(it.iconKey, Color(it.colorArgb), size = 40.dp) } ?: PlainIcon() }
            } else {
                FieldRow(
                    label = stringResource(R.string.field_category),
                    value = state.category?.name ?: stringResource(R.string.none),
                    onClick = { sheet = Sheet.CATEGORY },
                ) { state.category?.let { IconCircle(it.iconKey, Color(it.colorArgb), size = 40.dp) } ?: PlainIcon() }
            }

            val dateText = remember(f.timestamp) {
                Instant.ofEpochMilli(f.timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
                    .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
            }
            FieldRow(stringResource(R.string.field_date), dateText, { sheet = Sheet.DATE }) {
                PlainIcon { Icon(Icons.Rounded.Event, null, modifier = Modifier.size(20.dp)) }
            }

            Spacer(Modifier.height(8.dp))
            FlatTextField(
                value = f.note,
                onValueChange = vm::setNote,
                placeholder = stringResource(R.string.field_note),
                modifier = Modifier.fillMaxWidth().onFocusChanged { noteFocused = it.isFocused },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
            )
            val suggested = suggestionIds.mapNotNull { id -> state.categories.firstOrNull { it.id == id } }
            if (suggested.isNotEmpty() && !isTransfer) {
                Spacer(Modifier.height(8.dp))
                SuggestionRow(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    suggested.forEach { c ->
                        AssistChip(
                            onClick = { vm.setCategory(c.id) },
                            label = { Text(c.name) },
                            leadingIcon = { IconCircle(c.iconKey, Color(c.colorArgb), size = 24.dp) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (!noteFocused) Keypad(onKey = vm::onKey)
        BlackButton(
            text = stringResource(R.string.save),
            onClick = vm::save,
            enabled = state.canSave,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
        )
    }

    val current = sheet
    when (current) {
        Sheet.ACCOUNT, Sheet.TO_ACCOUNT -> ModalBottomSheet(onDismissRequest = { sheet = null }) {
            AccountPicker(state.accounts) {
                if (current == Sheet.ACCOUNT) vm.setAccount(it.id) else vm.setToAccount(it.id)
                sheet = null
            }
        }
        Sheet.CATEGORY -> ModalBottomSheet(onDismissRequest = { sheet = null }) {
            CategoryPicker(state.categories, onPick = { vm.setCategory(it?.id); sheet = null })
        }
        Sheet.DATE -> {
            val pickerState = rememberDatePickerState(
                initialSelectedDateMillis = Instant.ofEpochMilli(f.timestamp).atZone(ZoneId.systemDefault())
                    .toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            )
            DatePickerDialog(
                onDismissRequest = { sheet = null },
                confirmButton = {
                    TextButton(onClick = { pickerState.selectedDateMillis?.let(vm::setDate); sheet = null }) { Text(stringResource(R.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { sheet = null }) { Text(stringResource(R.string.cancel)) } },
            ) { DatePicker(state = pickerState) }
        }
        null -> Unit
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.tx_delete_title)) },
        text = { Text(stringResource(R.string.tx_delete_body)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun PlainIcon(content: @Composable () -> Unit = {}) {
    Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) { content() }
}

@Composable
internal fun FieldRow(label: String, value: String, onClick: () -> Unit, leading: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(onClick = onClick).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun AccountPicker(accounts: List<AccountEntity>, onPick: (AccountEntity) -> Unit) {
    LazyColumn(Modifier.heightIn(max = 480.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 32.dp)) {
        item { Text(stringResource(R.string.pick_account), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) }
        items(accounts.size) { i ->
            val a = accounts[i]
            Row(
                Modifier.fillMaxWidth().clickable { onPick(a) }.padding(horizontal = 24.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                IconCircle(a.iconKey, Color(a.colorArgb), size = 40.dp)
                Text(a.name, style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@Composable
internal fun CategoryPicker(categories: List<CategoryEntity>, onPick: (CategoryEntity?) -> Unit) {
    Column {
        Text(stringResource(R.string.pick_category), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(84.dp),
            modifier = Modifier.heightIn(max = 480.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        ) {
            item {
                Column(Modifier.clip(MaterialTheme.shapes.medium).clickable { onPick(null) }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    PlainIcon()
                    Text(stringResource(R.string.none), style = MaterialTheme.typography.labelMedium, maxLines = 1, modifier = Modifier.padding(top = 6.dp))
                }
            }
            items(categories, key = { it.id }) { c ->
                Column(Modifier.clip(MaterialTheme.shapes.medium).clickable { onPick(c) }.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    IconCircle(c.iconKey, Color(c.colorArgb), size = 40.dp)
                    Text(c.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
    }
}

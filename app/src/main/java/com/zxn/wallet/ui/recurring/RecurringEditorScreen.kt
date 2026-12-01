package com.zxn.wallet.ui.recurring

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.domain.model.Frequency
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.ui.common.label
import com.zxn.wallet.ui.common.recurrenceLabel
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.FlatTextField
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.components.ScreenHeader
import com.zxn.wallet.ui.transaction.AccountPicker
import com.zxn.wallet.ui.transaction.CategoryPicker
import com.zxn.wallet.ui.transaction.FieldRow
import com.zxn.wallet.ui.transaction.PlainIcon
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.symbol
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private enum class RSheet { ACCOUNT, CATEGORY, START, END }
private const val DAY_MS = 86_400_000L

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringEditorScreen(onClose: () -> Unit, vm: RecurringEditorViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.done.collect { onClose() } }
    var sheet by remember { mutableStateOf<RSheet?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    val f = state.form
    val fmt = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME)

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(if (state.isEditing) R.string.recurring_edit else R.string.recurring_new), onClose) {
            if (state.isEditing) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete)) }
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                types.forEachIndexed { i, t ->
                    SegmentedButton(f.type == t, { vm.setType(t) }, SegmentedButtonDefaults.itemShape(i, types.size)) { Text(t.label()) }
                }
            }
            Spacer(Modifier.height(16.dp))
            FlatTextField(
                value = f.amountText,
                onValueChange = vm::setAmount,
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.recurring_amount) + " (" + Money.symbol(state.currencyCode) + ")",
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
            Spacer(Modifier.height(8.dp))
            FlatTextField(f.note, vm::setNote, Modifier.fillMaxWidth(), label = stringResource(R.string.field_note))
            Spacer(Modifier.height(8.dp))

            FieldRow(stringResource(R.string.field_account), state.account?.name ?: "—", { sheet = RSheet.ACCOUNT }) {
                state.account?.let { IconCircle(it.iconKey, Color(it.colorArgb), size = 40.dp) }
            }
            FieldRow(stringResource(R.string.field_category), state.category?.name ?: stringResource(R.string.none), { sheet = RSheet.CATEGORY }) {
                state.category?.let { IconCircle(it.iconKey, Color(it.colorArgb), size = 40.dp) } ?: PlainIcon()
            }

            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.recurring_repeat), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Frequency.entries.forEach { fr -> FilterChip(f.frequency == fr, { vm.setFrequency(fr) }, label = { Text(fr.label()) }) }
            }
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(recurrenceLabel(f.frequency, f.interval), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.stepInterval(-1) }, enabled = f.interval > 1) { Icon(Icons.Rounded.Remove, null) }
                IconButton(onClick = { vm.stepInterval(1) }) { Icon(Icons.Rounded.Add, null) }
            }

            FieldRow(stringResource(R.string.recurring_starts), LocalDate.ofEpochDay(f.startEpochDay).format(fmt), { sheet = RSheet.START }) {
                PlainIcon { Icon(Icons.Rounded.Event, null, modifier = Modifier.size(20.dp)) }
            }
            Text(stringResource(R.string.recurring_start_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.recurring_has_end), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(f.endEpochDay != null, { on -> vm.setEnd(if (on) f.startEpochDay + 365 else null) })
            }
            f.endEpochDay?.let { end ->
                FieldRow(stringResource(R.string.recurring_ends), LocalDate.ofEpochDay(end).format(fmt), { sheet = RSheet.END }) {
                    PlainIcon { Icon(Icons.Rounded.Event, null, modifier = Modifier.size(20.dp)) }
                }
            }
            if (state.isEditing) Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.recurring_active), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Switch(f.isActive, vm::setActive)
            }
            Spacer(Modifier.height(24.dp))
        }
        BlackButton(stringResource(R.string.save), vm::save, Modifier.padding(horizontal = 24.dp, vertical = 12.dp), enabled = state.canSave)
    }

    when (sheet) {
        RSheet.ACCOUNT -> ModalBottomSheet(onDismissRequest = { sheet = null }) {
            AccountPicker(state.accounts) { vm.setAccount(it.id); sheet = null }
        }
        RSheet.CATEGORY -> ModalBottomSheet(onDismissRequest = { sheet = null }) {
            CategoryPicker(state.categories) { vm.setCategory(it?.id); sheet = null }
        }
        RSheet.START, RSheet.END -> {
            val isStart = sheet == RSheet.START
            val initial = if (isStart) f.startEpochDay else (f.endEpochDay ?: f.startEpochDay)
            val picker = rememberDatePickerState(initialSelectedDateMillis = initial * DAY_MS)
            DatePickerDialog(
                onDismissRequest = { sheet = null },
                confirmButton = {
                    TextButton(onClick = {
                        picker.selectedDateMillis?.let { ms ->
                            val day = Math.floorDiv(ms, DAY_MS)
                            if (isStart) vm.setStart(day) else vm.setEnd(day)
                        }
                        sheet = null
                    }) { Text(stringResource(R.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { sheet = null }) { Text(stringResource(R.string.cancel)) } },
            ) { DatePicker(state = picker) }
        }
        null -> Unit
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.recurring_delete_title)) },
        text = { Text(stringResource(R.string.recurring_delete_body)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

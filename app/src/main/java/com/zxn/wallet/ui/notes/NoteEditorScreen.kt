package com.zxn.wallet.ui.notes

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.ui.components.ScreenHeader

@Composable
fun NoteEditorScreen(onClose: () -> Unit, vm: NoteEditorViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.done.collect { onClose() } }
    BackHandler { vm.close() }

    Column(Modifier.fillMaxSize().imePadding()) {
        ScreenHeader(title = "", onBack = vm::close) {
            IconButton(onClick = vm::togglePinned) {
                Icon(
                    if (s.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    stringResource(if (s.pinned) R.string.notes_unpin else R.string.notes_pin),
                )
            }
            IconButton(onClick = vm::toggleChecklist) {
                Icon(
                    if (s.isChecklist) Icons.Rounded.Subject else Icons.Rounded.CheckBox,
                    stringResource(if (s.isChecklist) R.string.notes_to_text else R.string.notes_to_checklist),
                )
            }
            if (!s.isNew || !s.isEmpty) IconButton(onClick = { confirmDelete = true }) {
                Icon(Icons.Rounded.DeleteOutline, stringResource(R.string.delete))
            }
        }
        if (!s.loaded) return@Column

        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 24.dp, end = 12.dp, bottom = 32.dp)) {
            item {
                PlainField(
                    value = s.title,
                    onChange = vm::setTitle,
                    placeholder = stringResource(R.string.notes_title_hint),
                    style = MaterialTheme.typography.headlineMedium,
                    singleLine = false,
                    modifier = Modifier.padding(end = 12.dp, bottom = 12.dp),
                )
            }
            if (!s.isChecklist) {
                item {
                    PlainField(
                        value = s.body,
                        onChange = vm::setBody,
                        placeholder = stringResource(R.string.notes_body_hint),
                        style = MaterialTheme.typography.bodyLarge,
                        singleLine = false,
                        modifier = Modifier.padding(end = 12.dp).heightIn(min = 240.dp),
                    )
                }
            } else {
                items(s.open, key = { it.key }) { item ->
                    ItemRow(item, s.focusKey == item.key, vm::focusHandled, vm::setItemText, vm::setItemChecked, vm::removeItem) { vm.addItem(item.key) }
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().clickable { vm.addItem() }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Add, null, Modifier.padding(horizontal = 12.dp).size(22.dp))
                        Text(stringResource(R.string.notes_add_item), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (s.done.isNotEmpty()) {
                    item {
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                stringResource(R.string.notes_completed, s.done.size), style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = vm::clearCompleted) { Text(stringResource(R.string.notes_clear_completed)) }
                        }
                    }
                    items(s.done, key = { it.key }) { item ->
                        ItemRow(item, false, vm::focusHandled, vm::setItemText, vm::setItemChecked, vm::removeItem) { vm.addItem() }
                    }
                }
            }
        }
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text(stringResource(R.string.notes_delete_title)) },
        text = { Text(stringResource(R.string.tx_delete_body)) },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete() }) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun ItemRow(
    item: EditableItem,
    focus: Boolean,
    onFocused: () -> Unit,
    onText: (Long, String) -> Unit,
    onChecked: (Long, Boolean) -> Unit,
    onRemove: (Long) -> Unit,
    onNext: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(focus) {
        if (focus) {
            runCatching { requester.requestFocus() }
            onFocused()
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Checkbox(
            checked = item.checked,
            onCheckedChange = { onChecked(item.key, it) },
            colors = CheckboxDefaults.colors(
                checkedColor = MaterialTheme.colorScheme.onSurface,
                checkmarkColor = MaterialTheme.colorScheme.surface,
            ),
        )
        PlainField(
            value = item.text,
            onChange = { onText(item.key, it) },
            placeholder = stringResource(R.string.notes_item_hint),
            style = MaterialTheme.typography.bodyLarge.copy(
                textDecoration = if (item.checked) TextDecoration.LineThrough else null,
            ),
            dim = item.checked,
            singleLine = true,
            imeAction = ImeAction.Next,
            onImeAction = onNext,
            modifier = Modifier.weight(1f).focusRequester(requester),
        )
        IconButton(onClick = { onRemove(item.key) }) {
            Icon(Icons.Rounded.Close, stringResource(R.string.notes_remove_item), tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}

/** Borderless text field (note-taking style). */
@Composable
private fun PlainField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
    dim: Boolean = false,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: () -> Unit = {},
) {
    val color = if (dim) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = style.copy(color = color),
        singleLine = singleLine,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = imeAction),
        keyboardActions = KeyboardActions(onNext = { onImeAction() }),
        modifier = modifier.fillMaxWidth().padding(vertical = 6.dp),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = style, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                inner()
            }
        },
    )
}

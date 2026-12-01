package com.zxn.wallet.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.ui.common.CategoryIconKeys
import com.zxn.wallet.ui.common.iconFor
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.ColorPicker
import com.zxn.wallet.ui.components.FlatTextField
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.components.ScreenHeader

@Composable
fun CategoryEditorScreen(onClose: () -> Unit, vm: CategoryEditorViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.done.collect { onClose() } }
    var confirmArchive by remember { mutableStateOf(false) }
    val f = state.form

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(if (state.isEditing) R.string.category_edit else R.string.category_new), onClose) {
            if (state.isEditing) IconButton(onClick = { confirmArchive = true }) { Icon(Icons.Rounded.Archive, stringResource(R.string.archive)) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 24.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                IconCircle(f.iconKey, Color(f.colorArgb), size = 72.dp)
            }
            Spacer(Modifier.height(16.dp))
            FlatTextField(f.name, vm::setName, Modifier.fillMaxWidth(), label = stringResource(R.string.category_name))
            Spacer(Modifier.height(20.dp))
            SmallLabel(stringResource(R.string.category_color))
            ColorPicker(f.colorArgb, vm::setColor)
            Spacer(Modifier.height(20.dp))
            SmallLabel(stringResource(R.string.category_icon))
            LazyVerticalGrid(
                columns = GridCells.Adaptive(52.dp),
                modifier = Modifier.heightIn(max = 280.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(CategoryIconKeys, key = { it }) { key ->
                    val selected = key == f.iconKey
                    Box(
                        Modifier.size(52.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                            .clickable { vm.setIcon(key) },
                        contentAlignment = Alignment.Center,
                    ) { Icon(iconFor(key), null, modifier = Modifier.size(24.dp)) }
                }
            }
        }
        BlackButton(stringResource(R.string.save), vm::save, Modifier.padding(horizontal = 24.dp, vertical = 12.dp), enabled = state.canSave)
    }

    if (confirmArchive) AlertDialog(
        onDismissRequest = { confirmArchive = false },
        title = { Text(stringResource(R.string.category_archive_title)) },
        text = { Text(stringResource(R.string.category_archive_body)) },
        confirmButton = { TextButton(onClick = { confirmArchive = false; vm.archive() }) { Text(stringResource(R.string.archive)) } },
        dismissButton = { TextButton(onClick = { confirmArchive = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun SmallLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
}

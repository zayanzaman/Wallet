package com.zxn.wallet.ui.notes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.data.local.entity.NoteWithItems
import com.zxn.wallet.ui.components.FlatTextField

@Composable
fun NotesScreen(
    onOpen: (Long) -> Unit,
    onNewChecklist: () -> Unit,
    vm: NotesViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Adaptive(160.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, top = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.notes_title), style = MaterialTheme.typography.headlineLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onNewChecklist) {
                    Icon(Icons.Rounded.CheckBox, null, Modifier.size(18.dp))
                    Spacer(Modifier.size(6.dp))
                    Text(stringResource(R.string.notes_new_list))
                }
            }
        }
        if (s.totalCount > 0) item(span = StaggeredGridItemSpan.FullLine) {
            FlatTextField(
                value = s.query,
                onValueChange = vm::setQuery,
                placeholder = stringResource(R.string.notes_search),
                shape = CircleShape,
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            )
        }
        if (s.totalCount == 0 && !s.isLoading) item(span = StaggeredGridItemSpan.FullLine) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 32.dp)) {
                Text(stringResource(R.string.notes_empty_title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(stringResource(R.string.notes_empty_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else if (s.pinned.isEmpty() && s.others.isEmpty() && !s.isLoading) item(span = StaggeredGridItemSpan.FullLine) {
            Text(stringResource(R.string.activity_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp))
        }
        if (s.pinned.isNotEmpty()) {
            item(span = StaggeredGridItemSpan.FullLine) { SectionLabel(stringResource(R.string.notes_pinned)) }
            items(s.pinned, key = { it.note.id }) { NoteCard(it, { onOpen(it.note.id) }, vm::toggleItem) }
            if (s.others.isNotEmpty()) item(span = StaggeredGridItemSpan.FullLine) { SectionLabel(stringResource(R.string.notes_others)) }
        }
        items(s.others, key = { it.note.id }) { NoteCard(it, { onOpen(it.note.id) }, vm::toggleItem) }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 8.dp, top = 12.dp),
    )
}

@Composable
private fun NoteCard(n: NoteWithItems, onClick: () -> Unit, onToggle: (Long, Boolean) -> Unit) {
    val note = n.note
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            if (note.title.isNotBlank()) Text(
                note.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            ) else Spacer(Modifier.weight(1f))
            if (note.pinned) Icon(Icons.Rounded.PushPin, stringResource(R.string.notes_pinned), Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (note.isChecklist) {
            val sorted = n.items.sortedWith(compareBy({ it.checked }, { it.position }))
            val doneCount = n.items.count { it.checked }
            if (n.items.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { doneCount.toFloat() / n.items.size },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                    color = MaterialTheme.colorScheme.onSurface,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                )
                Text(
                    stringResource(R.string.notes_progress, doneCount, n.items.size), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                )
            }
            sorted.take(6).forEach { item ->
                Row(
                    Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { onToggle(item.id, !item.checked) }.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (item.checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank, null, Modifier.size(18.dp),
                        tint = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        item.text, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (item.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (item.checked) TextDecoration.LineThrough else null,
                    )
                }
            }
            if (sorted.size > 6) Text(
                stringResource(R.string.notes_more_items, sorted.size - 6), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp),
            )
        } else if (note.body.isNotBlank()) {
            Text(
                note.body, style = MaterialTheme.typography.bodyMedium, maxLines = 8, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = if (note.title.isNotBlank()) 6.dp else 0.dp),
            )
        }
    }
}

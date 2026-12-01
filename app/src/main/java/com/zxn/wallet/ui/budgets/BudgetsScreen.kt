package com.zxn.wallet.ui.budgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.ui.components.BlackButton
import com.zxn.wallet.ui.components.FlatTextField
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.components.ScreenHeader
import com.zxn.wallet.ui.theme.WalletTheme
import com.zxn.wallet.ui.theme.flatGradient
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.symbol
import com.zxn.wallet.util.toPlain
import kotlin.math.abs

/** What the bottom sheet is editing. budgetId == null → creating a new budget. */
private data class Target(val budgetId: Long?, val categoryId: Long?, val limitText: String, val isNew: Boolean)

private val Amber = Color(0xFFF08C00)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(onBack: () -> Unit, vm: BudgetsViewModel = hiltViewModel()) {
    val s by vm.uiState.collectAsStateWithLifecycle()
    var target by remember { mutableStateOf<Target?>(null) }
    val code = s.currencyCode

    Column(Modifier.fillMaxSize()) {
        ScreenHeader(stringResource(R.string.budgets_title), onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(bottom = 16.dp)) {
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Text(s.monthLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(R.string.budgets_spent_month), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.format(s.totalSpent, code), style = MaterialTheme.typography.displayMedium)
                }
            }
            item {
                val o = s.overall
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .clickable {
                            target = if (o != null) Target(o.budgetId, null, Money.toPlain(o.limitMinor, code), false)
                            else Target(null, null, "", true)
                        }
                        .padding(16.dp),
                ) {
                    Text(stringResource(R.string.budgets_overall), style = MaterialTheme.typography.titleMedium)
                    if (o == null) {
                        Text(stringResource(R.string.budgets_overall_prompt), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Spacer(Modifier.height(10.dp))
                        ProgressBar(o.fraction, MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(8.dp))
                        ProgressCaption(o, code)
                    }
                }
            }
            item {
                Text(
                    stringResource(R.string.budgets_by_category), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 8.dp),
                )
            }
            if (s.items.isEmpty()) item {
                Text(stringResource(R.string.budgets_empty), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
            }
            items(s.items, key = { it.budgetId }) { b ->
                Column(
                    Modifier.fillMaxWidth().clickable { target = Target(b.budgetId, b.categoryId, Money.toPlain(b.limitMinor, code), false) }
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        IconCircle(b.iconKey, Color(b.colorArgb), size = 36.dp)
                        Text(b.name ?: "", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.budgets_of, Money.format(b.spentMinor, code), Money.format(b.limitMinor, code)), style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(8.dp))
                    ProgressBar(b.fraction, Color(b.colorArgb))
                }
            }
        }
        BlackButton(stringResource(R.string.budgets_add), { target = Target(null, s.available.firstOrNull()?.id, "", true) }, Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
    }

    target?.let { t ->
        var limit by remember(t) { mutableStateOf(t.limitText) }
        var catId by remember(t) { mutableStateOf(t.categoryId) }
        // New budgets can target "overall" (if none exists) or any category without one.
        val canPickOverall = t.isNew && s.overall == null
        ModalBottomSheet(onDismissRequest = { target = null }) {
            Column(Modifier.padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
                Text(stringResource(if (t.isNew) R.string.budgets_add else R.string.budgets_edit), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                if (t.isNew) {
                    Text(stringResource(R.string.budgets_choose), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (canPickOverall) FilterChip(catId == null, { catId = null }, label = { Text(stringResource(R.string.budgets_overall)) })
                        s.available.forEach { c -> FilterChip(catId == c.id, { catId = c.id }, label = { Text(c.name) }) }
                    }
                    if (!canPickOverall && s.available.isEmpty()) Text(stringResource(R.string.budgets_all_set), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(12.dp))
                }
                FlatTextField(
                    value = limit,
                    onValueChange = { v -> if (v.matches(Regex("""\d{0,10}([.]\d{0,4})?"""))) limit = v },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.budgets_limit) + " (" + Money.symbol(code) + ")",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
                Spacer(Modifier.height(16.dp))
                BlackButton(stringResource(R.string.save), { vm.save(catId, limit); target = null }, enabled = limit.isNotBlank() && (canPickOverall || !t.isNew || catId != null))
                if (!t.isNew && t.budgetId != null) TextButton(onClick = { vm.delete(t.budgetId); target = null }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, base: Color) {
    val color = when {
        fraction >= 1f -> WalletTheme.colors.expense
        fraction >= 0.8f -> Amber
        else -> base
    }
    Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(flatGradient(color)))
    }
}

@Composable
private fun ProgressCaption(p: BudgetProgress, code: String) {
    val left = p.limitMinor - p.spentMinor
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.budgets_of, Money.format(p.spentMinor, code), Money.format(p.limitMinor, code)), style = MaterialTheme.typography.bodyMedium)
        Text(
            if (left >= 0) stringResource(R.string.budgets_left, Money.format(left, code)) else stringResource(R.string.budgets_over, Money.format(abs(left), code)),
            style = MaterialTheme.typography.labelLarge,
            color = if (left >= 0) MaterialTheme.colorScheme.onSurfaceVariant else WalletTheme.colors.expense,
        )
    }
}

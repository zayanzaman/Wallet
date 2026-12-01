package com.zxn.wallet.ui.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.ui.common.label
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.theme.WalletTheme
import com.zxn.wallet.ui.theme.flatGradient
import com.zxn.wallet.util.Money
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(vm: StatsViewModel = hiltViewModel()) {
    val s by vm.uiState.collectAsStateWithLifecycle()
    val p = s.params
    var selectedBar by remember(p.period, p.offset, p.accountId) { mutableStateOf<Int?>(null) }
    val extra = WalletTheme.colors

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Text(
                stringResource(R.string.stats_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 12.dp),
            )
        }
        item {
            val periods = Period.entries
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
                periods.forEachIndexed { i, per ->
                    SegmentedButton(
                        selected = p.period == per,
                        onClick = { vm.setPeriod(per) },
                        shape = SegmentedButtonDefaults.itemShape(i, periods.size),
                    ) {
                        Text(stringResource(when (per) { Period.WEEK -> R.string.period_week; Period.MONTH -> R.string.period_month; Period.YEAR -> R.string.period_year }))
                    }
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.shift(-1) }) { Icon(Icons.Rounded.ChevronLeft, stringResource(R.string.stats_prev_period)) }
                Text(s.rangeLabel, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                IconButton(onClick = { vm.shift(1) }, enabled = p.offset < 0) { Icon(Icons.Rounded.ChevronRight, stringResource(R.string.stats_next_period)) }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(p.accountId == null, { vm.setAccount(null) }, label = { Text(stringResource(R.string.stats_all_accounts)) })
                s.accounts.forEach { a ->
                    FilterChip(p.accountId == a.id, { vm.setAccount(a.id) }, label = { Text(a.name) })
                }
            }
        }

        // ---- summary ----
        item {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
                Text(stringResource(R.string.stats_net), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(Money.format(s.income - s.expense, s.currencyCode), style = MaterialTheme.typography.displayMedium)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SummaryTile(stringResource(R.string.stats_income), s.income, s.prevIncome, s.currencyCode, extra.income, Modifier.weight(1f))
                    SummaryTile(stringResource(R.string.stats_expenses), s.expense, s.prevExpense, s.currencyCode, extra.expense, Modifier.weight(1f))
                }
            }
        }

        if (!s.hasData && !s.isLoading) {
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 24.dp)) {
                    Text(stringResource(R.string.stats_no_data), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.stats_no_data_body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            // ---- cash flow bars ----
            item {
                StatsCard {
                    Text(stringResource(R.string.stats_cashflow), style = MaterialTheme.typography.titleLarge)
                    val sel = selectedBar?.let { s.buckets.getOrNull(it) }
                    Text(
                        text = if (sel == null) stringResource(R.string.stats_tap_bar)
                        else "${sel.detail}  •  +${Money.format(sel.income, s.currencyCode)}  −${Money.format(sel.expense, s.currencyCode)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                    BarChart(s.buckets, selectedBar, { selectedBar = it }, extra.income, extra.expense)
                }
            }

            // ---- category breakdown ----
            item {
                StatsCard {
                    Text(stringResource(R.string.stats_by_category), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    val types = listOf(TransactionType.EXPENSE, TransactionType.INCOME)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        types.forEachIndexed { i, t ->
                            SegmentedButton(p.breakdown == t, { vm.setBreakdown(t) }, SegmentedButtonDefaults.itemShape(i, types.size)) { Text(t.label()) }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    if (s.slices.isEmpty()) {
                        Text(stringResource(R.string.stats_no_data), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 24.dp))
                    } else {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            DonutChart(
                                slices = s.slices.map { DonutSlice(it.total, Color(it.colorArgb)) },
                                modifier = Modifier.width(220.dp),
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(stringResource(R.string.stats_total), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(Money.format(s.breakdownTotal, s.currencyCode), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        val uncategorized = stringResource(R.string.uncategorized)
                        s.slices.take(8).forEach { sl ->
                            SliceRow(sl, sl.name ?: uncategorized, s.currencyCode)
                        }
                    }
                }
            }

            // ---- key numbers ----
            item {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        InsightTile(stringResource(R.string.stats_avg_day), Money.format(s.avgPerDayExpense, s.currencyCode), Modifier.weight(1f))
                        InsightTile(stringResource(R.string.stats_largest), Money.format(s.largestExpense, s.currencyCode), Modifier.weight(1f))
                        val rate = if (s.income > 0) "${((s.income - s.expense) * 100.0 / s.income).roundToInt()}%" else "—"
                        InsightTile(stringResource(R.string.stats_savings_rate), rate, Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        InsightTile(stringResource(R.string.stats_tx_count), s.txCount.toString(), Modifier.weight(1f))
                        InsightTile(stringResource(R.string.stats_avg_tx), Money.format(s.avgExpensePerTx, s.currencyCode), Modifier.weight(1f))
                        InsightTile(stringResource(R.string.stats_no_spend), "${s.noSpendDays}/${s.elapsedDays}", Modifier.weight(1f))
                    }
                }
            }

            // ---- projection ----
            s.projectedExpense?.let { projected ->
                item {
                    StatsCard {
                        Text(stringResource(R.string.stats_projection), style = MaterialTheme.typography.titleLarge)
                        Text(
                            stringResource(R.string.stats_projection_body, Money.format(projected, s.currencyCode)),
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        if (s.prevExpense > 0) {
                            val diff = ((projected - s.prevExpense) * 100.0 / s.prevExpense).roundToInt()
                            Text(
                                stringResource(if (diff >= 0) R.string.stats_projection_more else R.string.stats_projection_less, abs(diff)),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (diff > 0) extra.expense else extra.income,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                    }
                }
            }

            // ---- spending pace ----
            if (s.paceCurrent.size > 1 || s.pacePrevious.size > 1) item {
                StatsCard {
                    Text(stringResource(R.string.stats_pace), style = MaterialTheme.typography.titleLarge)
                    Row(Modifier.padding(top = 4.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        LegendDot(MaterialTheme.colorScheme.onSurface); Text(stringResource(R.string.stats_pace_this), style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(16.dp))
                        LegendDot(MaterialTheme.colorScheme.outline); Text(stringResource(R.string.stats_pace_prev), style = MaterialTheme.typography.labelMedium)
                    }
                    LineChart(
                        series = listOf(
                            LineSeries(s.pacePrevious, MaterialTheme.colorScheme.outline, dashed = true),
                            LineSeries(s.paceCurrent, MaterialTheme.colorScheme.onSurface, fill = true),
                        ),
                        labels = s.paceLabels,
                        slots = maxOf(s.paceLabels.size, s.pacePrevious.size),
                    )
                }
            }

            // ---- biggest changes ----
            if (s.categoryChanges.isNotEmpty()) item {
                StatsCard {
                    Text(stringResource(R.string.stats_changes), style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.stats_changes_sub), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 8.dp))
                    val uncategorized = stringResource(R.string.uncategorized)
                    s.categoryChanges.forEach { c ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconCircle(c.iconKey, Color(c.colorArgb), size = 32.dp)
                            Column(Modifier.weight(1f)) {
                                Text(c.name ?: uncategorized, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${Money.format(c.previous, s.currencyCode)} → ${Money.format(c.current, s.currencyCode)}",
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val up = c.delta > 0
                            Text(
                                (if (up) "+" else "−") + Money.format(abs(c.delta), s.currencyCode),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (up) extra.expense else extra.income,
                            )
                        }
                    }
                }
            }

            // ---- by weekday ----
            if (s.expense > 0) item {
                StatsCard {
                    Text(stringResource(R.string.stats_weekday), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(12.dp))
                    val maxDay = s.weekdayTotals.maxOf { it.second }.coerceAtLeast(1L)
                    s.weekdayTotals.forEach { (day, total) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(day, style = MaterialTheme.typography.labelLarge, modifier = Modifier.width(44.dp))
                            Box(Modifier.weight(1f).height(10.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                                if (total > 0) Box(
                                    Modifier.fillMaxWidth((total.toFloat() / maxDay).coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape)
                                        .background(flatGradient(if (total == maxDay) extra.expense else MaterialTheme.colorScheme.onSurfaceVariant)),
                                )
                            }
                            Text(
                                Money.format(total, s.currencyCode), style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.End,
                                modifier = Modifier.width(96.dp), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            // ---- top expenses ----
            if (s.topExpenses.isNotEmpty()) item {
                StatsCard {
                    Text(stringResource(R.string.stats_top_expenses), style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(4.dp))
                    val uncategorized = stringResource(R.string.uncategorized)
                    val dateFmt = remember { java.time.format.DateTimeFormatter.ofPattern("d MMM") }
                    s.topExpenses.forEachIndexed { i, tx ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("${i + 1}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(16.dp))
                            IconCircle(tx.category?.iconKey ?: "more", Color(tx.category?.colorArgb ?: 0xFF868E96.toInt()), size = 32.dp)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    tx.transaction.note.ifBlank { tx.category?.name ?: uncategorized },
                                    style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                                val date = java.time.Instant.ofEpochMilli(tx.transaction.timestamp).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
                                Text(
                                    (tx.category?.name ?: uncategorized) + " · " + date.format(dateFmt),
                                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(Money.format(tx.transaction.amountMinor, s.currencyCode), style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
            }
        }

        // ---- balance trend (always last 12 months) ----
        if (s.balanceTrend.size > 1 && !s.isLoading) item {
            StatsCard {
                Text(stringResource(R.string.stats_balance_trend), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.stats_balance_now, Money.format(s.balanceTrend.last().value, s.currencyCode)),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                )
                LineChart(
                    series = listOf(LineSeries(s.balanceTrend.map { it.value }, extra.transfer, fill = true)),
                    labels = s.balanceTrend.map { it.label },
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color) {
    Box(Modifier.padding(end = 6.dp).size(8.dp).clip(CircleShape).background(color))
}

@Composable
private fun StatsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(16.dp),
        content = content,
    )
}

@Composable
private fun SummaryTile(label: String, value: Long, prev: Long, code: String, accent: Color, modifier: Modifier = Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(flatGradient(accent)))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(Money.format(value, code), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
        if (prev > 0) {
            val pct = ((value - prev) * 100.0 / prev).roundToInt()
            val txt = (if (pct >= 0) "↑ " else "↓ ") + abs(pct) + "%"
            Text(stringResource(R.string.stats_vs_prev, txt), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun SliceRow(slice: CategorySlice, name: String, code: String) {
    val color = Color(slice.colorArgb)
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconCircle(slice.iconKey, color, size = 32.dp)
            Text(name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${(slice.share * 100).roundToInt()}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Money.format(slice.total, code), style = MaterialTheme.typography.titleMedium)
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Box(Modifier.fillMaxWidth(slice.share.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape).background(flatGradient(color)))
        }
    }
}

@Composable
private fun InsightTile(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(value, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 4.dp))
    }
}

package com.zxn.wallet.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zxn.wallet.R
import com.zxn.wallet.ai.insights.Insight
import com.zxn.wallet.ui.components.IconCircle
import com.zxn.wallet.ui.theme.WalletTheme
import com.zxn.wallet.util.Money

@Composable
fun InsightsSection(onOpenBudgets: () -> Unit, onOpenRecurring: () -> Unit, vm: InsightsViewModel = hiltViewModel()) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    if (state.insights.isEmpty()) return
    val code = state.currencyCode
    val extra = WalletTheme.colors
    Column {
        Text(stringResource(R.string.insights_title), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 28.dp, bottom = 12.dp))
        LazyRow(contentPadding = PaddingValues(horizontal = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(state.insights) { ins ->
                fun m(v: Long) = Money.format(v, code)
                val (icon, color, title, body) = when (ins) {
                    is Insight.BudgetAlert -> Card4("budget", if (ins.isOver) extra.expense else Color(0xFFF08C00),
                        stringResource(if (ins.isOver) R.string.insight_budget_over else R.string.insight_budget_near),
                        stringResource(R.string.insight_budget_body, ins.name ?: stringResource(R.string.budgets_overall), m(ins.spent), m(ins.limit)))
                    is Insight.Unusual -> Card4("more", extra.expense, stringResource(R.string.insight_unusual),
                        stringResource(R.string.insight_unusual_body, m(ins.amount), ins.categoryName ?: stringResource(R.string.uncategorized), m(ins.typical)))
                    is Insight.Forecast -> Card4("invest", extra.transfer, stringResource(R.string.insight_forecast),
                        stringResource(R.string.insight_forecast_body, m(ins.projected)) +
                            (ins.budget?.let { " " + stringResource(R.string.insight_forecast_budget, m(it)) } ?: "") +
                            (ins.lastMonth?.let { " " + stringResource(R.string.insight_forecast_last, m(it)) } ?: ""))
                    is Insight.Spike -> Card4("shopping", Color(0xFFF08C00), stringResource(R.string.insight_spike, ins.categoryName),
                        stringResource(R.string.insight_spike_body, m(ins.current), m(ins.current - ins.expected)))
                    is Insight.RecurringCandidate -> Card4("repeat", extra.transfer, stringResource(R.string.insight_recurring),
                        stringResource(R.string.insight_recurring_body, ins.name, m(ins.amount), ins.months))
                    is Insight.Savings -> Card4("savings", extra.income, stringResource(R.string.insight_savings),
                        stringResource(if (ins.ratePct >= 0) R.string.insight_savings_pos else R.string.insight_savings_neg, kotlin.math.abs(ins.ratePct)))
                    is Insight.TopShare -> Card4("more", extra.transfer, stringResource(R.string.insight_top, ins.categoryName),
                        stringResource(R.string.insight_top_body, ins.categoryName, ins.pct))
                }
                val click: () -> Unit = when (ins) {
                    is Insight.BudgetAlert, is Insight.Forecast -> onOpenBudgets
                    is Insight.RecurringCandidate -> onOpenRecurring
                    else -> ({})
                }
                Column(
                    Modifier.width(272.dp).clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.surfaceContainer).clickable(onClick = click).padding(16.dp),
                ) {
                    IconCircle(icon, color, size = 36.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

private data class Card4(val icon: String, val color: Color, val title: String, val body: String)

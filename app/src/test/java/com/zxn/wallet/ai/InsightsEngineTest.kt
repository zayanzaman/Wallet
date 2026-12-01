package com.zxn.wallet.ai

import com.zxn.wallet.ai.insights.Insight
import com.zxn.wallet.ai.insights.InsightsEngine
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.BudgetEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.domain.model.AccountType
import com.zxn.wallet.domain.model.TransactionType
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsEngineTest {
    private val zone = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 10, 20)
    private val acc = AccountEntity(1, "Cash", AccountType.CASH, "USD", 0, 0, "cash")
    private val food = CategoryEntity(1, "Food", TransactionType.EXPENSE, "restaurant", 0, defaultKey = "food")

    private var nextId = 1L
    private fun exp(date: LocalDate, amount: Long, note: String = "") = TransactionWithDetails(
        TransactionEntity(nextId++, 1, null, 1, TransactionType.EXPENSE, amount, date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), note),
        acc, null, food,
    )

    @Test fun budget_alert_when_over() {
        val txs = listOf(exp(today.minusDays(1), 60_000))
        val out = InsightsEngine.compute(txs, listOf(BudgetEntity(1, null, 50_000)), listOf(food), today, zone)
        assertTrue(out.any { it is Insight.BudgetAlert && it.isOver })
    }

    @Test fun forecast_projects_month_end() {
        val txs = listOf(exp(today.minusDays(2), 20_000))   // 200 in 20 days → ~310 for 31 days
        val out = InsightsEngine.compute(txs, emptyList(), listOf(food), today, zone)
        val f = out.filterIsInstance<Insight.Forecast>().single()
        assertTrue(f.projected in 30_000..32_000)
    }

    @Test fun detects_recurring_candidate() {
        val txs = (0..3).map { exp(LocalDate.of(2026, 10 - it, 5), 1_299, "Netflix") }
        val out = InsightsEngine.compute(txs, emptyList(), listOf(food), today, zone)
        assertTrue(out.any { it is Insight.RecurringCandidate })
    }
}

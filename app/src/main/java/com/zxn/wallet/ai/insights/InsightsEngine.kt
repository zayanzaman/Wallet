package com.zxn.wallet.ai.insights

import com.zxn.wallet.ai.text.TextNormalizer
import com.zxn.wallet.data.local.entity.BudgetEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.domain.model.TransactionType
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Structured insights; the UI turns them into localized text (no free-form generated text). */
sealed interface Insight {
    val priority: Int

    data class BudgetAlert(val name: String?, val spent: Long, val limit: Long) : Insight {
        override val priority get() = if (spent >= limit) 100 else 90
        val isOver get() = spent >= limit
    }
    data class Unusual(val categoryName: String?, val amount: Long, val typical: Long) : Insight { override val priority get() = 80 }
    data class Forecast(val projected: Long, val lastMonth: Long?, val budget: Long?) : Insight {
        override val priority get() = if (budget != null && projected > budget) 85 else 70
    }
    data class Spike(val categoryName: String, val current: Long, val expected: Long) : Insight { override val priority get() = 60 }
    data class RecurringCandidate(val name: String, val amount: Long, val months: Int) : Insight { override val priority get() = 50 }
    /** [ratePct] can be negative (spent more than earned). */
    data class Savings(val ratePct: Int) : Insight { override val priority get() = 40 }
    data class TopShare(val categoryName: String, val pct: Int) : Insight { override val priority get() = 30 }
}

object InsightsEngine {
    fun compute(
        all: List<TransactionWithDetails>,
        budgets: List<BudgetEntity>,
        categories: List<CategoryEntity>,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): List<Insight> {
        fun date(t: TransactionWithDetails) = Instant.ofEpochMilli(t.transaction.timestamp).atZone(zone).toLocalDate()
        val txs = all.filter { it.transaction.type != TransactionType.TRANSFER && it.account.includeInTotal }
        if (txs.isEmpty()) return emptyList()

        val thisMonth = YearMonth.from(today)
        val daysElapsed = today.dayOfMonth
        val daysInMonth = thisMonth.lengthOfMonth()
        val expenses = txs.filter { it.transaction.type == TransactionType.EXPENSE }
        val byMonth = expenses.groupBy { YearMonth.from(date(it)) }
        val spentThis = byMonth[thisMonth].orEmpty()
        val spentThisTotal = spentThis.sumOf { it.transaction.amountMinor }
        val prevMonths = (1..3).map { thisMonth.minusMonths(it.toLong()) }
        val prevWithData = prevMonths.filter { byMonth[it].orEmpty().isNotEmpty() }
        val out = mutableListOf<Insight>()

        // ---- budgets ----
        val catName = categories.associate { it.id to it.name }
        for (b in budgets) {
            val spent = if (b.categoryId == null) spentThisTotal else spentThis.filter { it.transaction.categoryId == b.categoryId }.sumOf { it.transaction.amountMinor }
            if (b.limitMinor > 0 && spent >= b.limitMinor * 0.8) out += Insight.BudgetAlert(b.categoryId?.let { catName[it] }, spent, b.limitMinor)
        }

        // ---- forecast ----
        if (daysElapsed >= 5 && spentThisTotal > 0) {
            val projected = spentThisTotal * daysInMonth / daysElapsed
            val last = byMonth[thisMonth.minusMonths(1)].orEmpty().sumOf { it.transaction.amountMinor }.takeIf { it > 0 }
            out += Insight.Forecast(projected, last, budgets.firstOrNull { it.categoryId == null }?.limitMinor)
        }

        // ---- category spikes (vs the user's own recent monthly average, prorated to today) ----
        if (prevWithData.size >= 2) {
            val frac = daysElapsed.toDouble() / daysInMonth
            val cats = spentThis.groupBy { it.transaction.categoryId }
            for ((id, list) in cats) {
                if (id == null) continue
                val current = list.sumOf { it.transaction.amountMinor }
                val avg = prevWithData.sumOf { m -> byMonth[m].orEmpty().filter { it.transaction.categoryId == id }.sumOf { it.transaction.amountMinor } } / prevWithData.size
                val expected = (avg * frac).toLong()
                if (avg > 0 && current > expected * 1.3 && current - expected >= max(500L, spentThisTotal / 20)) {
                    catName[id]?.let { out += Insight.Spike(it, current, expected) }
                }
            }
        }

        // ---- unusually large recent expense (mean + 3σ of the category's own history) ----
        val since = today.minusMonths(6)
        val recent = expenses.filter { !date(it).isBefore(today.minusDays(7)) }
        for (t in recent.sortedByDescending { it.transaction.amountMinor }.take(30)) {
            val id = t.transaction.categoryId ?: continue
            val hist = expenses.filter { it.transaction.categoryId == id && it.transaction.id != t.transaction.id && !date(it).isBefore(since) && date(it).isBefore(today.minusDays(7)) }
                .map { it.transaction.amountMinor.toDouble() }
            if (hist.size < 8) continue
            val mean = hist.average()
            val sd = sqrt(hist.sumOf { (it - mean) * (it - mean) } / hist.size)
            val a = t.transaction.amountMinor
            if (a > mean + 3 * sd && a > mean * 2) { out += Insight.Unusual(catName[id], a, mean.toLong()); break }
        }

        // ---- likely recurring (same note, similar amount, ≥3 distinct months, never linked to a rule) ----
        expenses.filter { it.transaction.recurringRuleId == null && it.transaction.note.isNotBlank() && !date(it).isBefore(since) }
            .groupBy { TextNormalizer.words(it.transaction.note).joinToString(" ") }
            .filter { it.key.isNotBlank() }
            .forEach { (_, list) ->
                val months = list.map { YearMonth.from(date(it)) }.toSet()
                val amounts = list.map { it.transaction.amountMinor }.sorted()
                val median = amounts[amounts.size / 2]
                if (months.size >= 3 && amounts.all { kotlin.math.abs(it - median) <= median * 0.05 } && list.size <= months.size * 2) {
                    out += Insight.RecurringCandidate(list.first().transaction.note, median, months.size)
                }
            }

        // ---- savings rate of the last full month ----
        val lastM = thisMonth.minusMonths(1)
        val lastIncome = txs.filter { it.transaction.type == TransactionType.INCOME && YearMonth.from(date(it)) == lastM }.sumOf { it.transaction.amountMinor }
        val lastExpense = byMonth[lastM].orEmpty().sumOf { it.transaction.amountMinor }
        if (lastIncome > 0) out += Insight.Savings(((lastIncome - lastExpense) * 100.0 / lastIncome).roundToInt())

        // ---- top category share ----
        if (spentThisTotal > 0) {
            spentThis.groupBy { it.transaction.categoryId }.filterKeys { it != null }
                .mapValues { (_, v) -> v.sumOf { it.transaction.amountMinor } }.maxByOrNull { it.value }?.let { (id, sum) ->
                    val pct = (sum * 100.0 / spentThisTotal).roundToInt()
                    if (pct >= 35) catName[id]?.let { out += Insight.TopShare(it, pct) }
                }
        }

        return out.sortedByDescending { it.priority }.take(6)
    }
}

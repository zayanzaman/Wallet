package com.zxn.wallet.ai.assistant

import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.util.defaultCurrencyCode
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Read-only. Executes a whitelisted [AssistantQuery] against the local database. */
class QueryExecutor @Inject constructor(private val repo: WalletRepository) {

    suspend fun execute(q: AssistantQuery, e: Entities, today: LocalDate = LocalDate.now()): Answer {
        val currency = e.accounts.firstOrNull()?.currencyCode ?: defaultCurrencyCode()
        fun catName(id: Long?) = e.categories.firstOrNull { it.id == id }?.name
        fun accName(id: Long?) = e.accounts.firstOrNull { it.id == id }?.name

        return when (q) {
            is AssistantQuery.Spent -> {
                val tx = load(q.period, q.accountId, today).filter { it.transaction.type == TransactionType.EXPENSE && (q.categoryId == null || it.transaction.categoryId == q.categoryId) }
                Answer.Spent(q.period, scope(catName(q.categoryId), accName(q.accountId)), tx.sumOf { it.transaction.amountMinor }, currency)
            }
            is AssistantQuery.Earned -> {
                val tx = load(q.period, q.accountId, today).filter { it.transaction.type == TransactionType.INCOME && (q.categoryId == null || it.transaction.categoryId == q.categoryId) }
                Answer.Earned(q.period, scope(catName(q.categoryId), accName(q.accountId)), tx.sumOf { it.transaction.amountMinor }, currency)
            }
            is AssistantQuery.Net -> {
                val tx = load(q.period, q.accountId, today)
                Answer.Net(q.period, tx.sumType(TransactionType.INCOME), tx.sumType(TransactionType.EXPENSE), currency)
            }
            is AssistantQuery.TopCategories -> {
                val exp = load(q.period, null, today).filter { it.transaction.type == TransactionType.EXPENSE }
                val total = exp.sumOf { it.transaction.amountMinor }
                if (total <= 0) Answer.Nothing(q.period, currency) else Answer.Top(
                    q.period,
                    exp.groupBy { it.transaction.categoryId }.map { (id, list) -> id to list.sumOf { it.transaction.amountMinor } }
                        .sortedByDescending { it.second }.take(3)
                        .map { (id, sum) -> Answer.Top.Row(catName(id), sum, (sum * 100.0 / total).toInt()) },
                    currency,
                )
            }
            is AssistantQuery.Compare -> {
                val cur = load(q.period, null, today).sumType(TransactionType.EXPENSE)
                val prev = load(q.period, null, today, previous = true).sumType(TransactionType.EXPENSE)
                Answer.Compare(q.period, cur, prev, currency)
            }
            is AssistantQuery.BiggestExpense -> {
                val big = load(q.period, null, today).filter { it.transaction.type == TransactionType.EXPENSE }.maxByOrNull { it.transaction.amountMinor }
                if (big == null) Answer.Nothing(q.period, currency) else Answer.Biggest(
                    q.period, big.transaction.amountMinor, big.category?.name, big.transaction.note,
                    java.time.Instant.ofEpochMilli(big.transaction.timestamp).atZone(ZoneId.systemDefault()).toLocalDate(), currency,
                )
            }
            is AssistantQuery.DailyAverage -> {
                val (start, end) = q.period.range(today)
                val last = if (!today.isBefore(start) && !today.isAfter(end)) today else end
                val days = (ChronoUnit.DAYS.between(start, last) + 1).coerceAtLeast(1)
                Answer.Average(q.period, load(q.period, null, today).sumType(TransactionType.EXPENSE) / days, currency)
            }
            is AssistantQuery.Balance -> {
                val accounts = repo.observeAccounts().first()
                if (q.accountId != null) {
                    val a = accounts.firstOrNull { it.account.id == q.accountId }
                    Answer.Balance(a?.account?.name, a?.balanceMinor ?: 0L, a?.account?.currencyCode ?: currency)
                } else Answer.Balance(null, accounts.filter { it.account.includeInTotal }.sumOf { it.balanceMinor }, currency)
            }
            AssistantQuery.BudgetStatus -> {
                val budgets = repo.observeBudgets().first()
                val exp = load(AssistantPeriod.Month(0), null, today).filter { it.transaction.type == TransactionType.EXPENSE }
                val byCat = exp.groupBy { it.transaction.categoryId }.mapValues { (_, v) -> v.sumOf { it.transaction.amountMinor } }
                val total = exp.sumOf { it.transaction.amountMinor }
                Answer.Budgets(
                    budgets.map { b -> Answer.Budgets.Row(catName(b.categoryId), if (b.categoryId == null) total else byCat[b.categoryId] ?: 0L, b.limitMinor) }
                        .sortedByDescending { it.spentMinor.toDouble() / it.limitMinor }.take(5),
                    currency,
                )
            }
        }
    }

    private fun List<TransactionWithDetails>.sumType(type: TransactionType) =
        filter { it.transaction.type == type }.sumOf { it.transaction.amountMinor }

    private fun scope(category: String?, account: String?): String? = listOfNotNull(category, account).takeIf { it.isNotEmpty() }?.joinToString(" / ")

    /** Non-transfer transactions in the period; cumulative view = accounts flagged "include in total" (same rule as Stats). */
    private suspend fun load(period: AssistantPeriod, accountId: Long?, today: LocalDate, previous: Boolean = false): List<TransactionWithDetails> {
        var (start, end) = period.range(today)
        if (previous) {
            val len = ChronoUnit.DAYS.between(start, end) + 1
            val prev = when (period) {
                is AssistantPeriod.Week, is AssistantPeriod.Month, is AssistantPeriod.Year -> period.previous().range(today)
                else -> start.minusDays(len) to start.minusDays(1)
            }
            start = prev.first; end = prev.second
        }
        val zone = ZoneId.systemDefault()
        val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = end.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        return repo.observeBetween(from, to).first().filter {
            it.transaction.type != TransactionType.TRANSFER &&
                (if (accountId == null) it.account.includeInTotal else it.account.id == accountId)
        }
    }
}

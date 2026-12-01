package com.zxn.wallet.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.AccountWithBalance
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.data.repository.WalletRepository
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.util.defaultCurrencyCode
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle as JTextStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlin.math.abs

enum class Period { WEEK, MONTH, YEAR }

data class StatsParams(
    val period: Period = Period.MONTH,
    /** 0 = current period, -1 = previous, ... */
    val offset: Int = 0,
    /** null = cumulative (all accounts flagged "include in total"). */
    val accountId: Long? = null,
    val breakdown: TransactionType = TransactionType.EXPENSE,
)

data class BarBucket(val label: String, val detail: String, val income: Long, val expense: Long)

data class CategorySlice(val name: String?, val iconKey: String, val colorArgb: Int, val total: Long, val share: Float)

/** Expense change of one category vs the previous period. */
data class CategoryChange(val name: String?, val iconKey: String, val colorArgb: Int, val current: Long, val previous: Long) {
    val delta: Long get() = current - previous
}

data class TrendPoint(val label: String, val value: Long)

data class StatsUiState(
    val isLoading: Boolean = true,
    val params: StatsParams = StatsParams(),
    val rangeLabel: String = "",
    val accounts: List<AccountEntity> = emptyList(),
    val currencyCode: String = defaultCurrencyCode(),
    val income: Long = 0,
    val expense: Long = 0,
    val prevIncome: Long = 0,
    val prevExpense: Long = 0,
    val buckets: List<BarBucket> = emptyList(),
    val slices: List<CategorySlice> = emptyList(),
    val breakdownTotal: Long = 0,
    val avgPerDayExpense: Long = 0,
    val largestExpense: Long = 0,
    /** Income + expense transactions in the period (transfers excluded). */
    val txCount: Int = 0,
    val avgExpensePerTx: Long = 0,
    /** Days so far in the period without any expense. */
    val noSpendDays: Int = 0,
    val elapsedDays: Int = 0,
    /** Expected expenses at the end of the current (unfinished) period, null for past periods. */
    val projectedExpense: Long? = null,
    /** Cumulative expenses per bucket: this period and the previous one (for the pace chart). */
    val paceCurrent: List<Long> = emptyList(),
    val pacePrevious: List<Long> = emptyList(),
    val paceLabels: List<String> = emptyList(),
    /** Expense totals by weekday, Monday..Sunday order rotated to the locale's first day. */
    val weekdayTotals: List<Pair<String, Long>> = emptyList(),
    val topExpenses: List<TransactionWithDetails> = emptyList(),
    val categoryChanges: List<CategoryChange> = emptyList(),
    /** Balance at the end of each of the last 12 months (independent of the period selector). */
    val balanceTrend: List<TrendPoint> = emptyList(),
) {
    val hasData: Boolean get() = income + expense > 0
}

@HiltViewModel
class StatsViewModel @Inject constructor(repo: WalletRepository) : ViewModel() {
    private val params = MutableStateFlow(StatsParams())

    val uiState: StateFlow<StatsUiState> =
        combine(repo.observeAll(), repo.observeAccounts(), params) { all, accs, p -> compute(all, accs, p) }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun setPeriod(p: Period) = params.update { it.copy(period = p, offset = 0) }
    fun shift(delta: Int) = params.update { it.copy(offset = (it.offset + delta).coerceAtMost(0)) }
    fun setAccount(id: Long?) = params.update { it.copy(accountId = id) }
    fun setBreakdown(t: TransactionType) = params.update { it.copy(breakdown = t) }
}

private fun rangeFor(period: Period, offset: Int, today: LocalDate): Pair<LocalDate, LocalDate> = when (period) {
    Period.WEEK -> {
        val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val start = today.with(TemporalAdjusters.previousOrSame(first)).plusWeeks(offset.toLong())
        start to start.plusDays(6)
    }
    Period.MONTH -> {
        val ym = YearMonth.from(today).plusMonths(offset.toLong())
        ym.atDay(1) to ym.atEndOfMonth()
    }
    Period.YEAR -> {
        val y = today.year + offset
        LocalDate.of(y, 1, 1) to LocalDate.of(y, 12, 31)
    }
}

private fun inRange(d: LocalDate, start: LocalDate, end: LocalDate) = !d.isBefore(start) && !d.isAfter(end)

private fun compute(all: List<TransactionWithDetails>, accs: List<AccountWithBalance>, p: StatsParams): StatsUiState {
    val zone = ZoneId.systemDefault()
    val locale = Locale.getDefault()
    val today = LocalDate.now(zone)
    val accounts = accs.map { it.account }
    val sel = p.accountId?.takeIf { id -> accounts.any { it.id == id } }
    val (start, end) = rangeFor(p.period, p.offset, today)
    val (pStart, pEnd) = rangeFor(p.period, p.offset - 1, today)

    val n = when (p.period) {
        Period.WEEK -> 7
        Period.MONTH -> end.dayOfMonth
        Period.YEAR -> 12
    }
    val inc = LongArray(n)
    val exp = LongArray(n)
    val prevN = when (p.period) {
        Period.WEEK -> 7
        Period.MONTH -> pEnd.dayOfMonth
        Period.YEAR -> 12
    }
    val prevExp = LongArray(prevN)
    val daySpent = HashSet<LocalDate>()
    val weekday = LongArray(7)
    var txCount = 0
    var expenseCount = 0
    val periodExpenses = ArrayList<TransactionWithDetails>()
    val expByCat = HashMap<Long?, Long>()
    val prevExpByCat = HashMap<Long?, Long>()
    val expCatInfo = HashMap<Long?, CategoryEntity?>()
    var income = 0L; var expense = 0L; var pIncome = 0L; var pExpense = 0L; var largest = 0L
    val byCat = HashMap<Long?, Long>()
    val catInfo = HashMap<Long?, CategoryEntity?>()

    for (item in all) {
        val t = item.transaction
        if (t.type == TransactionType.TRANSFER) continue
        if (sel == null) { if (!item.account.includeInTotal) continue } else if (item.account.id != sel) continue
        val d = Instant.ofEpochMilli(t.timestamp).atZone(zone).toLocalDate()
        val isIncome = t.type == TransactionType.INCOME
        if (inRange(d, start, end)) {
            val idx = if (p.period == Period.YEAR) d.monthValue - 1 else ChronoUnit.DAYS.between(start, d).toInt()
            txCount++
            if (isIncome) { income += t.amountMinor; inc[idx] += t.amountMinor }
            else {
                expense += t.amountMinor; exp[idx] += t.amountMinor; if (t.amountMinor > largest) largest = t.amountMinor
                expenseCount++
                daySpent += d
                weekday[d.dayOfWeek.value - 1] += t.amountMinor
                periodExpenses += item
                expByCat[t.categoryId] = (expByCat[t.categoryId] ?: 0L) + t.amountMinor
                if (!expCatInfo.containsKey(t.categoryId)) expCatInfo[t.categoryId] = item.category
            }
            if (t.type == p.breakdown) {
                byCat[t.categoryId] = (byCat[t.categoryId] ?: 0L) + t.amountMinor
                if (!catInfo.containsKey(t.categoryId)) catInfo[t.categoryId] = item.category
            }
        } else if (inRange(d, pStart, pEnd)) {
            if (isIncome) pIncome += t.amountMinor
            else {
                pExpense += t.amountMinor
                val pIdx = if (p.period == Period.YEAR) d.monthValue - 1 else ChronoUnit.DAYS.between(pStart, d).toInt()
                if (pIdx in 0 until prevN) prevExp[pIdx] += t.amountMinor
                prevExpByCat[t.categoryId] = (prevExpByCat[t.categoryId] ?: 0L) + t.amountMinor
                if (!expCatInfo.containsKey(t.categoryId)) expCatInfo[t.categoryId] = item.category
            }
        }
    }

    val dateFmt = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)
    val buckets = (0 until n).map { i ->
        when (p.period) {
            Period.WEEK -> BarBucket(start.plusDays(i.toLong()).dayOfWeek.getDisplayName(JTextStyle.SHORT, locale),
                start.plusDays(i.toLong()).format(dateFmt), inc[i], exp[i])
            Period.MONTH -> BarBucket((i + 1).toString(), start.plusDays(i.toLong()).format(dateFmt), inc[i], exp[i])
            Period.YEAR -> {
                val m = Month.of(i + 1)
                BarBucket(m.getDisplayName(JTextStyle.SHORT, locale), m.getDisplayName(JTextStyle.FULL, locale) + " " + start.year, inc[i], exp[i])
            }
        }
    }

    val breakdownTotal = byCat.values.sum()
    val slices = byCat.entries.sortedByDescending { it.value }.map { (id, total) ->
        val c = catInfo[id]
        CategorySlice(c?.name, c?.iconKey ?: "more", c?.colorArgb ?: 0xFF868E96.toInt(), total, if (breakdownTotal > 0) total.toFloat() / breakdownTotal else 0f)
    }

    val rangeLabel = when (p.period) {
        Period.WEEK -> {
            val f = DateTimeFormatter.ofPattern("MMM d", locale)
            start.format(f) + " – " + end.format(f)
        }
        Period.MONTH -> start.format(DateTimeFormatter.ofPattern("MMMM yyyy", locale))
        Period.YEAR -> start.year.toString()
    }
    val isCurrent = inRange(today, start, end)
    val lastDay = if (isCurrent) today else end
    val dayCount = (ChronoUnit.DAYS.between(start, lastDay) + 1).coerceAtLeast(1)
    val totalDays = ChronoUnit.DAYS.between(start, end) + 1
    val projected = if (isCurrent && dayCount < totalDays && expense > 0) expense * totalDays / dayCount else null

    // Pace: cumulative spend per bucket. The current period stops at today.
    val lastIdx = if (!isCurrent) n - 1 else if (p.period == Period.YEAR) today.monthValue - 1 else ChronoUnit.DAYS.between(start, today).toInt()
    var acc = 0L
    val paceCurrent = (0..lastIdx.coerceIn(0, n - 1)).map { acc += exp[it]; acc }
    acc = 0L
    val pacePrevious = prevExp.map { acc += it; acc }

    val firstDow = WeekFields.of(locale).firstDayOfWeek
    val weekdayTotals = (0 until 7).map { i ->
        val dow = firstDow.plus(i.toLong())
        dow.getDisplayName(JTextStyle.SHORT, locale) to weekday[dow.value - 1]
    }

    val changes = (expByCat.keys + prevExpByCat.keys).map { id ->
        val c = expCatInfo[id]
        CategoryChange(c?.name, c?.iconKey ?: "more", c?.colorArgb ?: 0xFF868E96.toInt(), expByCat[id] ?: 0L, prevExpByCat[id] ?: 0L)
    }.filter { it.delta != 0L && it.previous > 0 }.sortedByDescending { abs(it.delta) }.take(4)

    return StatsUiState(
        isLoading = false,
        params = p.copy(accountId = sel),
        rangeLabel = rangeLabel,
        accounts = accounts,
        currencyCode = accounts.firstOrNull()?.currencyCode ?: defaultCurrencyCode(),
        income = income, expense = expense, prevIncome = pIncome, prevExpense = pExpense,
        buckets = buckets, slices = slices, breakdownTotal = breakdownTotal,
        avgPerDayExpense = expense / dayCount,
        largestExpense = largest,
        txCount = txCount,
        avgExpensePerTx = if (expenseCount > 0) expense / expenseCount else 0L,
        noSpendDays = (dayCount.toInt() - daySpent.count { !it.isAfter(lastDay) }).coerceAtLeast(0),
        elapsedDays = dayCount.toInt(),
        projectedExpense = projected,
        paceCurrent = paceCurrent,
        pacePrevious = pacePrevious,
        paceLabels = buckets.map { it.label },
        weekdayTotals = weekdayTotals,
        topExpenses = periodExpenses.sortedByDescending { it.transaction.amountMinor }.take(5),
        categoryChanges = changes,
        balanceTrend = balanceTrend(all, accs, sel, today, zone, locale),
    )
}

/**
 * Month-end balances for the last 12 months, computed backwards from today's balance so the line always ends at
 * the real current balance. Scope: the selected account, or every account counted in the total.
 */
private fun balanceTrend(
    all: List<TransactionWithDetails>,
    accs: List<AccountWithBalance>,
    sel: Long?,
    today: LocalDate,
    zone: ZoneId,
    locale: Locale,
): List<TrendPoint> {
    val scope = accs.filter { if (sel == null) it.account.includeInTotal else it.account.id == sel }.map { it.account.id }.toSet()
    if (scope.isEmpty()) return emptyList()
    val current = accs.filter { it.account.id in scope }.sumOf { it.balanceMinor }
    fun delta(item: TransactionWithDetails): Long {
        val t = item.transaction
        return when (t.type) {
            TransactionType.INCOME -> if (t.accountId in scope) t.amountMinor else 0L
            TransactionType.EXPENSE -> if (t.accountId in scope) -t.amountMinor else 0L
            TransactionType.TRANSFER -> {
                val incoming = if (t.toAccountId?.let { it in scope } == true) t.amountMinor else 0L
                val outgoing = if (t.accountId in scope) t.amountMinor else 0L
                incoming - outgoing
            }
        }
    }
    val thisMonth = YearMonth.from(today)
    val fmt = DateTimeFormatter.ofPattern("MMM", locale)
    // after[i] = net change after the end of month (thisMonth - i)
    val months = (11 downTo 0).map { thisMonth.minusMonths(it.toLong()) }
    val ends = months.map { if (it == thisMonth) today else it.atEndOfMonth() }
    val changeAfter = LongArray(months.size)
    for (item in all) {
        val dlt = delta(item)
        if (dlt == 0L) continue
        val d = Instant.ofEpochMilli(item.transaction.timestamp).atZone(zone).toLocalDate()
        for (i in ends.indices) if (d.isAfter(ends[i])) changeAfter[i] += dlt
    }
    return months.mapIndexed { i, ym -> TrendPoint(ym.atDay(1).format(fmt), current - changeAfter[i]) }
}

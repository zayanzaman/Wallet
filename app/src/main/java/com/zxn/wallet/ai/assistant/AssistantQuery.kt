package com.zxn.wallet.ai.assistant

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/** The ONLY things the assistant can do: a closed set of read-only questions about the user's data. */
sealed interface AssistantQuery {
    data class Spent(val period: AssistantPeriod, val categoryId: Long? = null, val accountId: Long? = null) : AssistantQuery
    data class Earned(val period: AssistantPeriod, val categoryId: Long? = null, val accountId: Long? = null) : AssistantQuery
    data class Net(val period: AssistantPeriod, val accountId: Long? = null) : AssistantQuery
    data class TopCategories(val period: AssistantPeriod) : AssistantQuery
    data class Compare(val period: AssistantPeriod) : AssistantQuery
    data class BiggestExpense(val period: AssistantPeriod) : AssistantQuery
    data class DailyAverage(val period: AssistantPeriod) : AssistantQuery
    data class Balance(val accountId: Long? = null) : AssistantQuery
    data object BudgetStatus : AssistantQuery
}

sealed interface AssistantPeriod {
    data object Today : AssistantPeriod
    data object Yesterday : AssistantPeriod
    data class Week(val offset: Int) : AssistantPeriod
    data class Month(val offset: Int) : AssistantPeriod
    data class Year(val offset: Int) : AssistantPeriod
    data class LastDays(val n: Int) : AssistantPeriod
    /** Explicit date range, e.g. "in March". [label] is a ready-to-show phrase such as "in March 2026". */
    data class Range(val start: LocalDate, val end: LocalDate, val label: String? = null) : AssistantPeriod

    /** Inclusive date range. */
    fun range(today: LocalDate, locale: Locale = Locale.getDefault()): Pair<LocalDate, LocalDate> = when (this) {
        Today -> today to today
        Yesterday -> today.minusDays(1).let { it to it }
        is Week -> {
            val first: DayOfWeek = WeekFields.of(locale).firstDayOfWeek
            val start = today.with(TemporalAdjusters.previousOrSame(first)).plusWeeks(offset.toLong())
            start to start.plusDays(6)
        }
        is Month -> YearMonth.from(today).plusMonths(offset.toLong()).let { it.atDay(1) to it.atEndOfMonth() }
        is Year -> LocalDate.of(today.year + offset, 1, 1) to LocalDate.of(today.year + offset, 12, 31)
        is LastDays -> today.minusDays((n - 1).toLong()) to today
        is Range -> start to end
    }

    /** The equivalent period immediately before this one (used by "compare"). */
    fun previous(): AssistantPeriod = when (this) {
        Today -> Yesterday
        Yesterday -> LastDays(1) // handled specially in the executor via range shift
        is Week -> Week(offset - 1)
        is Month -> Month(offset - 1)
        is Year -> Year(offset - 1)
        is LastDays -> this
        is Range -> {
            val len = java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1
            Range(start.minusDays(len), start.minusDays(1))
        }
    }
}

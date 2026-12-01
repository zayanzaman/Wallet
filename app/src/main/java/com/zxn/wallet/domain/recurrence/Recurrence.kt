package com.zxn.wallet.domain.recurrence

import com.zxn.wallet.domain.model.Frequency
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Occurrences are always computed from the original start date, so "monthly on the 31st" never drifts. */
object Recurrence {
    fun occurrence(start: LocalDate, f: Frequency, interval: Int, n: Long): LocalDate = when (f) {
        Frequency.DAILY -> start.plusDays(n * interval)
        Frequency.WEEKLY -> start.plusWeeks(n * interval)
        Frequency.MONTHLY -> start.plusMonths(n * interval)
        Frequency.YEARLY -> start.plusYears(n * interval)
    }

    /** First occurrence strictly after [after]. */
    fun nextDue(start: LocalDate, f: Frequency, interval: Int, after: LocalDate): LocalDate {
        val i = interval.coerceAtLeast(1)
        val estimate = when (f) {
            Frequency.DAILY -> ChronoUnit.DAYS.between(start, after) / i
            Frequency.WEEKLY -> ChronoUnit.DAYS.between(start, after) / (7L * i)
            Frequency.MONTHLY -> ChronoUnit.MONTHS.between(start, after) / i
            Frequency.YEARLY -> ChronoUnit.YEARS.between(start, after) / i
        }
        var n = (estimate - 1).coerceAtLeast(0)
        while (!occurrence(start, f, i, n).isAfter(after)) n++
        return occurrence(start, f, i, n)
    }

    /** First occurrence on or after [date] (start itself if [date] is not after it). */
    fun firstOnOrAfter(start: LocalDate, f: Frequency, interval: Int, date: LocalDate): LocalDate =
        if (!date.isAfter(start)) start else nextDue(start, f, interval, date.minusDays(1))
}

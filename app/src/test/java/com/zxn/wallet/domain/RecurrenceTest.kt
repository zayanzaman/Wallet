package com.zxn.wallet.domain

import com.zxn.wallet.domain.model.Frequency
import com.zxn.wallet.domain.recurrence.Recurrence
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurrenceTest {
    private fun d(s: String) = LocalDate.parse(s)

    @Test fun daily_interval() =
        assertEquals(d("2026-01-04"), Recurrence.nextDue(d("2026-01-01"), Frequency.DAILY, 3, d("2026-01-01")))

    @Test fun weekly() =
        assertEquals(d("2026-01-15"), Recurrence.nextDue(d("2026-01-01"), Frequency.WEEKLY, 1, d("2026-01-08")))

    @Test fun monthly_clamps_without_drift() {
        val start = d("2026-01-31")
        assertEquals(d("2026-02-28"), Recurrence.nextDue(start, Frequency.MONTHLY, 1, d("2026-01-31")))
        assertEquals(d("2026-03-31"), Recurrence.nextDue(start, Frequency.MONTHLY, 1, d("2026-02-28")))
    }

    @Test fun yearly_leap_day() {
        val start = d("2024-02-29")
        assertEquals(d("2025-02-28"), Recurrence.nextDue(start, Frequency.YEARLY, 1, d("2024-02-29")))
        assertEquals(d("2028-02-29"), Recurrence.nextDue(start, Frequency.YEARLY, 1, d("2027-06-01")))
    }

    @Test fun firstOnOrAfter() {
        assertEquals(d("2026-03-05"), Recurrence.firstOnOrAfter(d("2026-03-05"), Frequency.MONTHLY, 1, d("2026-01-01")))
        assertEquals(d("2026-04-05"), Recurrence.firstOnOrAfter(d("2026-01-05"), Frequency.MONTHLY, 1, d("2026-03-06")))
        assertEquals(d("2026-03-05"), Recurrence.firstOnOrAfter(d("2026-01-05"), Frequency.MONTHLY, 1, d("2026-03-05")))
    }
}

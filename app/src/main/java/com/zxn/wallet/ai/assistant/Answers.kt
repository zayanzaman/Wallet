package com.zxn.wallet.ai.assistant

import java.time.LocalDate

/** Facts computed by Kotlin code from the user's data. The text shown to the user is built from these only. */
sealed interface Answer {
    val currency: String

    data class Spent(val period: AssistantPeriod, val scope: String?, val totalMinor: Long, override val currency: String) : Answer
    data class Earned(val period: AssistantPeriod, val scope: String?, val totalMinor: Long, override val currency: String) : Answer
    data class Net(val period: AssistantPeriod, val incomeMinor: Long, val expenseMinor: Long, override val currency: String) : Answer
    data class Top(val period: AssistantPeriod, val rows: List<Row>, override val currency: String) : Answer {
        data class Row(val name: String?, val totalMinor: Long, val percent: Int)
    }
    data class Compare(val period: AssistantPeriod, val currentMinor: Long, val previousMinor: Long, override val currency: String) : Answer
    data class Biggest(val period: AssistantPeriod, val amountMinor: Long, val category: String?, val note: String, val date: LocalDate, override val currency: String) : Answer
    data class Average(val period: AssistantPeriod, val perDayMinor: Long, override val currency: String) : Answer
    data class Balance(val accountName: String?, val balanceMinor: Long, override val currency: String) : Answer
    data class Budgets(val rows: List<Row>, override val currency: String) : Answer {
        data class Row(val name: String?, val spentMinor: Long, val limitMinor: Long)
    }
    data class Nothing(val period: AssistantPeriod, override val currency: String) : Answer
}

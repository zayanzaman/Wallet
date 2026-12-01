package com.zxn.wallet.ai.assistant

import android.content.Context
import com.zxn.wallet.R
import com.zxn.wallet.util.Money
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.abs
import kotlin.math.roundToInt

/** Builds the user-visible text from computed facts + string resources. No model-generated text ever reaches the user. */
class AnswerFormatter(private val context: Context) {
    private fun s(id: Int, vararg a: Any) = context.getString(id, *a)

    fun periodLabel(p: AssistantPeriod): String = when (p) {
        AssistantPeriod.Today -> s(R.string.period_today)
        AssistantPeriod.Yesterday -> s(R.string.period_yesterday)
        is AssistantPeriod.Week -> when (p.offset) { 0 -> s(R.string.period_this_week); -1 -> s(R.string.period_last_week); else -> s(R.string.period_that) }
        is AssistantPeriod.Month -> when (p.offset) { 0 -> s(R.string.period_this_month); -1 -> s(R.string.period_last_month); else -> s(R.string.period_that) }
        is AssistantPeriod.Year -> when (p.offset) { 0 -> s(R.string.period_this_year); -1 -> s(R.string.period_last_year); else -> s(R.string.period_that) }
        is AssistantPeriod.Range -> p.label ?: s(R.string.period_that)
        is AssistantPeriod.LastDays -> context.resources.getQuantityString(R.plurals.period_last_days, p.n, p.n)
    }

    fun format(a: Answer): String {
        fun m(minor: Long) = Money.format(minor, a.currency)
        return when (a) {
            is Answer.Spent -> s(R.string.ans_spent, m(a.totalMinor), a.scope?.let { s(R.string.ans_on, it) } ?: "", periodLabel(a.period))
            is Answer.Earned -> s(R.string.ans_earned, m(a.totalMinor), a.scope?.let { s(R.string.ans_for, it) } ?: "", periodLabel(a.period))
            is Answer.Net -> s(R.string.ans_net, periodLabel(a.period), m(a.incomeMinor - a.expenseMinor), m(a.incomeMinor), m(a.expenseMinor))
            is Answer.Top -> s(R.string.ans_top_header, periodLabel(a.period)) + "\n" +
                a.rows.mapIndexed { i, r -> "${i + 1}. ${r.name ?: s(R.string.uncategorized)} — ${m(r.totalMinor)} (${r.percent}%)" }.joinToString("\n")
            is Answer.Compare -> {
                val change = when {
                    a.previousMinor <= 0 -> s(R.string.ans_no_baseline)
                    a.currentMinor == a.previousMinor -> s(R.string.ans_unchanged)
                    else -> {
                        val pct = ((a.currentMinor - a.previousMinor) * 100.0 / a.previousMinor).roundToInt()
                        (if (pct > 0) "↑ " else "↓ ") + abs(pct) + "%"
                    }
                }
                s(R.string.ans_compare, m(a.currentMinor), periodLabel(a.period), m(a.previousMinor), change)
            }
            is Answer.Biggest -> s(
                R.string.ans_biggest, periodLabel(a.period), m(a.amountMinor),
                listOf(a.category, a.note.ifBlank { null }).filterNotNull().joinToString(" · ").ifBlank { s(R.string.uncategorized) },
                a.date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)),
            )
            is Answer.Average -> s(R.string.ans_average, m(a.perDayMinor), periodLabel(a.period))
            is Answer.Balance -> if (a.accountName != null) s(R.string.ans_balance_account, a.accountName, m(a.balanceMinor)) else s(R.string.ans_balance_total, m(a.balanceMinor))
            is Answer.Budgets -> if (a.rows.isEmpty()) s(R.string.ans_no_budgets) else
                s(R.string.ans_budget_header) + "\n" + a.rows.joinToString("\n") { r ->
                    "• ${r.name ?: s(R.string.budgets_overall)}: ${m(r.spentMinor)} / ${m(r.limitMinor)} (${(r.spentMinor * 100.0 / r.limitMinor).roundToInt()}%)"
                }
            is Answer.Nothing -> s(R.string.ans_nothing, periodLabel(a.period))
        }
    }
}

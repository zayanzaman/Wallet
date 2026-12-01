package com.zxn.wallet.ai.assistant

import com.zxn.wallet.ai.text.TextNormalizer
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.AccountWithBalance
import com.zxn.wallet.data.local.entity.BudgetEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.RecurringRuleEntity
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.fractionDigits
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.math.roundToInt

class FactsPack(val text: String, val numbers: List<Double>, val vocabulary: Set<String>)

data class FactsInput(
    val today: LocalDate,
    val currency: String,
    val accounts: List<AccountWithBalance>,
    val categories: List<CategoryEntity>,
    val txs: List<TransactionWithDetails>,
    val budgets: List<BudgetEntity>,
    val recurring: List<RecurringRuleEntity>,
    val focusCategory: CategoryEntity? = null,
    val focusAccount: AccountEntity? = null,
    val focusRange: Pair<LocalDate, LocalDate>? = null,
    val focusLabel: String? = null,
    /** Deterministically computed answer to the question (if the rule parser understood it). */
    val verifiedAnswer: String? = null,
    val zone: ZoneId = ZoneId.systemDefault(),
)

/**
 * Builds the compact, sanitised "DATA" block the model answers from. Contains only aggregates and
 * category/account names (letters/digits only) — never transaction notes — so stored text cannot inject instructions.
 * Every amount is registered so replies can be checked against it (see NumberGrounding).
 */
object FactsBuilder {
    private class Ctx(val currency: String) {
        val numbers = ArrayList<Double>()
        fun m(minor: Long): String {
            numbers += BigDecimal.valueOf(minor, Money.fractionDigits(currency)).toDouble()
            return Money.format(minor, currency)
        }
        fun n(v: Int): String { numbers += v.toDouble(); return v.toString() }
    }

    fun clean(name: String) = name.filter { it.isLetterOrDigit() || it == ' ' || it == '&' || it == '-' }.trim().take(30)

    fun build(i: FactsInput, maxChars: Int = 3000): FactsPack {
        val c = Ctx(i.currency)
        fun date(t: TransactionWithDetails) = Instant.ofEpochMilli(t.transaction.timestamp).atZone(i.zone).toLocalDate()
        val cum = i.txs.filter { it.transaction.type != TransactionType.TRANSFER && it.account.includeInTotal }
        fun inc(l: List<TransactionWithDetails>) = l.filter { it.transaction.type == TransactionType.INCOME }.sumOf { it.transaction.amountMinor }
        fun exp(l: List<TransactionWithDetails>) = l.filter { it.transaction.type == TransactionType.EXPENSE }.sumOf { it.transaction.amountMinor }
        fun catName(t: TransactionWithDetails) = t.category?.name?.let(::clean) ?: "Uncategorized"
        fun top(l: List<TransactionWithDetails>, n: Int): String {
            val e = l.filter { it.transaction.type == TransactionType.EXPENSE }
            val total = e.sumOf { it.transaction.amountMinor }
            if (total <= 0) return "none"
            return e.groupBy { catName(it) }.map { it.key to it.value.sumOf { t -> t.transaction.amountMinor } }
                .sortedByDescending { it.second }.take(n)
                .joinToString("; ") { (name, sum) -> "$name ${c.m(sum)} (${c.n((sum * 100.0 / total).roundToInt())}%)" }
        }
        fun between(a: LocalDate, b: LocalDate, src: List<TransactionWithDetails> = cum) = src.filter { val d = date(it); !d.isBefore(a) && !d.isAfter(b) }

        val thisM = YearMonth.from(i.today)
        val lastM = thisM.minusMonths(1)
        val thisTx = between(thisM.atDay(1), i.today)
        val lastTx = between(lastM.atDay(1), lastM.atEndOfMonth())
        val daysElapsed = i.today.dayOfMonth

        val sections = mutableListOf<String>()
        sections += "Today: ${i.today}. Currency: ${i.currency}. 'This month' means ${thisM} up to today."
        i.verifiedAnswer?.let { v ->
            c.numbers += NumberGrounding.extract(v)
            sections += "Verified result for the user's question (computed by the app, trustworthy): $v"
        }
        if (i.focusRange != null) {
            val (a, b) = i.focusRange
            val r = between(a, b)
            sections += "Period ${i.focusLabel ?: "$a to $b"} ($a to $b): income ${c.m(inc(r))}, expenses ${c.m(exp(r))}, net ${c.m(inc(r) - exp(r))}. Top categories: ${top(r, 5)}."
        }
        i.focusCategory?.let { cat ->
            val months = (5 downTo 0).map { thisM.minusMonths(it.toLong()) }
            val line = months.joinToString("; ") { ym ->
                val s = cum.filter { it.transaction.categoryId == cat.id && YearMonth.from(date(it)) == ym }
                "$ym ${c.m(if (cat.type == TransactionType.EXPENSE) exp(s) else inc(s))}"
            }
            sections += "Category '${clean(cat.name)}' (${cat.type.name.lowercase()}) by month: $line."
        }
        i.focusAccount?.let { a ->
            val bal = i.accounts.firstOrNull { it.account.id == a.id }?.balanceMinor ?: 0L
            val mine = i.txs.filter { it.transaction.type != TransactionType.TRANSFER && it.account.id == a.id && YearMonth.from(date(it)) == thisM }
            sections += "Account '${clean(a.name)}': balance ${c.m(bal)}; this month income ${c.m(inc(mine))}, expenses ${c.m(exp(mine))}."
        }

        // This month vs last month
        val projected = if (daysElapsed >= 3) exp(thisTx) * thisM.lengthOfMonth() / daysElapsed else null
        val change = if (exp(lastTx) > 0) ((exp(thisTx) - exp(lastTx)) * 100.0 / exp(lastTx)).roundToInt() else null
        sections += buildString {
            append("This month so far: income ${c.m(inc(thisTx))}, expenses ${c.m(exp(thisTx))}, net ${c.m(inc(thisTx) - exp(thisTx))}. ")
            append("Average spending per day: ${c.m(exp(thisTx) / daysElapsed)}. ")
            projected?.let { append("Projected month-end spending at this pace: ${c.m(it)}. ") }
            append("Last month: income ${c.m(inc(lastTx))}, expenses ${c.m(exp(lastTx))}, net ${c.m(inc(lastTx) - exp(lastTx))}. ")
            change?.let { append("Spending vs last month so far: ${if (it >= 0) "+" else ""}${c.n(it)}% (last month was a full month).") }
        }
        sections += "Top spending categories this month: ${top(thisTx, 5)}. Last month: ${top(lastTx, 3)}."

        // Budgets
        if (i.budgets.isNotEmpty()) {
            val byCat = thisTx.filter { it.transaction.type == TransactionType.EXPENSE }.groupBy { it.transaction.categoryId }.mapValues { (_, v) -> v.sumOf { it.transaction.amountMinor } }
            val names = i.categories.associate { it.id to clean(it.name) }
            sections += "Budgets this month: " + i.budgets.joinToString("; ") { b ->
                val spent = if (b.categoryId == null) exp(thisTx) else byCat[b.categoryId] ?: 0L
                "${b.categoryId?.let { names[it] } ?: "Overall"} spent ${c.m(spent)} of ${c.m(b.limitMinor)} (${c.n((spent * 100.0 / b.limitMinor).roundToInt())}%)"
            } + "."
        } else sections += "Budgets: none set."

        // Accounts
        val total = i.accounts.filter { it.account.includeInTotal }.sumOf { it.balanceMinor }
        sections += "Accounts: " + i.accounts.joinToString("; ") { "${clean(it.account.name)} ${c.m(it.balanceMinor)}${if (it.account.includeInTotal) "" else " (not in total)"}" } + ". Total balance: ${c.m(total)}."

        // Recurring
        val rules = i.recurring.filter { it.isActive }.take(6)
        sections += if (rules.isEmpty()) "Recurring rules: none." else "Recurring rules: " + rules.joinToString("; ") { r ->
            val name = r.categoryId?.let { id -> i.categories.firstOrNull { it.id == id }?.name?.let(::clean) } ?: "Item"
            "$name ${if (r.type == TransactionType.INCOME) "income" else "expense"} ${c.m(r.amountMinor)} every ${r.intervalCount} ${r.frequency.name.lowercase()}, next ${LocalDate.ofEpochDay(r.nextDueEpochDay)}"
        } + "."

        // Biggest expenses + history
        val big = thisTx.filter { it.transaction.type == TransactionType.EXPENSE }.sortedByDescending { it.transaction.amountMinor }.take(3)
        if (big.isNotEmpty()) sections += "Biggest expenses this month: " + big.joinToString("; ") { "${catName(it)} ${c.m(it.transaction.amountMinor)} on ${date(it)}" } + "."
        sections += "Monthly history (income/expenses): " + (5 downTo 1).joinToString("; ") { k ->
            val ym = thisM.minusMonths(k.toLong()); val s = between(ym.atDay(1), ym.atEndOfMonth())
            "$ym ${c.m(inc(s))}/${c.m(exp(s))}"
        } + "."

        // Fit the budget of characters (earlier sections have priority)
        val out = StringBuilder()
        for (s in sections) { if (out.length + s.length + 1 > maxChars) break; out.append(s).append('\n') }

        val vocab = (i.categories.map { it.name } + i.accounts.map { it.account.name }).flatMap { TextNormalizer.words(it) }.toSet()
        return FactsPack(out.toString().trim(), c.numbers, vocab)
    }

    /** Deterministic summary for basic mode ("how am I doing?"). */
    fun overview(i: FactsInput): String {
        val pack = build(i.copy(verifiedAnswer = null, focusCategory = null, focusAccount = null, focusRange = null), 1200)
        return pack.text.lines().drop(1).take(3).joinToString("\n")
    }
}

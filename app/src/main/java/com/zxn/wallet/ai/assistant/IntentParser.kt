package com.zxn.wallet.ai.assistant

import com.zxn.wallet.ai.suggest.SeedKeywords
import com.zxn.wallet.ai.text.TextNormalizer
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

data class Entities(val categories: List<CategoryEntity>, val accounts: List<AccountEntity>)

sealed interface Parsed {
    data class Ok(val query: AssistantQuery) : Parsed
    /** Looks like a money question but we couldn't map it (candidate for the optional LLM router). */
    data object Unknown : Parsed
    /** Nothing to do with the user's finances → refuse without involving any model. */
    data object OffTopic : Parsed
}

object IntentParser {
    /** Words that make a question "about money in this app". Generic words ("how much", "top") are NOT enough on their own. */
    private val strongFinance = setOf(
        "spend", "spent", "spending", "expense", "expenses", "income", "earn", "earned", "earning", "earnings", "salary",
        "money", "cash", "balance", "balances", "budget", "budgets", "save", "saved", "savings", "net", "transaction",
        "transactions", "category", "categories", "account", "accounts", "wallet", "paid", "pay", "cost", "costs",
        "bought", "buy", "purchase", "purchases", "bill", "bills", "debt", "afford", "profit", "revenue", "payment",
        "payments", "finance", "finances", "financial", "expensive", "cheap", "owe", "left",
    )

    fun parse(input: String, e: Entities): Parsed {
        val lower = TextNormalizer.lower(input)
        val words = TextNormalizer.words(input).toSet()
        val category = matchCategory(lower, words, e.categories)
        val account = matchAccount(lower, e.accounts)
        val onTopic = words.any { it in strongFinance } || category != null || account != null
        if (!onTopic) return Parsed.OffTopic

        val period = parsePeriod(lower, LocalDate.now())
        val p = period ?: AssistantPeriod.Month(0)
        fun has(vararg k: String) = k.any { lower.contains(it) }

        val q: AssistantQuery? = when {
            "budget" in words || "budgets" in words -> AssistantQuery.BudgetStatus
            has("balance", "net worth", "how much money do i have", "how much do i have", "how much cash") -> AssistantQuery.Balance(account?.id)
            has("compare", "versus", " vs ", "than last", "compared", "difference between", "more than last", "less than last") -> AssistantQuery.Compare(p)
            has("top categor", "breakdown", "where did my money go", "where does my money go", "biggest categor", "spend the most", "spent the most", "most on") -> AssistantQuery.TopCategories(p)
            has("biggest", "largest", "most expensive", "highest") && !has("categor") -> AssistantQuery.BiggestExpense(p)
            has("average", " avg", "per day", "daily") -> AssistantQuery.DailyAverage(p)
            "net" in words || has("saved", "savings", "left over", "surplus", "deficit", "profit") -> AssistantQuery.Net(p, account?.id)
            words.any { it.startsWith("earn") } || has("income", "made", "received", "salary", "paid me", "revenue") -> AssistantQuery.Earned(p, category?.id, account?.id)
            has("spend", "spent", "spending", "cost", "paid", "expense", "bought", "purchase") -> AssistantQuery.Spent(p, category?.id, account?.id)
            has("how much") && (category != null || account != null) -> AssistantQuery.Spent(p, category?.id, account?.id)
            else -> null
        }
        return if (q != null) Parsed.Ok(q) else Parsed.Unknown
    }

    private val monthNames = listOf("january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december")
    private val monthRegex = Regex("""(?:in|during|for|of)\s+(${monthNames.joinToString("|")}|jan|feb|apr|jun|jul|aug|sept?|oct|nov|dec)(?:\s+(\d{4}))?""")

    fun parsePeriod(lower: String, today: LocalDate = LocalDate.now()): AssistantPeriod? {
        monthRegex.find(lower)?.let { m ->
            val key = m.groupValues[1]
            val idx = monthNames.indexOfFirst { it.startsWith(key.take(3)) } + 1
            if (idx > 0) {
                val year = m.groupValues[2].toIntOrNull() ?: if (idx > today.monthValue) today.year - 1 else today.year
                val ym = YearMonth.of(year, idx)
                return AssistantPeriod.Range(ym.atDay(1), ym.atEndOfMonth(), "in " + ym.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())))
            }
        }
        Regex("""(?:last|past|previous)\s+(\d{1,3})\s+days?""").find(lower)?.let {
            return AssistantPeriod.LastDays(it.groupValues[1].toInt().coerceIn(1, 365))
        }
        return when {
            "today" in lower -> AssistantPeriod.Today
            "yesterday" in lower -> AssistantPeriod.Yesterday
            "past week" in lower -> AssistantPeriod.LastDays(7)
            "past month" in lower -> AssistantPeriod.LastDays(30)
            "last week" in lower || "previous week" in lower -> AssistantPeriod.Week(-1)
            "this week" in lower -> AssistantPeriod.Week(0)
            "last month" in lower || "previous month" in lower -> AssistantPeriod.Month(-1)
            "this month" in lower || "current month" in lower -> AssistantPeriod.Month(0)
            "last year" in lower || "previous year" in lower -> AssistantPeriod.Year(-1)
            "this year" in lower || "year to date" in lower || "ytd" in lower -> AssistantPeriod.Year(0)
            else -> null
        }
    }

    private val ignoredNameWords = setOf("other", "and", "the", "misc")

    /** Longest matching category name / name-word / seed synonym wins. */
    fun matchCategory(lower: String, words: Set<String>, categories: List<CategoryEntity>): CategoryEntity? {
        var best: CategoryEntity? = null
        var bestLen = 0
        for (c in categories) {
            val name = TextNormalizer.lower(c.name)
            val candidates = buildList {
                add(name)
                addAll(TextNormalizer.words(name).filter { it.length >= 3 && it !in ignoredNameWords })
                c.defaultKey?.let { addAll(SeedKeywords.byKey[it].orEmpty()) }
            }
            for (cand in candidates) {
                val hit = if (cand.contains(' ')) lower.contains(cand) else (cand in words || (cand.length >= 5 && words.any { it.startsWith(cand.take(5)) && it.length <= cand.length + 2 }))
                if (hit && cand.length > bestLen) { best = c; bestLen = cand.length }
            }
        }
        return best
    }

    fun matchAccount(lower: String, accounts: List<AccountEntity>): AccountEntity? =
        accounts.filter { lower.contains(TextNormalizer.lower(it.name)) }.maxByOrNull { it.name.length }
}

package com.zxn.wallet.ai

import com.zxn.wallet.ai.assistant.AssistantPeriod
import com.zxn.wallet.ai.assistant.AssistantQuery
import com.zxn.wallet.ai.assistant.Entities
import com.zxn.wallet.ai.assistant.IntentParser
import com.zxn.wallet.ai.assistant.Parsed
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.domain.model.AccountType
import com.zxn.wallet.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntentParserTest {
    private val food = CategoryEntity(1, "Food & Drink", TransactionType.EXPENSE, "restaurant", 0, defaultKey = "food")
    private val transport = CategoryEntity(2, "Transport", TransactionType.EXPENSE, "transport", 0, defaultKey = "transport")
    private val cash = AccountEntity(1, "Cash", AccountType.CASH, "USD", 0, 0, "cash")
    private val e = Entities(listOf(food, transport), listOf(cash))

    private fun q(s: String) = (IntentParser.parse(s, e) as? Parsed.Ok)?.query

    @Test fun spent_on_category_with_period() =
        assertEquals(AssistantQuery.Spent(AssistantPeriod.Month(-1), 1, null), q("How much did I spend on food last month?"))

    @Test fun synonym_resolves_category() =
        assertEquals(AssistantQuery.Spent(AssistantPeriod.Week(0), 1, null), q("what did I spend on coffee this week"))

    @Test fun balance_and_budget() {
        assertEquals(AssistantQuery.Balance(1), q("what's my cash balance"))
        assertEquals(AssistantQuery.BudgetStatus, q("how are my budgets doing"))
    }

    @Test fun month_name_period() {
        val p = IntentParser.parsePeriod("how much did i spend in march 2026", java.time.LocalDate.of(2026, 10, 27))
        assertEquals(java.time.LocalDate.of(2026, 3, 1), (p as AssistantPeriod.Range).start)
    }

    @Test fun last_n_days() =
        assertEquals(AssistantQuery.Spent(AssistantPeriod.LastDays(10), null, null), q("how much did I spend in the last 10 days"))

    @Test fun internet_is_not_net() {
        // "internet" must not trigger the Net intent
        assertTrue(q("how much did I spend on the internet bill") is AssistantQuery.Spent)
    }

    @Test fun off_topic_is_refused_without_model() {
        assertEquals(Parsed.OffTopic, IntentParser.parse("write me a poem about the moon", e))
        assertEquals(Parsed.OffTopic, IntentParser.parse("what is the capital of France", e))
    }
}

package com.zxn.wallet.ai.assistant

import com.zxn.wallet.ai.suggest.SeedKeywords
import com.zxn.wallet.ai.text.TextNormalizer

enum class Gate { ON_TOPIC, UNSURE, OFF_TOPIC }

/**
 * Cheap, model-free relevance check. Allowed scope = the user's own finances + how to use this app.
 *  - ON_TOPIC: clear money / app vocabulary
 *  - UNSURE: ambiguous words (category names, follow-ups); the model's system prompt makes the final call
 *  - OFF_TOPIC: no relevant vocabulary at all → refused without involving any model
 */
object TopicGate {
    val financeWords = setOf(
        "spend", "spent", "spending", "expense", "expenses", "income", "earn", "earned", "earning", "earnings", "salary",
        "money", "cash", "balance", "balances", "budget", "budgets", "save", "saved", "saving", "savings", "net",
        "transaction", "transactions", "category", "categories", "account", "accounts", "wallet", "paid", "pay", "cost",
        "costs", "bought", "buy", "purchase", "purchases", "bill", "bills", "debt", "afford", "profit", "revenue",
        "payment", "payments", "finance", "finances", "financial", "expensive", "cheap", "owe", "rent", "subscription",
        "subscriptions", "recurring", "transfer", "transfers", "forecast", "habit", "habits", "cut", "reduce", "goal",
        "emergency", "invest", "investing", "loan", "credit", "card", "cards", "groceries", "price", "prices", "overspend", "overspending",
    )
    val appWords = setOf(
        "app", "screen", "tab", "settings", "button", "feature", "features", "add", "edit", "delete", "create", "archive",
        "stats", "statistics", "chart", "charts", "insight", "insights", "notification", "notifications", "reminder",
        "reminders", "dark", "mode", "export", "backup", "import", "assistant", "wallet", "home", "activity", "swipe", "undo",
        "keypad", "filter", "search", "currency", "currencies", "data", "private", "privacy", "offline",
        "note", "notes", "todo", "checklist", "ai", "gemini", "groq", "projection", "trend",
    )
    private val adviceWords = setOf("tip", "tips", "advice", "plan", "planning", "improve", "better", "doing", "track", "tracking", "month", "week", "year", "monthly", "weekly", "yearly")
    private val followUp = Regex("^(and|what about|how about|why|so|then|also|ok|okay|what|how|can|could|should|is|are|does|do|which)\\b|\\b(it|that|those|them|this|these)\\b")
    private val seedWords: Set<String> by lazy { SeedKeywords.byKey.values.flatten().flatMap { TextNormalizer.words(it) }.toSet() }

    /** Words used by OutputGuard to decide whether a model reply is plausibly about finance/the app. */
    val relevantWords: Set<String> get() = financeWords + appWords + adviceWords

    fun entityWords(e: Entities): Set<String> =
        (e.categories.map { it.name } + e.accounts.map { it.name }).flatMap { TextNormalizer.words(it) }.filter { it.length >= 3 }.toSet()

    fun classify(text: String, entityWords: Set<String>, previousOnTopic: Boolean): Gate {
        val words = TextNormalizer.words(text).toSet()
        if (words.any { it in financeWords || it in appWords }) return Gate.ON_TOPIC
        if (words.any { it in entityWords || it in seedWords }) return Gate.UNSURE
        if (previousOnTopic && words.size <= 8 && (followUp.containsMatchIn(TextNormalizer.lower(text)) || words.any { it in adviceWords })) return Gate.UNSURE
        if (words.any { it in adviceWords } && words.size <= 6) return Gate.UNSURE
        return Gate.OFF_TOPIC
    }
}

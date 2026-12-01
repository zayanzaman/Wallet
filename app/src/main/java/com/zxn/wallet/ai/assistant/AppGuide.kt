package com.zxn.wallet.ai.assistant

import com.zxn.wallet.ai.text.TextNormalizer

/** Ground truth about the app's features. Used to answer "how do I…" questions (by the model or directly in basic mode). */
object AppGuide {
    data class Topic(val id: String, val keywords: Set<String>, val text: String)

    val topics = listOf(
        Topic("transactions", setOf("add", "transaction", "expense", "income", "record", "log", "keypad", "edit", "delete", "swipe", "undo", "note", "date"),
            "Adding transactions: tap the + button on Home or Activity, choose Expense, Income or Transfer, type the amount on the keypad, then pick account, category, date and an optional note. Tap a transaction to edit or delete it. In the Activity tab you can search, filter by type, and swipe a row left to delete (Undo appears)."),
        Topic("transfers", setOf("transfer", "move", "between", "accounts"),
            "Transfers: choose Transfer in the + screen, pick From and To accounts. Transfers move money between your accounts and are not counted as income or expenses in Stats."),
        Topic("accounts", setOf("account", "accounts", "cash", "card", "transit", "pass", "bank", "balance", "archive", "total", "cumulative"),
            "Accounts: Settings → Accounts (or Manage on Home). Add cash, card, bank, transit pass or savings accounts with a colour and starting balance. Turn off 'Include in total balance' to keep an account (e.g. a transit pass) out of the Home total and the cumulative stats. Archiving hides an account but keeps its history."),
        Topic("categories", setOf("category", "categories", "custom", "icon", "colour", "color", "create"),
            "Categories: Settings → Categories. Create your own with an icon and colour, or edit the built-in ones. Archiving a category hides it from new transactions but keeps past ones. While typing a note, suggested categories appear under it; they are learned on your device from your own history."),
        Topic("recurring", setOf("recurring", "repeat", "subscription", "automatic", "automatically", "rent", "salary", "bill", "monthly", "weekly", "schedule"),
            "Recurring: Settings → Recurring → Add recurring. Set amount, account, category, repeat (daily, weekly, monthly, yearly, every N) and start/end dates. Entries are added automatically when due and whenever you open the app. A start date in the past adds the missed entries immediately. Use the switch to pause a rule. Reminders need notification permission."),
        Topic("budgets", setOf("budget", "budgets", "limit", "overspend", "overspending"),
            "Budgets: Settings → Budgets. Set one overall monthly limit and optional limits per category. Bars turn amber at 80% and red at 100%, and Home Insights warns you."),
        Topic("stats", setOf("stats", "statistics", "chart", "charts", "week", "month", "year", "compare", "graph", "donut", "bar", "trend", "pace", "weekday", "projection"),
            "Stats tab: switch Week/Month/Year and use the arrows to go back. Choose 'All accounts' for the cumulative view or a single account. You get net, income vs expenses with change vs the previous period, a cash-flow bar chart (tap a bar), a category donut, key numbers (average per day, savings rate, no-spend days), projected spending, a spending-pace line vs the previous period, biggest category changes, spending by weekday, top expenses and a 12-month balance trend."),
        Topic("assistant", setOf("assistant", "ask", "chat", "ai", "smart", "gemini", "nano", "groq", "key", "api"),
            "Ask AI (this assistant, its own tab): ask about your spending, income, balances and budgets, or how to use the app. Settings → AI assistant chooses what powers it: On-device (Gemini Nano on supported phones, or the optional offline AI model, Qwen 2.5 0.5B, a one-time download of about 550 MB that then runs without internet; otherwise basic questions only), or a free cloud AI (Google Gemini or Groq) with your own free API key. The key is stored encrypted on the phone. The offline model can be deleted in Settings → AI assistant. Chats are not saved."),
        Topic("privacy", setOf("privacy", "private", "data", "offline", "internet", "cloud", "sync", "secure", "safe"),
            "Privacy: your data is stored only on this device, with no account, ads or analytics. The internet is used only to download the optional offline AI model (nothing about you is sent) or if you turn on a cloud AI; then only totals, balances, budgets and category/account names are sent with your question, never transaction notes or your Notes."),
        Topic("notes", setOf("note", "notes", "todo", "to-do", "checklist", "list", "checkbox", "shopping", "reminder", "pin"),
            "Notes tab: tap + for a note, or To-do list for a checklist. Tick items to move them to Completed, pin important notes to the top and search across all notes. Notes are included in backups and are never shared with the AI."),
        Topic("backup", setOf("export", "backup", "restore", "csv", "import", "spreadsheet", "excel", "file", "transfer", "phone", "new"),
            "Backup & export: Settings → Back up data saves everything to a JSON file you choose; Restore backup replaces all current data with such a file (use it to move to a new phone). Export CSV saves transactions for spreadsheets; Import CSV adds transactions from a CSV (columns date, type, account, amount, optionally category, note). Files are only saved where you choose; nothing is uploaded."),
        Topic("security", setOf("lock", "pin", "biometric", "fingerprint", "face", "password", "security", "secure", "protect"),
            "App lock: Settings → App lock asks for fingerprint, face or your phone's screen lock when you open the app or return after 30 seconds. While it is on, screenshots and the recent-apps preview are blocked. Your phone needs a screen lock set up."),
        Topic("appearance", setOf("theme", "dark", "light", "mode", "appearance", "currency", "currencies", "euro", "dollar", "language"),
            "Appearance & currency: Settings → Appearance switches between system, light and dark. Settings → Currency relabels all accounts to another currency (amounts are not converted). Each Wallet uses one currency; multiple currencies and home-screen widgets are not available yet. The app is English only for now."),
    )

    fun retrieve(question: String, max: Int = 2): List<Topic> {
        val words = TextNormalizer.words(question).toSet()
        val scored = topics.map { it to it.keywords.count { k -> k in words } }.filter { it.second > 0 }.sortedByDescending { it.second }
        // "How am I doing", "how much did I…", "where did my money go" are questions about the user's money, not how-tos.
        val lower = TextNormalizer.lower(question)
        val aboutMoney = isMoneyQuestion(lower)
        val appWords = words.any { it in setOf("app", "feature", "button", "screen", "setting", "settings") }
        val appish = appWords || words.any { it == "how" || it == "where" }
        return when {
            aboutMoney && !appWords -> emptyList()
            scored.isNotEmpty() && (appish || scored.first().second >= 2 || words.size <= 4) -> scored.take(max).map { it.first }
            else -> emptyList()
        }
    }

    /** True for "how am I doing / how much / where did my money go" style questions (expects lower-cased text). */
    fun isMoneyQuestion(lower: String): Boolean = MONEY_QUESTION.containsMatchIn(lower)

    private val MONEY_QUESTION =Regex("""\b(how am i|how are my|how is my|how much|how many|how did i|where did (i|my)|where does my|where do i stand|where could i|where can i (cut|save))\b""")
}

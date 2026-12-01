package com.zxn.wallet.data.backup

import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.BudgetEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.NoteEntity
import com.zxn.wallet.data.local.entity.NoteItemEntity
import com.zxn.wallet.data.local.entity.RecurringRuleEntity
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.domain.model.AccountType
import com.zxn.wallet.domain.model.Frequency
import com.zxn.wallet.domain.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject

class BackupException(message: String) : Exception(message)

data class BackupData(
    val accounts: List<AccountEntity>,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val recurring: List<RecurringRuleEntity>,
    val budgets: List<BudgetEntity>,
    val notes: List<NoteEntity> = emptyList(),
    val noteItems: List<NoteItemEntity> = emptyList(),
    /** false for v1 files, which predate notes: restoring them leaves existing notes untouched. */
    val hasNotes: Boolean = true,
)

/**
 * JSON backup format (v1: finances, v2: + notes). The file is treated as UNTRUSTED input when restoring: strict types, enum whitelist,
 * size limits and referential integrity are all validated before anything touches the database.
 */
object BackupCodec {
    const val APP = "com.zxn.wallet"
    const val VERSION = 2
    private const val MAX_ROWS = 300_000

    fun encode(d: BackupData, exportedAt: Long = System.currentTimeMillis()): String = JSONObject().apply {
        put("app", APP); put("version", VERSION); put("exportedAt", exportedAt)
        put("accounts", JSONArray(d.accounts.map { a -> JSONObject().apply {
            put("id", a.id); put("name", a.name); put("type", a.type.name); put("currencyCode", a.currencyCode)
            put("initialBalanceMinor", a.initialBalanceMinor); put("colorArgb", a.colorArgb); put("iconKey", a.iconKey)
            put("includeInTotal", a.includeInTotal); put("isArchived", a.isArchived); put("sortOrder", a.sortOrder); put("createdAt", a.createdAt)
        } }))
        put("categories", JSONArray(d.categories.map { c -> JSONObject().apply {
            put("id", c.id); put("name", c.name); put("type", c.type.name); put("iconKey", c.iconKey); put("colorArgb", c.colorArgb)
            put("defaultKey", c.defaultKey ?: JSONObject.NULL); put("isArchived", c.isArchived); put("sortOrder", c.sortOrder)
        } }))
        put("transactions", JSONArray(d.transactions.map { t -> JSONObject().apply {
            put("id", t.id); put("accountId", t.accountId); put("toAccountId", t.toAccountId ?: JSONObject.NULL)
            put("categoryId", t.categoryId ?: JSONObject.NULL); put("type", t.type.name); put("amountMinor", t.amountMinor)
            put("timestamp", t.timestamp); put("note", t.note); put("recurringRuleId", t.recurringRuleId ?: JSONObject.NULL); put("createdAt", t.createdAt)
        } }))
        put("recurring", JSONArray(d.recurring.map { r -> JSONObject().apply {
            put("id", r.id); put("accountId", r.accountId); put("categoryId", r.categoryId ?: JSONObject.NULL); put("type", r.type.name)
            put("amountMinor", r.amountMinor); put("note", r.note); put("frequency", r.frequency.name); put("intervalCount", r.intervalCount)
            put("startEpochDay", r.startEpochDay); put("endEpochDay", r.endEpochDay ?: JSONObject.NULL)
            put("nextDueEpochDay", r.nextDueEpochDay); put("isActive", r.isActive)
        } }))
        put("budgets", JSONArray(d.budgets.map { b -> JSONObject().apply {
            put("id", b.id); put("categoryId", b.categoryId ?: JSONObject.NULL); put("limitMinor", b.limitMinor); put("createdAt", b.createdAt)
        } }))
        put("notes", JSONArray(d.notes.map { n -> JSONObject().apply {
            put("id", n.id); put("title", n.title); put("body", n.body); put("isChecklist", n.isChecklist); put("pinned", n.pinned)
            put("colorArgb", n.colorArgb); put("createdAt", n.createdAt); put("updatedAt", n.updatedAt)
        } }))
        put("noteItems", JSONArray(d.noteItems.map { ni -> JSONObject().apply {
            put("id", ni.id); put("noteId", ni.noteId); put("text", ni.text); put("checked", ni.checked); put("position", ni.position)
        } }))
    }.toString()

    fun decode(text: String): BackupData {
        val root = try { JSONObject(text) } catch (e: Exception) { throw BackupException("Not a valid backup file") }
        if (root.optString("app") != APP) throw BackupException("This file is not a Wallet backup")
        val version = root.optInt("version", -1)
        if (version !in 1..VERSION) throw BackupException("Unsupported backup version")

        fun arr(name: String): JSONArray = root.optJSONArray(name)?.also { if (it.length() > MAX_ROWS) throw BackupException("Too many entries in $name") }
            ?: throw BackupException("Missing section: $name")
        fun JSONObject.long(k: String): Long = try { getLong(k) } catch (e: Exception) { throw BackupException("Invalid field '$k'") }
        fun JSONObject.int(k: String): Int = try { getInt(k) } catch (e: Exception) { throw BackupException("Invalid field '$k'") }
        fun JSONObject.bool(k: String): Boolean = try { getBoolean(k) } catch (e: Exception) { throw BackupException("Invalid field '$k'") }
        fun JSONObject.str(k: String, max: Int): String = (try { getString(k) } catch (e: Exception) { throw BackupException("Invalid field '$k'") })
            .also { if (it.length > max) throw BackupException("Field '$k' too long") }
        fun JSONObject.longOrNull(k: String): Long? = if (!has(k) || isNull(k)) null else long(k)
        fun JSONObject.strOrNull(k: String, max: Int): String? = if (!has(k) || isNull(k)) null else str(k, max)
        fun <E : Enum<E>> JSONObject.enum(k: String, f: (String) -> E): E = try { f(getString(k)) } catch (e: Exception) { throw BackupException("Invalid value for '$k'") }

        val accounts = (0 until arr("accounts").length()).map { i -> arr("accounts").getJSONObject(i).let { o ->
            AccountEntity(o.long("id"), o.str("name", 100), o.enum("type") { AccountType.valueOf(it) }, o.str("currencyCode", 8),
                o.long("initialBalanceMinor"), o.int("colorArgb"), o.str("iconKey", 40), o.bool("includeInTotal"), o.bool("isArchived"), o.int("sortOrder"), o.long("createdAt"))
        } }
        val categories = (0 until arr("categories").length()).map { i -> arr("categories").getJSONObject(i).let { o ->
            CategoryEntity(o.long("id"), o.str("name", 100), o.enum("type") { TransactionType.valueOf(it) }, o.str("iconKey", 40), o.int("colorArgb"),
                o.strOrNull("defaultKey", 40), o.bool("isArchived"), o.int("sortOrder"))
        } }
        val transactions = (0 until arr("transactions").length()).map { i -> arr("transactions").getJSONObject(i).let { o ->
            TransactionEntity(o.long("id"), o.long("accountId"), o.longOrNull("toAccountId"), o.longOrNull("categoryId"), o.enum("type") { TransactionType.valueOf(it) },
                o.long("amountMinor"), o.long("timestamp"), o.str("note", 500), o.longOrNull("recurringRuleId"), o.long("createdAt"))
        } }
        val recurring = (0 until arr("recurring").length()).map { i -> arr("recurring").getJSONObject(i).let { o ->
            RecurringRuleEntity(o.long("id"), o.long("accountId"), o.longOrNull("categoryId"), o.enum("type") { TransactionType.valueOf(it) }, o.long("amountMinor"),
                o.str("note", 500), o.enum("frequency") { Frequency.valueOf(it) }, o.int("intervalCount"), o.long("startEpochDay"), o.longOrNull("endEpochDay"),
                o.long("nextDueEpochDay"), o.bool("isActive"))
        } }
        val budgets = (0 until arr("budgets").length()).map { i -> arr("budgets").getJSONObject(i).let { o ->
            BudgetEntity(o.long("id"), o.longOrNull("categoryId"), o.long("limitMinor"), o.long("createdAt"))
        } }

        val hasNotes = version >= 2
        val notes = if (!hasNotes) emptyList() else (0 until arr("notes").length()).map { i -> arr("notes").getJSONObject(i).let { o ->
            NoteEntity(o.long("id"), o.str("title", 200), o.str("body", 20_000), o.bool("isChecklist"), o.bool("pinned"), o.int("colorArgb"),
                o.long("createdAt"), o.long("updatedAt"))
        } }
        val noteItems = if (!hasNotes) emptyList() else (0 until arr("noteItems").length()).map { i -> arr("noteItems").getJSONObject(i).let { o ->
            NoteItemEntity(o.long("id"), o.long("noteId"), o.str("text", 500), o.bool("checked"), o.int("position"))
        } }

        // ---- integrity ----
        val accIds = accounts.map { it.id }.toSet(); val catIds = categories.map { it.id }.toSet()
        if (accIds.size != accounts.size || catIds.size != categories.size) throw BackupException("Duplicate ids")
        if (transactions.map { it.id }.toSet().size != transactions.size) throw BackupException("Duplicate transaction ids")
        val ruleIds = recurring.map { it.id }.toSet()
        for (t in transactions) {
            if (t.accountId !in accIds) throw BackupException("Transaction refers to a missing account")
            if (t.categoryId != null && t.categoryId !in catIds) throw BackupException("Transaction refers to a missing category")
            if (t.type == TransactionType.TRANSFER && (t.toAccountId == null || t.toAccountId !in accIds)) throw BackupException("Transfer without a valid destination")
            if (t.amountMinor <= 0) throw BackupException("Invalid amount")
            if (t.recurringRuleId != null && t.recurringRuleId !in ruleIds) throw BackupException("Transaction refers to a missing recurring rule")
        }
        for (r in recurring) {
            if (r.accountId !in accIds || (r.categoryId != null && r.categoryId !in catIds)) throw BackupException("Recurring rule refers to missing data")
            if (r.amountMinor <= 0 || r.intervalCount !in 1..999) throw BackupException("Invalid recurring rule")
        }
        for (b in budgets) if ((b.categoryId != null && b.categoryId !in catIds) || b.limitMinor <= 0) throw BackupException("Invalid budget")
        val noteIds = notes.map { it.id }.toSet()
        if (noteIds.size != notes.size || noteItems.map { it.id }.toSet().size != noteItems.size) throw BackupException("Duplicate note ids")
        for (item in noteItems) if (item.noteId !in noteIds) throw BackupException("Checklist item refers to a missing note")
        return BackupData(accounts, categories, transactions, recurring, budgets, notes, noteItems, hasNotes)
    }
}

package com.zxn.wallet.data.backup

import androidx.room.withTransaction
import com.zxn.wallet.data.local.WalletDatabase
import com.zxn.wallet.data.local.dao.AccountDao
import com.zxn.wallet.data.local.dao.BudgetDao
import com.zxn.wallet.data.local.dao.CategoryDao
import com.zxn.wallet.data.local.dao.NoteDao
import com.zxn.wallet.data.local.dao.RecurringRuleDao
import com.zxn.wallet.data.local.dao.TransactionDao
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.domain.model.AccountType
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.ui.common.Palette
import com.zxn.wallet.util.Money
import com.zxn.wallet.util.defaultCurrencyCode
import com.zxn.wallet.util.fractionDigits
import com.zxn.wallet.util.toPlain
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class ImportResult(val imported: Int, val skipped: Int, val errors: List<String> = emptyList())

@Singleton
class DataPorter @Inject constructor(
    private val db: WalletDatabase,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val txDao: TransactionDao,
    private val ruleDao: RecurringRuleDao,
    private val budgetDao: BudgetDao,
    private val noteDao: NoteDao,
) {
    // ---------------- JSON backup ----------------
    suspend fun exportBackup(): String = BackupCodec.encode(
        BackupData(
            accountDao.getAll(), categoryDao.getAll(), txDao.getAll(), ruleDao.getAll(), budgetDao.getAll(),
            noteDao.getAll(), noteDao.getAllItems(),
        ),
    )

    /** Replaces ALL current data with the backup (validated first; all-or-nothing). Returns the number of transactions restored. */
    suspend fun restoreBackup(json: String): Int {
        val data = BackupCodec.decode(json)
        db.withTransaction {
            txDao.deleteAll(); ruleDao.deleteAll(); budgetDao.deleteAll(); categoryDao.deleteAll(); accountDao.deleteAll()
            accountDao.insertAll(data.accounts); categoryDao.insertAll(data.categories)
            budgetDao.insertAll(data.budgets); ruleDao.insertAll(data.recurring); txDao.insertAll(data.transactions)
            if (data.hasNotes) {
                noteDao.deleteAll()
                noteDao.insertAll(data.notes); noteDao.insertAllItems(data.noteItems)
            }
        }
        return data.transactions.size
    }

    // ---------------- CSV ----------------
    suspend fun exportCsv(): String {
        val accounts = accountDao.getAll().associateBy { it.id }
        val categories = categoryDao.getAll().associateBy { it.id }
        val zone = ZoneId.systemDefault()
        val sb = StringBuilder(CsvCodec.encodeRow(CsvCodec.HEADER)).append('\n')
        for (t in txDao.getAll().sortedBy { it.timestamp }) {
            val acc = accounts[t.accountId] ?: continue
            sb.append(CsvCodec.encodeRow(listOf(
                Instant.ofEpochMilli(t.timestamp).atZone(zone).toLocalDate().toString(),
                t.type.name.lowercase(),
                CsvCodec.safeText(acc.name),
                CsvCodec.safeText(t.toAccountId?.let { accounts[it]?.name } ?: ""),
                CsvCodec.safeText(t.categoryId?.let { categories[it]?.name } ?: ""),
                Money.toPlain(t.amountMinor, acc.currencyCode),
                acc.currencyCode,
                CsvCodec.safeText(t.note),
            ))).append('\n')
        }
        return sb.toString()
    }

    /** Adds transactions from a CSV (columns: date,type,account[,to_account,category,amount,currency,note]). Missing accounts/categories are created. */
    suspend fun importCsv(text: String): ImportResult {
        val rows = CsvCodec.parse(text)
        if (rows.isEmpty()) throw BackupException("The file is empty")
        val header = rows.first().map { it.trim().lowercase() }
        fun col(name: String) = header.indexOf(name)
        val cDate = col("date"); val cType = col("type"); val cAcc = col("account"); val cAmount = col("amount")
        if (minOf(cDate, cType, cAcc, cAmount) < 0) throw BackupException("Missing required columns: date, type, account, amount")
        val cTo = col("to_account"); val cCat = col("category"); val cNote = col("note")

        var imported = 0; var skipped = 0
        val errors = ArrayList<String>()
        val zone = ZoneId.systemDefault()

        db.withTransaction {
            val accounts = accountDao.getAll().toMutableList()
            val categories = categoryDao.getAll().toMutableList()
            val currency = accounts.firstOrNull()?.currencyCode ?: defaultCurrencyCode()
            suspend fun account(name: String): AccountEntity {
                accounts.firstOrNull { it.name.equals(name, true) }?.let { return it }
                val a = AccountEntity(name = name.take(40), type = AccountType.OTHER, currencyCode = currency, colorArgb = Palette[accounts.size % Palette.size], iconKey = "wallet", sortOrder = 100 + accounts.size)
                return a.copy(id = accountDao.insert(a)).also { accounts += it }
            }
            suspend fun category(name: String, type: TransactionType): CategoryEntity {
                categories.firstOrNull { it.name.equals(name, true) && it.type == type }?.let { return it }
                val c = CategoryEntity(name = name.take(30), type = type, iconKey = "more", colorArgb = Palette[categories.size % Palette.size], sortOrder = 1000 + categories.size)
                return c.copy(id = categoryDao.insert(c)).also { categories += it }
            }

            for ((index, r) in rows.drop(1).withIndex()) {
                fun cell(i: Int) = if (i in r.indices) r[i].trim() else ""
                val line = index + 2
                try {
                    val date = LocalDate.parse(cell(cDate))
                    val type = TransactionType.valueOf(cell(cType).uppercase())
                    val accName = CsvCodec.unsafeText(cell(cAcc)).ifBlank { throw IllegalArgumentException("account is empty") }
                    val acc = account(accName)
                    val amount = BigDecimal(cell(cAmount).replace(",", ".")).abs().setScale(Money.fractionDigits(acc.currencyCode), RoundingMode.HALF_UP)
                        .movePointRight(Money.fractionDigits(acc.currencyCode)).longValueExact()
                    if (amount <= 0) throw IllegalArgumentException("amount must be > 0")
                    val to = if (type == TransactionType.TRANSFER) account(CsvCodec.unsafeText(cell(cTo)).ifBlank { throw IllegalArgumentException("to_account is empty") }) else null
                    val catName = CsvCodec.unsafeText(cell(cCat))
                    val cat = if (type != TransactionType.TRANSFER && catName.isNotBlank()) category(catName, type) else null
                    txDao.insert(TransactionEntity(
                        accountId = acc.id, toAccountId = to?.id, categoryId = cat?.id, type = type, amountMinor = amount,
                        timestamp = date.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(), note = CsvCodec.unsafeText(cell(cNote)).take(200),
                    ))
                    imported++
                } catch (e: Exception) {
                    skipped++
                    if (errors.size < 5) errors += "Line $line: ${e.message ?: "invalid"}"
                }
            }
        }
        return ImportResult(imported, skipped, errors)
    }
}

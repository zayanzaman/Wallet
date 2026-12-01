package com.zxn.wallet.data.recurring

import androidx.room.withTransaction
import com.zxn.wallet.data.local.WalletDatabase
import com.zxn.wallet.data.local.dao.AccountDao
import com.zxn.wallet.data.local.dao.CategoryDao
import com.zxn.wallet.data.local.dao.RecurringRuleDao
import com.zxn.wallet.data.local.dao.TransactionDao
import com.zxn.wallet.data.local.entity.RecurringRuleEntity
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.domain.model.TransactionType
import com.zxn.wallet.domain.recurrence.Recurrence
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class DueItem(val name: String, val type: TransactionType, val amountMinor: Long, val currencyCode: String)

/**
 * Turns due recurring rules into real transactions. Safe to call any number of times, from anywhere:
 * calls are serialized by a mutex and the whole run is one DB transaction that re-reads the due rules,
 * so a rule can never generate the same occurrence twice.
 */
@Singleton
class RecurringEngine @Inject constructor(
    private val db: WalletDatabase,
    private val ruleDao: RecurringRuleDao,
    private val txDao: TransactionDao,
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
) {
    private val mutex = Mutex()

    suspend fun runDue(today: LocalDate = LocalDate.now()): List<DueItem> = mutex.withLock {
        db.withTransaction {
            val zone = ZoneId.systemDefault()
            val created = mutableListOf<DueItem>()
            for (rule in ruleDao.getDue(today.toEpochDay())) {
                val account = accountDao.getById(rule.accountId)
                if (account == null || account.isArchived) {
                    ruleDao.update(rule.copy(isActive = false))
                    continue
                }
                val name = nameOf(rule)
                val start = LocalDate.ofEpochDay(rule.startEpochDay)
                val end = rule.endEpochDay?.let { LocalDate.ofEpochDay(it) }
                var due = LocalDate.ofEpochDay(rule.nextDueEpochDay)
                var guard = 0
                while (!due.isAfter(today) && (end == null || !due.isAfter(end)) && guard++ < 1000) {
                    txDao.insert(
                        TransactionEntity(
                            accountId = rule.accountId,
                            categoryId = rule.categoryId,
                            type = rule.type,
                            amountMinor = rule.amountMinor,
                            timestamp = due.atTime(12, 0).atZone(zone).toInstant().toEpochMilli(),
                            note = rule.note,
                            recurringRuleId = rule.id,
                        ),
                    )
                    created += DueItem(name, rule.type, rule.amountMinor, account.currencyCode)
                    due = Recurrence.nextDue(start, rule.frequency, rule.intervalCount, due)
                }
                val finished = end != null && due.isAfter(end)
                ruleDao.update(rule.copy(nextDueEpochDay = due.toEpochDay(), isActive = rule.isActive && !finished))
            }
            created
        }
    }

    /** Rules whose next occurrence is exactly [day] (used for "due tomorrow" reminders). */
    suspend fun dueOn(day: LocalDate): List<DueItem> = ruleDao.getDueOn(day.toEpochDay()).mapNotNull { rule ->
        val account = accountDao.getById(rule.accountId) ?: return@mapNotNull null
        DueItem(nameOf(rule), rule.type, rule.amountMinor, account.currencyCode)
    }

    private suspend fun nameOf(rule: RecurringRuleEntity): String =
        rule.note.ifBlank { rule.categoryId?.let { categoryDao.getById(it)?.name } ?: "" }.ifBlank { "Recurring" }
}

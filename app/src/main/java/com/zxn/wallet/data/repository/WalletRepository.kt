package com.zxn.wallet.data.repository

import com.zxn.wallet.data.local.dao.AccountDao
import com.zxn.wallet.data.local.dao.BudgetDao
import com.zxn.wallet.data.local.dao.RecurringRuleDao
import com.zxn.wallet.data.local.entity.BudgetEntity
import com.zxn.wallet.data.local.entity.RecurringRuleEntity
import com.zxn.wallet.data.local.dao.CategoryDao
import com.zxn.wallet.data.local.dao.TransactionDao
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WalletRepository @Inject constructor(
    private val accountDao: AccountDao,
    private val categoryDao: CategoryDao,
    private val transactionDao: TransactionDao,
    private val recurringDao: RecurringRuleDao,
    private val budgetDao: BudgetDao,
) {
    // Accounts
    fun observeAccounts() = accountDao.observeWithBalance()
    suspend fun saveAccount(a: AccountEntity): Long =
        if (a.id == 0L) accountDao.insert(a) else { accountDao.update(a); a.id }
    suspend fun archiveAccount(id: Long) = accountDao.archive(id)
    suspend fun getAccount(id: Long) = accountDao.getById(id)

    /** Relabels every account (no conversion). Used by Settings / onboarding. */
    suspend fun setCurrencyForAll(code: String) = accountDao.setAllCurrency(code)
    suspend fun allAccounts() = accountDao.getAll()

    // Categories
    fun observeCategories(type: TransactionType) = categoryDao.observeByType(type)
    fun observeAllCategories() = categoryDao.observeAll()
    suspend fun saveCategory(c: CategoryEntity): Long =
        if (c.id == 0L) categoryDao.insert(c) else { categoryDao.update(c); c.id }
    suspend fun archiveCategory(id: Long) = categoryDao.archive(id)
    suspend fun getCategory(id: Long) = categoryDao.getById(id)

    // Recurring
    fun observeRecurring() = recurringDao.observeAll()
    suspend fun getRecurring(id: Long) = recurringDao.getById(id)
    suspend fun saveRecurring(r: RecurringRuleEntity): Long =
        if (r.id == 0L) recurringDao.insert(r) else { recurringDao.update(r); r.id }
    suspend fun deleteRecurring(id: Long) = recurringDao.deleteById(id)

    // Budgets
    fun observeBudgets() = budgetDao.observeAll()
    /** One budget per category (or one overall): saving replaces an existing one. */
    suspend fun saveBudget(categoryId: Long?, limitMinor: Long) {
        val existing = budgetDao.getByCategory(categoryId)
        if (existing == null) budgetDao.insert(BudgetEntity(categoryId = categoryId, limitMinor = limitMinor))
        else budgetDao.update(existing.copy(limitMinor = limitMinor))
    }
    suspend fun deleteBudget(id: Long) = budgetDao.deleteById(id)

    // Transactions
    fun observeAll() = transactionDao.observeAll()
    suspend fun getTransaction(id: Long) = transactionDao.getById(id)
    /** Re-inserts a deleted transaction with its original id (undo). */
    suspend fun restoreTransaction(t: TransactionEntity) = transactionDao.insert(t)
    fun observeRecent(limit: Int) = transactionDao.observeRecent(limit)
    fun observeBetween(start: Long, end: Long) = transactionDao.observeBetween(start, end)
    fun observeTotals(start: Long, end: Long) = transactionDao.observeTotals(start, end)
    suspend fun saveTransaction(t: TransactionEntity): Long =
        if (t.id == 0L) transactionDao.insert(t) else { transactionDao.update(t); t.id }
    suspend fun deleteTransaction(id: Long) = transactionDao.deleteById(id)
}

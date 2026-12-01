package com.zxn.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.zxn.wallet.data.local.entity.AccountEntity
import com.zxn.wallet.data.local.entity.AccountWithBalance
import kotlinx.coroutines.flow.Flow

private const val BALANCE_QUERY = """
SELECT a.*,
  a.initialBalanceMinor
  + COALESCE((SELECT SUM(amountMinor) FROM transactions WHERE accountId = a.id AND type = 'INCOME'), 0)
  - COALESCE((SELECT SUM(amountMinor) FROM transactions WHERE accountId = a.id AND type IN ('EXPENSE','TRANSFER')), 0)
  + COALESCE((SELECT SUM(amountMinor) FROM transactions WHERE toAccountId = a.id AND type = 'TRANSFER'), 0)
  AS balanceMinor
FROM accounts a
WHERE a.isArchived = 0
ORDER BY a.sortOrder, a.id
"""

@Dao
interface AccountDao {
    @Insert suspend fun insert(account: AccountEntity): Long
    @Update suspend fun update(account: AccountEntity)
    @Query("UPDATE accounts SET isArchived = 1 WHERE id = :id") suspend fun archive(id: Long)
    @Query("SELECT * FROM accounts ORDER BY sortOrder, id") suspend fun getAll(): List<AccountEntity>
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<AccountEntity>)
    @Query("DELETE FROM accounts") suspend fun deleteAll()
    @Query("UPDATE accounts SET currencyCode = :code") suspend fun setAllCurrency(code: String)
    @Query("SELECT * FROM accounts WHERE id = :id") suspend fun getById(id: Long): AccountEntity?
    @Query(BALANCE_QUERY) fun observeWithBalance(): Flow<List<AccountWithBalance>>
}

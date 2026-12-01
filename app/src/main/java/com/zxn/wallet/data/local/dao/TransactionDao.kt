package com.zxn.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.zxn.wallet.data.local.entity.TransactionEntity
import com.zxn.wallet.data.local.entity.TransactionWithDetails
import com.zxn.wallet.data.local.entity.TypeTotal
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Insert suspend fun insert(t: TransactionEntity): Long
    @Update suspend fun update(t: TransactionEntity)
    @Query("DELETE FROM transactions WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun getById(id: Long): TransactionEntity?

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAll(): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionWithDetails>>

    @Transaction
    @Query("SELECT * FROM transactions WHERE timestamp BETWEEN :start AND :end ORDER BY timestamp DESC, id DESC")
    fun observeBetween(start: Long, end: Long): Flow<List<TransactionWithDetails>>

    /** Notes the user already categorised: training data for the on-device category suggester. */
    @Query("SELECT note, categoryId, type FROM transactions WHERE note != '' AND categoryId IS NOT NULL AND type != 'TRANSFER' ORDER BY id DESC LIMIT :limit")
    suspend fun trainingRows(limit: Int): List<com.zxn.wallet.data.local.entity.TrainingRow>

    @Query("SELECT * FROM transactions ORDER BY id") suspend fun getAll(): List<TransactionEntity>
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<TransactionEntity>)
    @Query("DELETE FROM transactions") suspend fun deleteAll()
    @Query("SELECT COUNT(*) FROM transactions") suspend fun count(): Int
    @Query("SELECT COALESCE(MAX(id), 0) FROM transactions") suspend fun maxId(): Long

    /** Income/expense totals in a window (transfers excluded). */
    @Query("SELECT type, SUM(amountMinor) AS total FROM transactions WHERE timestamp BETWEEN :start AND :end AND type != 'TRANSFER' GROUP BY type")
    fun observeTotals(start: Long, end: Long): Flow<List<TypeTotal>>
}

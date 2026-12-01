package com.zxn.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.zxn.wallet.data.local.entity.RecurringRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringRuleDao {
    @Insert suspend fun insert(rule: RecurringRuleEntity): Long
    @Update suspend fun update(rule: RecurringRuleEntity)
    @Query("DELETE FROM recurring_rules WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM recurring_rules ORDER BY nextDueEpochDay") fun observeAll(): Flow<List<RecurringRuleEntity>>
    @Query("SELECT * FROM recurring_rules ORDER BY id") suspend fun getAll(): List<RecurringRuleEntity>
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<RecurringRuleEntity>)
    @Query("DELETE FROM recurring_rules") suspend fun deleteAll()
    @Query("SELECT * FROM recurring_rules WHERE id = :id") suspend fun getById(id: Long): RecurringRuleEntity?
    @Query("SELECT * FROM recurring_rules WHERE isActive = 1 AND nextDueEpochDay = :epochDay")
    suspend fun getDueOn(epochDay: Long): List<RecurringRuleEntity>
    @Query("SELECT * FROM recurring_rules WHERE isActive = 1 AND nextDueEpochDay <= :todayEpochDay")
    suspend fun getDue(todayEpochDay: Long): List<RecurringRuleEntity>
}

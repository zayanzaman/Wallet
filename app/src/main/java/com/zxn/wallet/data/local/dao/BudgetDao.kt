package com.zxn.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.zxn.wallet.data.local.entity.BudgetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Insert suspend fun insert(b: BudgetEntity): Long
    @Update suspend fun update(b: BudgetEntity)
    @Query("DELETE FROM budgets WHERE id = :id") suspend fun deleteById(id: Long)
    @Query("SELECT * FROM budgets WHERE categoryId IS :categoryId LIMIT 1") suspend fun getByCategory(categoryId: Long?): BudgetEntity?
    @Query("SELECT * FROM budgets ORDER BY id") suspend fun getAll(): List<BudgetEntity>
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<BudgetEntity>)
    @Query("DELETE FROM budgets") suspend fun deleteAll()
    @Query("SELECT * FROM budgets ORDER BY id") fun observeAll(): Flow<List<BudgetEntity>>
}

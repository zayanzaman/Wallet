package com.zxn.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.zxn.wallet.data.local.entity.CategoryEntity
import com.zxn.wallet.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Insert suspend fun insert(category: CategoryEntity): Long
    @Update suspend fun update(category: CategoryEntity)
    @Query("SELECT * FROM categories ORDER BY type, sortOrder, id") suspend fun getAll(): List<CategoryEntity>
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE) suspend fun insertAll(list: List<CategoryEntity>)
    @Query("DELETE FROM categories") suspend fun deleteAll()
    @Query("SELECT * FROM categories WHERE id = :id") suspend fun getById(id: Long): CategoryEntity?
    @Query("UPDATE categories SET isArchived = 1 WHERE id = :id") suspend fun archive(id: Long)
    @Query("SELECT * FROM categories WHERE type = :type AND isArchived = 0 ORDER BY sortOrder, id")
    fun observeByType(type: TransactionType): Flow<List<CategoryEntity>>
    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY type, sortOrder, id")
    suspend fun getAllActive(): List<CategoryEntity>
    @Query("SELECT * FROM categories WHERE isArchived = 0 ORDER BY type, sortOrder, id")
    fun observeAll(): Flow<List<CategoryEntity>>
}

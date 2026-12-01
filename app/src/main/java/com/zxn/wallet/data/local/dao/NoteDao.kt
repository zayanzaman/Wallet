package com.zxn.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.zxn.wallet.data.local.entity.NoteEntity
import com.zxn.wallet.data.local.entity.NoteItemEntity
import com.zxn.wallet.data.local.entity.NoteWithItems
import kotlinx.coroutines.flow.Flow

@Dao
abstract class NoteDao {
    @Transaction
    @Query("SELECT * FROM notes ORDER BY pinned DESC, updatedAt DESC, id DESC")
    abstract fun observeAll(): Flow<List<NoteWithItems>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :id")
    abstract suspend fun getWithItems(id: Long): NoteWithItems?

    @Insert abstract suspend fun insert(n: NoteEntity): Long
    @Update abstract suspend fun update(n: NoteEntity)
    @Query("DELETE FROM notes WHERE id = :id") abstract suspend fun deleteById(id: Long)
    @Query("UPDATE notes SET pinned = :pinned WHERE id = :id") abstract suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM note_items WHERE noteId = :noteId") abstract suspend fun deleteItems(noteId: Long)
    @Insert abstract suspend fun insertItems(items: List<NoteItemEntity>)
    @Query("UPDATE note_items SET checked = :checked WHERE id = :itemId") abstract suspend fun setItemChecked(itemId: Long, checked: Boolean)

    /** Replaces a note and its items atomically (the editor always saves the whole note). */
    @Transaction
    open suspend fun save(note: NoteEntity, items: List<NoteItemEntity>): Long {
        val id = if (note.id == 0L) insert(note) else { update(note); note.id }
        deleteItems(id)
        if (items.isNotEmpty()) insertItems(items.mapIndexed { i, item -> item.copy(id = 0, noteId = id, position = i) })
        return id
    }

    // Backup / restore
    @Query("SELECT * FROM notes ORDER BY id") abstract suspend fun getAll(): List<NoteEntity>
    @Query("SELECT * FROM note_items ORDER BY noteId, position, id") abstract suspend fun getAllItems(): List<NoteItemEntity>
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertAll(list: List<NoteEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) abstract suspend fun insertAllItems(list: List<NoteItemEntity>)
    @Query("DELETE FROM notes") abstract suspend fun deleteAll()
}

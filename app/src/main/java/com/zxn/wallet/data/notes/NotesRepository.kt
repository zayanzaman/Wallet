package com.zxn.wallet.data.notes

import com.zxn.wallet.data.local.dao.NoteDao
import com.zxn.wallet.data.local.entity.NoteEntity
import com.zxn.wallet.data.local.entity.NoteItemEntity
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotesRepository @Inject constructor(private val dao: NoteDao) {
    fun observeAll() = dao.observeAll()
    suspend fun get(id: Long) = dao.getWithItems(id)
    suspend fun save(note: NoteEntity, items: List<NoteItemEntity>): Long =
        dao.save(note.copy(title = note.title.take(MAX_TITLE), body = note.body.take(MAX_BODY)), items.take(MAX_ITEMS).map { it.copy(text = it.text.take(MAX_ITEM)) })
    suspend fun delete(id: Long) = dao.deleteById(id)
    suspend fun setPinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned)
    suspend fun setItemChecked(itemId: Long, checked: Boolean) = dao.setItemChecked(itemId, checked)

    companion object {
        const val MAX_TITLE = 200
        const val MAX_BODY = 20_000
        const val MAX_ITEMS = 500
        const val MAX_ITEM = 500
    }
}

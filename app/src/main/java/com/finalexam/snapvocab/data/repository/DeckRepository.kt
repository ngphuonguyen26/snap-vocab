package com.finalexam.snapvocab.data.repository

import androidx.room.withTransaction
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity
import com.finalexam.snapvocab.data.session.ChangeTracker

/** Bộ thẻ của người dùng hiện tại. Ghi vào Room + pending_ops trong cùng một transaction */
class DeckRepository(
    private val tracker: ChangeTracker
) {
    private val db = tracker.db
    private val deckDao = db.deckDao()
    private val wordDao = db.wordDao()
    private val owner get() = tracker.ownerId

    fun getAllDecks() = deckDao.getAllDecks(owner)

    suspend fun getAllDecksOnce() = deckDao.getAllDecksOnce(owner)

    fun getDecksWithStats() = deckDao.getDecksWithStats(owner)

    fun getDeckWithStats(id: Int) = deckDao.getDeckWithStats(id)

    suspend fun getDeckById(id: Int) = deckDao.getDeckById(id)

    suspend fun isNameTaken(name: String, excludeId: Int = 0) =
        deckDao.countByName(owner, name.trim(), excludeId) > 0

    suspend fun insertDeck(deck: DeckEntity): Long {
        val row = deck.copy(id = 0, ownerId = owner, updatedAt = System.currentTimeMillis(), isDeleted = false)
        val id = db.withTransaction {
            val newId = deckDao.insertDeck(row)
            tracker.enqueue(PendingOpEntity.DECK, row.uuid)
            newId
        }
        tracker.changed()
        return id
    }

    suspend fun updateDeck(deck: DeckEntity) {
        val old = deckDao.getDeckById(deck.id) ?: return
        // Giữ nguyên uuid/chủ/ngày tạo của bản ghi gốc
        val row = deck.copy(
            uuid = old.uuid, ownerId = old.ownerId, createdAt = old.createdAt,
            updatedAt = System.currentTimeMillis(), isDeleted = false
        )
        db.withTransaction {
            deckDao.updateDeck(row)
            tracker.enqueue(PendingOpEntity.DECK, row.uuid)
        }
        tracker.changed()
    }

    /** Khách: xoá hẳn. Đã đăng nhập: xoá mềm bộ thẻ + các từ bên trong, đồng bộ xong mới xoá hẳn */
    suspend fun deleteDeck(deck: DeckEntity) {
        if (tracker.isGuest) {
            deckDao.hardDelete(deck.id)
            return
        }
        val now = System.currentTimeMillis()
        db.withTransaction {
            val current = deckDao.getDeckById(deck.id) ?: return@withTransaction
            // Từ trước, bộ thẻ sau: SyncWorker đẩy theo đúng thứ tự này
            wordDao.getWordsByDeckOnce(deck.id).forEach { w ->
                wordDao.softDelete(w.id, now)
                tracker.enqueue(PendingOpEntity.WORD, w.uuid, PendingOpEntity.DELETE)
            }
            deckDao.softDelete(deck.id, now)
            tracker.enqueue(PendingOpEntity.DECK, current.uuid, PendingOpEntity.DELETE)
        }
        tracker.changed()
    }
}

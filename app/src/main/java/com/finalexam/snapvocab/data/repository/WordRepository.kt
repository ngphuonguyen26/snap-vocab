package com.finalexam.snapvocab.data.repository

import androidx.room.withTransaction
import com.finalexam.snapvocab.data.check.WordSaveEvents
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.session.ChangeTracker

/** Từ vựng của người dùng hiện tại. Ghi vào Room + pending_ops trong cùng một transaction */
class WordRepository(
    private val tracker: ChangeTracker
) {
    private val db = tracker.db
    private val wordDao = db.wordDao()
    private val owner get() = tracker.ownerId

    fun getWordsByDeck(deckId: Int) = wordDao.getWordsByDeck(deckId)

    suspend fun getWordsByDeckOnce(deckId: Int) = wordDao.getWordsByDeckOnce(deckId)

    suspend fun getAllWordsOnce() = wordDao.getAllWordsOnce(owner)

    fun searchWords(deckId: Int, keyword: String) = wordDao.searchWords(deckId, keyword)

    fun getRecentWords(limit: Int = 5) = wordDao.getRecentWords(owner, limit)

    fun countAll() = wordDao.countAll(owner)

    suspend fun getAllEnglishWords(): Set<String> = wordDao.getAllEnglishWords(owner).toSet()

    fun countLearned() = wordDao.countLearned(owner)

    suspend fun getWordById(id: Int) = wordDao.getWordById(id)

    suspend fun isDuplicate(deckId: Int, english: String, excludeId: Int = 0) =
        wordDao.countSameWord(deckId, english, excludeId) > 0

    /**
     * Thêm từ. verified = true khi nội dung đã được kiểm tra (vd thẻ tạo thêm khi tự động sửa);
     * còn lại đều đánh dấu cần kiểm tra: khi có mạng app dò chính tả, so nghĩa và điền phần thiếu.
     */
    suspend fun insertWord(word: WordEntity, verified: Boolean = false): Long {
        val row = word.copy(
            id = 0, ownerId = owner, updatedAt = System.currentTimeMillis(), isDeleted = false,
            needsCheck = !verified
        )
        val id = db.withTransaction {
            val newId = wordDao.insertWord(row)
            tracker.enqueue(PendingOpEntity.WORD, row.uuid)
            newId
        }
        tracker.changed()
        if (!verified) WordSaveEvents.notifySaved() // có mạng thì kiểm tra ngay
        return id
    }

    suspend fun updateWord(word: WordEntity) {
        val old = wordDao.getWordById(word.id) ?: return
        val row = word.copy(
            uuid = old.uuid, ownerId = old.ownerId, createdAt = old.createdAt,
            updatedAt = System.currentTimeMillis(), isDeleted = false,
            needsCheck = true // sửa nghĩa/từ thì kiểm tra lại
        )
        db.withTransaction {
            wordDao.updateWord(row)
            tracker.enqueue(PendingOpEntity.WORD, row.uuid)
        }
        tracker.changed()
        WordSaveEvents.notifySaved()
    }

    suspend fun deleteWord(word: WordEntity) {
        if (tracker.isGuest) {
            wordDao.hardDelete(word.id)
            return
        }
        db.withTransaction {
            val current = wordDao.getWordById(word.id) ?: return@withTransaction
            wordDao.softDelete(word.id, System.currentTimeMillis())
            tracker.enqueue(PendingOpEntity.WORD, current.uuid, PendingOpEntity.DELETE)
        }
        tracker.changed()
    }

    // ---------- Kiểm tra từ thêm lúc offline ----------

    suspend fun getNeedsCheck(limit: Int) = wordDao.getNeedsCheck(owner, limit)

    suspend fun countNeedsCheck() = wordDao.countNeedsCheck(owner)

    /** Đánh dấu kiểm tra lại toàn bộ sổ từ của người dùng hiện tại */
    suspend fun markAllForCheck() = wordDao.markAllForCheck(owner)

    suspend fun markChecked(ids: List<Int>) {
        if (ids.isNotEmpty()) wordDao.markChecked(ids)
    }

    /** Ghi bản đã sửa tự động (không đánh dấu kiểm tra lại) */
    suspend fun applyFix(fixed: WordEntity) {
        val old = wordDao.getWordById(fixed.id) ?: return
        val row = fixed.copy(
            uuid = old.uuid, ownerId = old.ownerId, createdAt = old.createdAt, isLearned = old.isLearned,
            updatedAt = System.currentTimeMillis(), isDeleted = false, needsCheck = false
        )
        db.withTransaction {
            wordDao.updateWord(row)
            tracker.enqueue(PendingOpEntity.WORD, row.uuid)
        }
        tracker.changed()
    }

    suspend fun setLearned(wordId: Int, learned: Boolean) {
        db.withTransaction {
            wordDao.setLearned(wordId, learned, System.currentTimeMillis())
            wordDao.getWordById(wordId)?.let { tracker.enqueue(PendingOpEntity.WORD, it.uuid) }
        }
        tracker.changed()
    }
}

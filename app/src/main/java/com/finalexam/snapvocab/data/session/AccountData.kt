package com.finalexam.snapvocab.data.session

import androidx.room.withTransaction
import com.finalexam.snapvocab.data.local.SnapVocabDatabase
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity

/** Các thao tác trên toàn bộ dữ liệu của một tài khoản: chuyển dữ liệu Khách, xoá khi đăng xuất */
class AccountData(private val db: SnapVocabDatabase) {

    /** Số bộ thẻ + từ đang nằm ở chế độ Khách trên máy */
    suspend fun guestItemCount(): Int =
        db.deckDao().countOnce(Owner.GUEST) + db.wordDao().countOnce(Owner.GUEST)

    suspend fun guestWordCount(): Int = db.wordDao().countOnce(Owner.GUEST)

    suspend fun guestDeckCount(): Int = db.deckDao().countOnce(Owner.GUEST)

    /** Kết quả gộp, để báo cho người dùng */
    data class MergeResult(val addedWords: Int, val mergedDecks: Int, val skippedWords: Int)

    /**
     * Gộp dữ liệu Khách vào tài khoản uid. Dữ liệu sẵn có của tài khoản cần được kéo về máy trước.
     * - Bộ thẻ trùng tên (không phân biệt hoa thường) thì gộp vào bộ của tài khoản; không trùng thì chuyển nguyên bộ.
     * - Từ đã có trong bộ thẻ đích thì không thêm lần nữa, chỉ bổ sung phần bản của tài khoản còn thiếu
     *   (nghĩa, phiên âm, ví dụ, ảnh, đã thuộc).
     * - Lịch sử ôn tập giữ hết, trỏ sang bộ thẻ sau khi gộp.
     * Mọi thay đổi được xếp hàng để đẩy lên Firestore. Không xoá gì của tài khoản.
     */
    suspend fun mergeGuestInto(uid: String): MergeResult = db.withTransaction {
        val now = System.currentTimeMillis()
        val deckDao = db.deckDao()
        val wordDao = db.wordDao()
        val quizDao = db.quizResultDao()
        val accountDecks = deckDao.getAllDecksOnce(uid).associateBy { key(it.name) }
        val deckOps = mutableListOf<String>()
        val wordOps = mutableListOf<String>()
        var added = 0
        var merged = 0
        var skipped = 0

        for (guestDeck in deckDao.getAllDecksOnce(Owner.GUEST)) {
            val guestWords = wordDao.getWordsByDeckOnce(guestDeck.id)
            val target = accountDecks[key(guestDeck.name)]

            if (target == null) {
                // Tài khoản chưa có bộ này: chuyển nguyên bộ cùng các từ
                deckDao.updateDeck(guestDeck.copy(ownerId = uid, updatedAt = now))
                deckOps += guestDeck.uuid
                guestWords.forEach {
                    wordDao.updateWord(it.copy(ownerId = uid, updatedAt = now))
                    wordOps += it.uuid
                }
                added += guestWords.size
                continue
            }

            // Trùng tên: đưa từng từ vào bộ của tài khoản
            merged++
            val existing = wordDao.getWordsByDeckOnce(target.id).associateBy { key(it.englishWord) }
            for (word in guestWords) {
                val same = existing[key(word.englishWord)]
                if (same == null) {
                    wordDao.updateWord(word.copy(ownerId = uid, deckId = target.id, updatedAt = now))
                    wordOps += word.uuid
                    added++
                } else {
                    val filled = fillGaps(same, word)
                    if (filled != same) {
                        wordDao.updateWord(filled.copy(updatedAt = now))
                        wordOps += same.uuid
                    }
                    wordDao.hardDelete(word.id)
                    skipped++
                }
            }
            quizDao.moveDeck(Owner.GUEST, guestDeck.id, target.id)
            deckDao.hardDelete(guestDeck.id)
        }

        val quizUuids = quizDao.getUuids(Owner.GUEST)
        quizDao.reassignOwner(Owner.GUEST, uid, now)

        // Bộ thẻ trước, rồi tới từ, rồi kết quả ôn tập (SyncEngine đẩy theo thứ tự này)
        val pending = db.pendingOpDao()
        deckOps.forEach { pending.insert(op(uid, PendingOpEntity.DECK, it)) }
        wordOps.forEach { pending.insert(op(uid, PendingOpEntity.WORD, it)) }
        quizUuids.forEach { pending.insert(op(uid, PendingOpEntity.QUIZ, it)) }
        MergeResult(added, merged, skipped)
    }

    private fun key(text: String) = text.trim().lowercase()

    /** Giữ bản của tài khoản, chỉ lấy từ bản Khách những phần bản tài khoản còn để trống */
    private fun fillGaps(account: WordEntity, guest: WordEntity): WordEntity {
        fun noMeaning(text: String) = text.isBlank() || text == WordEntity.NO_MEANING
        return account.copy(
            vietnameseMeaning = if (noMeaning(account.vietnameseMeaning) && !noMeaning(guest.vietnameseMeaning))
                guest.vietnameseMeaning else account.vietnameseMeaning,
            ipa = account.ipa.ifBlank { guest.ipa },
            exampleEnglish = account.exampleEnglish.ifBlank { guest.exampleEnglish },
            exampleVietnamese = account.exampleVietnamese.ifBlank { guest.exampleVietnamese },
            imagePath = account.imagePath.ifBlank { guest.imagePath },
            isLearned = account.isLearned || guest.isLearned
        )
    }

    suspend fun pendingCount(uid: String): Int = db.pendingOpDao().countOnce(uid)

    /** Đăng xuất: xoá dữ liệu của tài khoản khỏi máy (trên Firestore vẫn còn). Dữ liệu Khách giữ nguyên */
    suspend fun purge(uid: String) = db.withTransaction {
        db.pendingOpDao().deleteForOwner(uid)
        db.quizResultDao().deleteForOwner(uid)
        db.wordDao().deleteForOwner(uid)
        db.deckDao().deleteForOwner(uid)
        db.profileDao().deleteProfile(uid)
    }

    private fun op(uid: String, type: String, uuid: String) =
        PendingOpEntity(ownerId = uid, entityType = type, entityUuid = uuid, opType = PendingOpEntity.UPSERT)
}

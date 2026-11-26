package com.finalexam.snapvocab.data.session

import androidx.room.withTransaction
import com.finalexam.snapvocab.data.local.SnapVocabDatabase
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity

/** Các thao tác trên toàn bộ dữ liệu của một tài khoản: chuyển dữ liệu Khách, xoá khi đăng xuất */
class AccountData(private val db: SnapVocabDatabase) {

    /** Số bộ thẻ + từ đang nằm ở chế độ Khách trên máy */
    suspend fun guestItemCount(): Int =
        db.deckDao().countOnce(Owner.GUEST) + db.wordDao().countOnce(Owner.GUEST)

    suspend fun guestWordCount(): Int = db.wordDao().countOnce(Owner.GUEST)

    suspend fun guestDeckCount(): Int = db.deckDao().countOnce(Owner.GUEST)

    /** Chuyển dữ liệu Khách sang tài khoản uid và xếp hàng đẩy toàn bộ lên Firestore */
    suspend fun moveGuestDataTo(uid: String) = db.withTransaction {
        val now = System.currentTimeMillis()
        val deckUuids = db.deckDao().getUuids(Owner.GUEST)
        val wordUuids = db.wordDao().getUuids(Owner.GUEST)
        val quizUuids = db.quizResultDao().getUuids(Owner.GUEST)
        db.deckDao().reassignOwner(Owner.GUEST, uid, now)
        db.wordDao().reassignOwner(Owner.GUEST, uid, now)
        db.quizResultDao().reassignOwner(Owner.GUEST, uid, now)
        val pending = db.pendingOpDao()
        // Bộ thẻ trước, rồi tới từ, rồi kết quả ôn tập
        deckUuids.forEach { pending.insert(op(uid, PendingOpEntity.DECK, it)) }
        wordUuids.forEach { pending.insert(op(uid, PendingOpEntity.WORD, it)) }
        quizUuids.forEach { pending.insert(op(uid, PendingOpEntity.QUIZ, it)) }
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

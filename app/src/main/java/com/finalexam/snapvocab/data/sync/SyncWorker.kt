package com.finalexam.snapvocab.data.sync

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.local.SnapVocabDatabase
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity
import com.finalexam.snapvocab.data.local.entity.ProfileEntity
import com.finalexam.snapvocab.data.local.entity.QuizResultEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.ui.common.Nav
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Đồng bộ Room <-> Firestore cho tài khoản đang đăng nhập.
 * 1. Đẩy lên: lấy pending_ops theo thứ tự, ghi lên Firestore nếu bản trên máy mới hơn (updatedAt).
 * 2. Kéo về: lấy bản ghi trên Firestore có updatedAt > lastSyncAt, ghi vào Room nếu mới hơn.
 * Dữ liệu trên mạng: users/{uid}/decks, users/{uid}/words, users/{uid}/quizResults.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private val db: SnapVocabDatabase = DatabaseProvider.getDatabase(context)
    private val firestore = FirebaseFirestore.getInstance()

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val userDoc = firestore.collection("users").document(uid)
        return try {
            push(uid, userDoc)
            pull(uid, userDoc)
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Đồng bộ lỗi, sẽ thử lại sau", e)
            if (runAttemptCount >= MAX_ATTEMPTS) Result.failure() else Result.retry()
        }
    }

    // ---------------- Đẩy lên ----------------

    private suspend fun push(uid: String, userDoc: DocumentReference) {
        val pending = db.pendingOpDao()
        for (op in pending.getForOwner(uid)) {
            try {
                when (op.entityType) {
                    PendingOpEntity.DECK -> pushDeck(op, userDoc)
                    PendingOpEntity.WORD -> pushWord(op, userDoc)
                    PendingOpEntity.QUIZ -> pushQuiz(op, userDoc)
                    else -> pending.delete(op.id)
                }
            } catch (e: Exception) {
                pending.markFailed(op.id)
                throw e // dừng lượt này, giữ thứ tự hàng đợi
            }
        }
    }

    private suspend fun pushDeck(op: PendingOpEntity, userDoc: DocumentReference) {
        val deck = db.deckDao().getByUuid(op.entityUuid)
            ?: return db.pendingOpDao().delete(op.id) // đã xoá hẳn trên máy
        val data = mapOf(
            "name" to deck.name, "description" to deck.description, "icon" to deck.icon,
            "createdAt" to deck.createdAt, "updatedAt" to deck.updatedAt, "isDeleted" to deck.isDeleted
        )
        writeIfNewer(userDoc.collection(DECKS).document(deck.uuid), deck.updatedAt, data)
        finish(op) {
            if (deck.isDeleted) db.deckDao().hardDelete(deck.id)
        }
    }

    private suspend fun pushWord(op: PendingOpEntity, userDoc: DocumentReference) {
        val word = db.wordDao().getByUuid(op.entityUuid)
            ?: return db.pendingOpDao().delete(op.id)
        val deckUuid = db.deckDao().getDeckById(word.deckId)?.uuid.orEmpty()
        val data = mapOf(
            "deckUuid" to deckUuid, "englishWord" to word.englishWord, "ipa" to word.ipa,
            "vietnameseMeaning" to word.vietnameseMeaning, "exampleEnglish" to word.exampleEnglish,
            "exampleVietnamese" to word.exampleVietnamese, "isLearned" to word.isLearned,
            "createdAt" to word.createdAt, "updatedAt" to word.updatedAt, "isDeleted" to word.isDeleted
        )
        writeIfNewer(userDoc.collection(WORDS).document(word.uuid), word.updatedAt, data)
        finish(op) {
            if (word.isDeleted) db.wordDao().hardDelete(word.id)
        }
    }

    private suspend fun pushQuiz(op: PendingOpEntity, userDoc: DocumentReference) {
        val result = db.quizResultDao().getByUuid(op.entityUuid)
            ?: return db.pendingOpDao().delete(op.id)
        val deckUuid = if (result.deckId == Nav.ALL_DECKS) null
        else db.deckDao().getDeckById(result.deckId)?.uuid
        val data = mapOf(
            "deckUuid" to deckUuid, "mode" to result.mode, "score" to result.score,
            "totalQuestions" to result.totalQuestions, "completedAt" to result.completedAt,
            "updatedAt" to result.updatedAt
        )
        writeIfNewer(userDoc.collection(QUIZ).document(result.uuid), result.updatedAt, data)
        finish(op) {}
    }

    /** Bản mới hơn thắng: chỉ ghi khi updatedAt trên máy >= bản trên Firestore */
    private suspend fun writeIfNewer(ref: DocumentReference, localUpdatedAt: Long, data: Map<String, Any?>) {
        firestore.runTransaction { tx ->
            val remote = tx.get(ref).getLong("updatedAt") ?: -1L
            if (localUpdatedAt >= remote) tx.set(ref, data)
        }.await()
    }

    /** Xoá các dòng hàng đợi của bản ghi này; nếu không còn dòng nào thì chạy dọn dẹp (xoá hẳn bản ghi đã xoá mềm) */
    private suspend fun finish(op: PendingOpEntity, cleanup: suspend () -> Unit) {
        db.withTransaction {
            db.pendingOpDao().deleteUpTo(op.entityType, op.entityUuid, op.id)
            if (db.pendingOpDao().countFor(op.entityType, op.entityUuid) == 0) cleanup()
        }
    }

    // ---------------- Kéo về ----------------

    private suspend fun pull(uid: String, userDoc: DocumentReference) {
        val profileDao = db.profileDao()
        val since = profileDao.getProfileOnce(uid)?.lastSyncAt ?: 0L
        var maxSeen = since

        // Bộ thẻ trước để từ vựng tìm được bộ thẻ của mình
        for (doc in changedDocs(userDoc, DECKS, since)) {
            maxSeen = maxOf(maxSeen, pullDeck(uid, doc))
        }
        for (doc in changedDocs(userDoc, WORDS, since)) {
            maxSeen = maxOf(maxSeen, pullWord(uid, doc))
        }
        for (doc in changedDocs(userDoc, QUIZ, since)) {
            maxSeen = maxOf(maxSeen, pullQuiz(uid, doc))
        }

        if (profileDao.getProfileOnce(uid) == null) {
            val user = FirebaseAuth.getInstance().currentUser
            profileDao.saveProfile(
                ProfileEntity(
                    uid = uid,
                    username = user?.displayName ?: user?.email?.substringBefore("@").orEmpty(),
                    email = user?.email.orEmpty(),
                    provider = ProfileEntity.PROVIDER_PASSWORD
                )
            )
        }
        profileDao.setLastSyncAt(uid, maxSeen)
    }

    private suspend fun changedDocs(userDoc: DocumentReference, collection: String, since: Long) =
        userDoc.collection(collection).whereGreaterThan("updatedAt", since).get().await().documents

    /** Trên máy còn thay đổi chưa đẩy lên thì giữ bản trên máy */
    private suspend fun hasLocalChanges(type: String, uuid: String) =
        db.pendingOpDao().countFor(type, uuid) > 0

    private suspend fun pullDeck(uid: String, doc: DocumentSnapshot): Long {
        val remoteAt = doc.getLong("updatedAt") ?: 0L
        val dao = db.deckDao()
        val local = dao.getByUuid(doc.id)
        if (local != null && (local.updatedAt >= remoteAt || hasLocalChanges(PendingOpEntity.DECK, doc.id))) return remoteAt
        if (doc.getBoolean("isDeleted") == true) {
            local?.let { dao.hardDelete(it.id) }
            return remoteAt
        }
        val row = DeckEntity(
            id = local?.id ?: 0, uuid = doc.id, ownerId = uid,
            name = doc.getString("name").orEmpty(),
            description = doc.getString("description").orEmpty(),
            icon = doc.getString("icon") ?: DeckEntity.DEFAULT_ICON,
            createdAt = doc.getLong("createdAt") ?: remoteAt,
            updatedAt = remoteAt
        )
        if (local == null) dao.insertDeck(row) else dao.updateDeck(row)
        return remoteAt
    }

    private suspend fun pullWord(uid: String, doc: DocumentSnapshot): Long {
        val remoteAt = doc.getLong("updatedAt") ?: 0L
        val dao = db.wordDao()
        val local = dao.getByUuid(doc.id)
        if (local != null && (local.updatedAt >= remoteAt || hasLocalChanges(PendingOpEntity.WORD, doc.id))) return remoteAt
        if (doc.getBoolean("isDeleted") == true) {
            local?.let { dao.hardDelete(it.id) }
            return remoteAt
        }
        // Bộ thẻ không còn trên máy (đã xoá) thì bỏ qua từ này
        val deck = db.deckDao().getByUuid(doc.getString("deckUuid").orEmpty()) ?: return remoteAt
        val row = WordEntity(
            id = local?.id ?: 0, uuid = doc.id, ownerId = uid, deckId = deck.id,
            englishWord = doc.getString("englishWord").orEmpty(),
            ipa = doc.getString("ipa").orEmpty(),
            vietnameseMeaning = doc.getString("vietnameseMeaning") ?: WordEntity.NO_MEANING,
            exampleEnglish = doc.getString("exampleEnglish").orEmpty(),
            exampleVietnamese = doc.getString("exampleVietnamese").orEmpty(),
            imagePath = local?.imagePath.orEmpty(), // ảnh chỉ lưu trên máy
            isLearned = doc.getBoolean("isLearned") ?: false,
            createdAt = doc.getLong("createdAt") ?: remoteAt,
            updatedAt = remoteAt
        )
        if (local == null) dao.insertWord(row) else dao.updateWord(row)
        return remoteAt
    }

    private suspend fun pullQuiz(uid: String, doc: DocumentSnapshot): Long {
        val remoteAt = doc.getLong("updatedAt") ?: 0L
        val dao = db.quizResultDao()
        if (dao.getByUuid(doc.id) != null) return remoteAt // kết quả ôn tập không sửa, có rồi thì thôi
        val deckUuid = doc.getString("deckUuid")
        val deckId = if (deckUuid == null) Nav.ALL_DECKS else db.deckDao().getByUuid(deckUuid)?.id ?: DELETED_DECK
        dao.insert(
            QuizResultEntity(
                uuid = doc.id, ownerId = uid, deckId = deckId,
                mode = doc.getString("mode").orEmpty(),
                score = (doc.getLong("score") ?: 0L).toInt(),
                totalQuestions = (doc.getLong("totalQuestions") ?: 0L).toInt(),
                completedAt = doc.getLong("completedAt") ?: remoteAt,
                updatedAt = remoteAt
            )
        )
        return remoteAt
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val MAX_ATTEMPTS = 8
        private const val DECKS = "decks"
        private const val WORDS = "words"
        private const val QUIZ = "quizResults"
        /** Kết quả ôn tập của bộ thẻ không còn tồn tại */
        const val DELETED_DECK = -1
    }
}

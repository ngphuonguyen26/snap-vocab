package com.finalexam.snapvocab.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Hàng đợi đồng bộ (outbox): mỗi lần thêm/sửa/xoá khi đã đăng nhập thì ghi 1 dòng,
 * SyncWorker lấy theo thứ tự id để đẩy lên Firestore rồi xoá dòng. Chế độ Khách không dùng.
 */
@Entity(tableName = "pending_ops", indices = [Index("ownerId")])
data class PendingOpEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val ownerId: String,
    /** deck / word / quiz_result */
    val entityType: String,
    val entityUuid: String,
    /** UPSERT / DELETE */
    val opType: String,
    val createdAt: Long = System.currentTimeMillis(),
    /** Số lần gửi lỗi */
    val attempts: Int = 0
) {
    companion object {
        const val DECK = "deck"
        const val WORD = "word"
        const val QUIZ = "quiz_result"
        const val UPSERT = "UPSERT"
        const val DELETE = "DELETE"
    }
}

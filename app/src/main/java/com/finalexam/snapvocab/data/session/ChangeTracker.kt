package com.finalexam.snapvocab.data.session

import com.finalexam.snapvocab.data.local.SnapVocabDatabase
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity

/** Chủ dữ liệu đặc biệt cho chế độ Khách */
object Owner {
    const val GUEST = "guest"
}

/**
 * Dùng chung cho các repository: biết ai đang dùng app và ghi thao tác vào hàng đợi pending_ops.
 * Chế độ Khách không ghi hàng đợi và không gọi đồng bộ (chỉ dùng Room).
 */
class ChangeTracker(
    val db: SnapVocabDatabase,
    private val ownerProvider: () -> String,
    private val onChanged: () -> Unit
) {
    val ownerId: String get() = ownerProvider()

    val isGuest: Boolean get() = ownerId == Owner.GUEST

    /** Gọi bên trong transaction Room cùng lúc với lệnh ghi bản ghi */
    suspend fun enqueue(type: String, uuid: String, op: String = PendingOpEntity.UPSERT) {
        if (isGuest) return
        db.pendingOpDao().insert(PendingOpEntity(ownerId = ownerId, entityType = type, entityUuid = uuid, opType = op))
    }

    /** Gọi sau khi transaction xong: xếp lịch đồng bộ */
    fun changed() {
        if (!isGuest) onChanged()
    }
}

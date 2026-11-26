package com.finalexam.snapvocab.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PendingOpDao {

    @Insert
    suspend fun insert(op: PendingOpEntity): Long

    @Query("SELECT * FROM pending_ops WHERE ownerId = :owner ORDER BY id ASC")
    suspend fun getForOwner(owner: String): List<PendingOpEntity>

    /** Đã đẩy xong trạng thái mới nhất của bản ghi -> bỏ mọi dòng cũ hơn của bản ghi đó */
    @Query("DELETE FROM pending_ops WHERE entityType = :type AND entityUuid = :uuid AND id <= :maxId")
    suspend fun deleteUpTo(type: String, uuid: String, maxId: Long)

    @Query("SELECT COUNT(*) FROM pending_ops WHERE entityType = :type AND entityUuid = :uuid")
    suspend fun countFor(type: String, uuid: String): Int

    @Query("UPDATE pending_ops SET attempts = attempts + 1 WHERE id = :id")
    suspend fun markFailed(id: Long)

    @Query("DELETE FROM pending_ops WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM pending_ops WHERE ownerId = :owner")
    fun countFlow(owner: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM pending_ops WHERE ownerId = :owner")
    suspend fun countOnce(owner: String): Int

    @Query("DELETE FROM pending_ops WHERE ownerId = :owner")
    suspend fun deleteForOwner(owner: String)
}

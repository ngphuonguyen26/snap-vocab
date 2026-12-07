package com.finalexam.snapvocab.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.finalexam.snapvocab.data.local.entity.QuizResultEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuizResultDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(result: QuizResultEntity): Long

    @Query("SELECT * FROM quiz_results WHERE uuid = :uuid")
    suspend fun getByUuid(uuid: String): QuizResultEntity?

    @Query("SELECT * FROM quiz_results WHERE ownerId = :owner ORDER BY completedAt DESC LIMIT :limit")
    fun getRecentResults(owner: String, limit: Int): Flow<List<QuizResultEntity>>

    @Query("SELECT COUNT(*) FROM quiz_results WHERE ownerId = :owner")
    fun getTotalAttempts(owner: String): Flow<Int>

    @Query(
        "SELECT COALESCE(AVG(score * 100.0 / totalQuestions), 0) FROM quiz_results " +
            "WHERE ownerId = :owner AND totalQuestions > 0"
    )
    fun getAverageScore(owner: String): Flow<Double>

    @Query("SELECT COUNT(*) FROM quiz_results WHERE ownerId = :owner")
    suspend fun countOnce(owner: String): Int

    /** Số bài đã làm từ một thời điểm (dùng để biết hôm nay đã ôn chưa) */
    @Query("SELECT COUNT(*) FROM quiz_results WHERE ownerId = :owner AND completedAt >= :since")
    suspend fun countSince(owner: String, since: Long): Int

    @Query("SELECT uuid FROM quiz_results WHERE ownerId = :owner")
    suspend fun getUuids(owner: String): List<String>

    /** Gộp bộ thẻ: lịch sử ôn tập của bộ cũ trỏ sang bộ mới */
    @Query("UPDATE quiz_results SET deckId = :to WHERE ownerId = :owner AND deckId = :from")
    suspend fun moveDeck(owner: String, from: Int, to: Int)

    @Query("UPDATE quiz_results SET ownerId = :to, updatedAt = :now WHERE ownerId = :from")
    suspend fun reassignOwner(from: String, to: String, now: Long)

    @Query("DELETE FROM quiz_results WHERE ownerId = :owner")
    suspend fun deleteForOwner(owner: String)
}

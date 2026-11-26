package com.finalexam.snapvocab.data.repository

import androidx.room.withTransaction
import com.finalexam.snapvocab.data.local.entity.PendingOpEntity
import com.finalexam.snapvocab.data.local.entity.QuizResultEntity
import com.finalexam.snapvocab.data.session.ChangeTracker

/** Lịch sử ôn tập và thống kê (gộp từ phần Progress của Uyên) */
class ProgressRepository(
    private val tracker: ChangeTracker
) {
    private val db = tracker.db
    private val quizResultDao = db.quizResultDao()
    private val owner get() = tracker.ownerId

    suspend fun saveResult(result: QuizResultEntity) {
        val row = result.copy(id = 0, ownerId = owner, updatedAt = System.currentTimeMillis())
        db.withTransaction {
            quizResultDao.insert(row)
            tracker.enqueue(PendingOpEntity.QUIZ, row.uuid)
        }
        tracker.changed()
    }

    fun getRecentResults(limit: Int = 5) = quizResultDao.getRecentResults(owner, limit)

    fun getTotalAttempts() = quizResultDao.getTotalAttempts(owner)

    fun getAverageScore() = quizResultDao.getAverageScore(owner)
}

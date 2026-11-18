package com.finalexam.snapvocab.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.finalexam.snapvocab.data.local.entity.QuizResultEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuizResultDao {

    @Insert
    suspend fun insert(result: QuizResultEntity)

    @Query("SELECT * FROM quiz_results ORDER BY completedAt DESC")
    fun getAllResults(): Flow<List<QuizResultEntity>>

    @Query("SELECT * FROM quiz_results WHERE deckId = :deckId ORDER BY completedAt DESC")
    fun getResultsByDeck(deckId: Int): Flow<List<QuizResultEntity>>

    @Query("SELECT COUNT(*) FROM quiz_results")
    fun getTotalAttempts(): Flow<Int>

    @Query("""
    SELECT COALESCE(AVG(score * 100.0 / totalQuestions), 0)
    FROM quiz_results
""")
    fun getAverageScore(): Flow<Double>

}

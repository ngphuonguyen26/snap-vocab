package com.finalexam.snapvocab.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.finalexam.snapvocab.data.local.entity.WordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WordDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWord(word: WordEntity): Long

    @Update
    suspend fun updateWord(word: WordEntity)

    @Delete
    suspend fun deleteWord(word: WordEntity)

    @Query("SELECT * FROM words WHERE deckId = :deckId ORDER BY englishWord COLLATE NOCASE ASC")
    fun getWordsByDeck(deckId: Int): Flow<List<WordEntity>>

    @Query("SELECT * FROM words WHERE deckId = :deckId ORDER BY isLearned ASC, createdAt DESC")
    suspend fun getWordsByDeckOnce(deckId: Int): List<WordEntity>

    /** Tất cả từ ở mọi bộ thẻ (ôn tập flashcard "Tất cả từ") */
    @Query("SELECT * FROM words ORDER BY isLearned ASC, createdAt DESC")
    suspend fun getAllWordsOnce(): List<WordEntity>

    @Query("SELECT * FROM words WHERE id = :wordId")
    suspend fun getWordById(wordId: Int): WordEntity?

    @Query(
        """
        SELECT * FROM words
        WHERE deckId = :deckId
        AND (
            englishWord LIKE '%' || :keyword || '%'
            OR vietnameseMeaning LIKE '%' || :keyword || '%'
        )
        ORDER BY englishWord COLLATE NOCASE ASC
        """
    )
    fun searchWords(deckId: Int, keyword: String): Flow<List<WordEntity>>

    /** Dùng để chống thêm trùng từ trong cùng một bộ thẻ */
    @Query(
        """
        SELECT COUNT(*) FROM words
        WHERE deckId = :deckId AND LOWER(TRIM(englishWord)) = LOWER(TRIM(:english)) AND id != :excludeId
        """
    )
    suspend fun countSameWord(deckId: Int, english: String, excludeId: Int = 0): Int

    @Query("UPDATE words SET isLearned = :learned WHERE id = :wordId")
    suspend fun setLearned(wordId: Int, learned: Boolean)

    @Query("SELECT * FROM words ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentWords(limit: Int): Flow<List<WordEntity>>

    /** Tất cả từ đã lưu (chữ thường) để đánh dấu "Đã lưu" khi quét */
    @Query("SELECT DISTINCT LOWER(TRIM(englishWord)) FROM words")
    suspend fun getAllEnglishWords(): List<String>

    @Query("SELECT COUNT(*) FROM words")
    fun countAll(): Flow<Int>

    @Query("SELECT COUNT(*) FROM words WHERE isLearned = 1")
    fun countLearned(): Flow<Int>
}

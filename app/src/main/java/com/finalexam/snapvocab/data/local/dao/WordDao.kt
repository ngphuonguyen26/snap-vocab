package com.finalexam.snapvocab.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.finalexam.snapvocab.data.local.entity.WordEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WordDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertWord(word: WordEntity): Long

    @Update
    suspend fun updateWord(word: WordEntity)

    @Query("DELETE FROM words WHERE id = :id")
    suspend fun hardDelete(id: Int)

    @Query("UPDATE words SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Int, now: Long)

    @Query("SELECT * FROM words WHERE deckId = :deckId AND isDeleted = 0 ORDER BY englishWord COLLATE NOCASE ASC")
    fun getWordsByDeck(deckId: Int): Flow<List<WordEntity>>

    @Query("SELECT * FROM words WHERE deckId = :deckId AND isDeleted = 0 ORDER BY isLearned ASC, createdAt DESC")
    suspend fun getWordsByDeckOnce(deckId: Int): List<WordEntity>

    /** Tất cả từ ở mọi bộ thẻ của người dùng hiện tại */
    @Query("SELECT * FROM words WHERE ownerId = :owner AND isDeleted = 0 ORDER BY isLearned ASC, createdAt DESC")
    suspend fun getAllWordsOnce(owner: String): List<WordEntity>

    @Query("SELECT * FROM words WHERE id = :wordId")
    suspend fun getWordById(wordId: Int): WordEntity?

    @Query("SELECT * FROM words WHERE uuid = :uuid")
    suspend fun getByUuid(uuid: String): WordEntity?

    @Query(
        """
        SELECT * FROM words
        WHERE deckId = :deckId AND isDeleted = 0
        AND (
            englishWord LIKE '%' || :keyword || '%'
            OR vietnameseMeaning LIKE '%' || :keyword || '%'
        )
        ORDER BY englishWord COLLATE NOCASE ASC
        """
    )
    fun searchWords(deckId: Int, keyword: String): Flow<List<WordEntity>>

    /** Chống thêm trùng từ trong cùng một bộ thẻ */
    @Query(
        """
        SELECT COUNT(*) FROM words
        WHERE deckId = :deckId AND isDeleted = 0
        AND LOWER(TRIM(englishWord)) = LOWER(TRIM(:english)) AND id != :excludeId
        """
    )
    suspend fun countSameWord(deckId: Int, english: String, excludeId: Int = 0): Int

    @Query("UPDATE words SET isLearned = :learned, updatedAt = :now WHERE id = :wordId")
    suspend fun setLearned(wordId: Int, learned: Boolean, now: Long)

    @Query("SELECT * FROM words WHERE ownerId = :owner AND isDeleted = 0 ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentWords(owner: String, limit: Int): Flow<List<WordEntity>>

    /** Tất cả từ đã lưu (chữ thường) để đánh dấu "Đã lưu" khi quét */
    @Query("SELECT DISTINCT LOWER(TRIM(englishWord)) FROM words WHERE ownerId = :owner AND isDeleted = 0")
    suspend fun getAllEnglishWords(owner: String): List<String>

    @Query("SELECT COUNT(*) FROM words WHERE ownerId = :owner AND isDeleted = 0")
    fun countAll(owner: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM words WHERE ownerId = :owner AND isDeleted = 0 AND isLearned = 1")
    fun countLearned(owner: String): Flow<Int>

    @Query("SELECT COUNT(*) FROM words WHERE ownerId = :owner AND isDeleted = 0")
    suspend fun countOnce(owner: String): Int

    @Query("SELECT uuid FROM words WHERE ownerId = :owner")
    suspend fun getUuids(owner: String): List<String>

    @Query("UPDATE words SET ownerId = :to, updatedAt = :now WHERE ownerId = :from")
    suspend fun reassignOwner(from: String, to: String, now: Long)

    @Query("DELETE FROM words WHERE ownerId = :owner")
    suspend fun deleteForOwner(owner: String)

    /** Từ cần kiểm tra lại khi có mạng (cũ nhất trước) */
    @Query("SELECT * FROM words WHERE ownerId = :owner AND isDeleted = 0 AND needsCheck = 1 ORDER BY createdAt ASC LIMIT :limit")
    suspend fun getNeedsCheck(owner: String, limit: Int): List<WordEntity>

    @Query("SELECT COUNT(*) FROM words WHERE ownerId = :owner AND isDeleted = 0 AND needsCheck = 1")
    suspend fun countNeedsCheck(owner: String): Int

    @Query("UPDATE words SET needsCheck = 1 WHERE ownerId = :owner AND isDeleted = 0")
    suspend fun markAllForCheck(owner: String)

    @Query("UPDATE words SET needsCheck = 0 WHERE id IN (:ids)")
    suspend fun markChecked(ids: List<Int>)
}

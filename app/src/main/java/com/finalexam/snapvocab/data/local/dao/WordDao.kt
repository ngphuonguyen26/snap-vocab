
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
    suspend fun insertWord(word: WordEntity)

    @Update
    suspend fun updateWord(word: WordEntity)

    @Delete
    suspend fun deleteWord(word: WordEntity)

    @Query("SELECT * FROM words WHERE deckId = :deckId ORDER BY englishWord ASC")
    fun getWordsByDeck(deckId: Int): Flow<List<WordEntity>>

    @Query("SELECT * FROM words WHERE id = :wordId")
    suspend fun getWordById(wordId: Int): WordEntity?


    @Query("""
    SELECT * FROM words
    WHERE deckId = :deckId
    AND (
        englishWord LIKE '%' || :keyword || '%'
        OR vietnameseMeaning LIKE '%' || :keyword || '%'
    )
    ORDER BY englishWord ASC
""")
    fun searchWords(
        deckId: Int,
        keyword: String
    ): Flow<List<WordEntity>>

    @Query("SELECT COUNT(*) FROM words")
    fun getTotalWords(): Flow<Int>
}

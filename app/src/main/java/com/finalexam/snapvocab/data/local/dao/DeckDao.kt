package com.finalexam.snapvocab.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import kotlinx.coroutines.flow.Flow

@Dao
interface DeckDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: DeckEntity): Long

    @Update
    suspend fun updateDeck(deck: DeckEntity)

    @Delete
    suspend fun deleteDeck(deck: DeckEntity)

    @Query("SELECT * FROM decks ORDER BY createdAt DESC")
    fun getAllDecks(): Flow<List<DeckEntity>>

    @Query("SELECT * FROM decks ORDER BY createdAt DESC")
    suspend fun getAllDecksOnce(): List<DeckEntity>

    @Query("SELECT * FROM decks WHERE id = :deckId")
    suspend fun getDeckById(deckId: Int): DeckEntity?

    @Query("SELECT COUNT(*) FROM decks WHERE LOWER(name) = LOWER(:name) AND id != :excludeId")
    suspend fun countByName(name: String, excludeId: Int = 0): Int

    @Query(
        """
        SELECT decks.*,
               COUNT(words.id) AS wordCount,
               COALESCE(SUM(CASE WHEN words.isLearned = 1 THEN 1 ELSE 0 END), 0) AS learnedCount
        FROM decks
        LEFT JOIN words ON words.deckId = decks.id
        GROUP BY decks.id
        ORDER BY decks.createdAt DESC
        """
    )
    fun getDecksWithStats(): Flow<List<DeckWithStats>>

    @Query(
        """
        SELECT decks.*,
               COUNT(words.id) AS wordCount,
               COALESCE(SUM(CASE WHEN words.isLearned = 1 THEN 1 ELSE 0 END), 0) AS learnedCount
        FROM decks
        LEFT JOIN words ON words.deckId = decks.id
        WHERE decks.id = :deckId
        GROUP BY decks.id
        """
    )
    fun getDeckWithStats(deckId: Int): Flow<DeckWithStats?>
}

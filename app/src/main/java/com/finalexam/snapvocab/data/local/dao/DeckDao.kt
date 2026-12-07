package com.finalexam.snapvocab.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import kotlinx.coroutines.flow.Flow

/** Mọi truy vấn hiển thị đều lọc theo ownerId và bỏ qua bản ghi đã xoá mềm */
@Dao
interface DeckDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertDeck(deck: DeckEntity): Long

    @Update
    suspend fun updateDeck(deck: DeckEntity)

    /** Xoá hẳn (từ trong bộ thẻ bị xoá theo nhờ CASCADE) */
    @Query("DELETE FROM decks WHERE id = :id")
    suspend fun hardDelete(id: Int)

    @Query("UPDATE decks SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Int, now: Long)

    @Query("SELECT * FROM decks WHERE ownerId = :owner AND isDeleted = 0 ORDER BY createdAt DESC")
    fun getAllDecks(owner: String): Flow<List<DeckEntity>>

    @Query("SELECT * FROM decks WHERE ownerId = :owner AND isDeleted = 0 ORDER BY createdAt DESC")
    suspend fun getAllDecksOnce(owner: String): List<DeckEntity>

    @Query("SELECT * FROM decks WHERE id = :deckId")
    suspend fun getDeckById(deckId: Int): DeckEntity?

    @Query("SELECT * FROM decks WHERE uuid = :uuid")
    suspend fun getByUuid(uuid: String): DeckEntity?

    @Query(
        "SELECT COUNT(*) FROM decks WHERE ownerId = :owner AND isDeleted = 0 " +
            "AND LOWER(name) = LOWER(:name) AND id != :excludeId"
    )
    suspend fun countByName(owner: String, name: String, excludeId: Int = 0): Int

    @Query(
        """
        SELECT decks.*,
               COUNT(words.id) AS wordCount,
               COALESCE(SUM(CASE WHEN words.isLearned = 1 THEN 1 ELSE 0 END), 0) AS learnedCount
        FROM decks
        LEFT JOIN words ON words.deckId = decks.id AND words.isDeleted = 0
        WHERE decks.ownerId = :owner AND decks.isDeleted = 0
        GROUP BY decks.id
        ORDER BY decks.createdAt DESC
        """
    )
    fun getDecksWithStats(owner: String): Flow<List<DeckWithStats>>

    @Query(
        """
        SELECT decks.*,
               COUNT(words.id) AS wordCount,
               COALESCE(SUM(CASE WHEN words.isLearned = 1 THEN 1 ELSE 0 END), 0) AS learnedCount
        FROM decks
        LEFT JOIN words ON words.deckId = decks.id AND words.isDeleted = 0
        WHERE decks.id = :deckId AND decks.isDeleted = 0
        GROUP BY decks.id
        """
    )
    fun getDeckWithStats(deckId: Int): Flow<DeckWithStats?>

    @Query("SELECT COUNT(*) FROM decks WHERE ownerId = :owner AND isDeleted = 0")
    suspend fun countOnce(owner: String): Int

    @Query("SELECT uuid FROM decks WHERE ownerId = :owner")
    suspend fun getUuids(owner: String): List<String>

    @Query("UPDATE decks SET ownerId = :to, updatedAt = :now WHERE ownerId = :from")
    suspend fun reassignOwner(from: String, to: String, now: Long)

    @Query("DELETE FROM decks WHERE ownerId = :owner")
    suspend fun deleteForOwner(owner: String)
}

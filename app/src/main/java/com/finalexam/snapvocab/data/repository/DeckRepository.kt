package com.finalexam.snapvocab.data.repository

import com.finalexam.snapvocab.data.local.dao.DeckDao
import com.finalexam.snapvocab.data.local.entity.DeckEntity

class DeckRepository(
    private val deckDao: DeckDao
) {
    fun getAllDecks() = deckDao.getAllDecks()

    suspend fun getAllDecksOnce() = deckDao.getAllDecksOnce()

    fun getDecksWithStats() = deckDao.getDecksWithStats()

    fun getDeckWithStats(id: Int) = deckDao.getDeckWithStats(id)

    suspend fun getDeckById(id: Int) = deckDao.getDeckById(id)

    suspend fun isNameTaken(name: String, excludeId: Int = 0) =
        deckDao.countByName(name.trim(), excludeId) > 0

    suspend fun insertDeck(deck: DeckEntity): Long = deckDao.insertDeck(deck)

    suspend fun updateDeck(deck: DeckEntity) = deckDao.updateDeck(deck)

    suspend fun deleteDeck(deck: DeckEntity) = deckDao.deleteDeck(deck)
}

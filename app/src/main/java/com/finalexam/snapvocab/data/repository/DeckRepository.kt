
package com.finalexam.snapvocab.data.repository

import com.finalexam.snapvocab.data.local.dao.DeckDao
import com.finalexam.snapvocab.data.local.entity.DeckEntity

class DeckRepository(
    private val deckDao: DeckDao
) {
    fun getAllDecks() = deckDao.getAllDecks()

    suspend fun getDeckById(id: Int) =
        deckDao.getDeckById(id)

    suspend fun insertDeck(deck: DeckEntity) =
        deckDao.insertDeck(deck)

    suspend fun updateDeck(deck: DeckEntity) =
        deckDao.updateDeck(deck)

    suspend fun deleteDeck(deck: DeckEntity) =
        deckDao.deleteDeck(deck)
}

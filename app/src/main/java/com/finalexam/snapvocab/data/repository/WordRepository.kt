
package com.finalexam.snapvocab.data.repository

import com.finalexam.snapvocab.data.local.dao.WordDao
import com.finalexam.snapvocab.data.local.entity.WordEntity

class WordRepository(
    private val wordDao: WordDao
) {
    fun getWordsByDeck(deckId: Int) =
        wordDao.getWordsByDeck(deckId)

    suspend fun getWordById(id: Int) =
        wordDao.getWordById(id)

    suspend fun insertWord(word: WordEntity) =
        wordDao.insertWord(word)

    suspend fun updateWord(word: WordEntity) =
        wordDao.updateWord(word)

    suspend fun deleteWord(word: WordEntity) =
        wordDao.deleteWord(word)

    fun searchWords(deckId: Int, keyword: String) =
        wordDao.searchWords(deckId, keyword)
}

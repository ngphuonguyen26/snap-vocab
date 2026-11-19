package com.finalexam.snapvocab.data.repository

import com.finalexam.snapvocab.data.local.dao.WordDao
import com.finalexam.snapvocab.data.local.entity.WordEntity

class WordRepository(
    private val wordDao: WordDao
) {
    fun getWordsByDeck(deckId: Int) = wordDao.getWordsByDeck(deckId)

    suspend fun getWordsByDeckOnce(deckId: Int) = wordDao.getWordsByDeckOnce(deckId)

    suspend fun getAllWordsOnce() = wordDao.getAllWordsOnce()

    fun searchWords(deckId: Int, keyword: String) = wordDao.searchWords(deckId, keyword)

    fun getRecentWords(limit: Int = 5) = wordDao.getRecentWords(limit)

    fun countAll() = wordDao.countAll()

    suspend fun getAllEnglishWords(): Set<String> = wordDao.getAllEnglishWords().toSet()

    fun countLearned() = wordDao.countLearned()

    suspend fun getWordById(id: Int) = wordDao.getWordById(id)

    suspend fun isDuplicate(deckId: Int, english: String, excludeId: Int = 0) =
        wordDao.countSameWord(deckId, english, excludeId) > 0

    suspend fun insertWord(word: WordEntity): Long = wordDao.insertWord(word)

    suspend fun updateWord(word: WordEntity) = wordDao.updateWord(word)

    suspend fun deleteWord(word: WordEntity) = wordDao.deleteWord(word)

    suspend fun setLearned(wordId: Int, learned: Boolean) = wordDao.setLearned(wordId, learned)
}

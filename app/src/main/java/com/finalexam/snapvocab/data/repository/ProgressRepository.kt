
package com.finalexam.snapvocab.data.repository

import com.finalexam.snapvocab.data.local.dao.DeckDao
import com.finalexam.snapvocab.data.local.dao.WordDao
import com.finalexam.snapvocab.data.local.dao.QuizResultDao

class ProgressRepository(
    private val deckDao: DeckDao,
    private val wordDao: WordDao,
    private val quizResultDao: QuizResultDao
) {
    fun getTotalDecks() = deckDao.getAllDecks()

    fun getTotalWords() = wordDao.getTotalWords()

    fun getTotalAttempts() = quizResultDao.getTotalAttempts()

    fun getAverageScore() = quizResultDao.getAverageScore()

    fun getQuizHistory() = quizResultDao.getAllResults()
}

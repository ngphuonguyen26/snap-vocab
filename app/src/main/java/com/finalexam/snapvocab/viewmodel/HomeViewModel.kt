package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.data.repository.WordRepository

class HomeViewModel(
    wordRepository: WordRepository,
    private val deckRepository: DeckRepository
) : ViewModel() {

    val recentWords = wordRepository.getRecentWords(5)
    val totalWords = wordRepository.countAll()
    val learnedWords = wordRepository.countLearned()
    val decks = deckRepository.getDecksWithStats()
}

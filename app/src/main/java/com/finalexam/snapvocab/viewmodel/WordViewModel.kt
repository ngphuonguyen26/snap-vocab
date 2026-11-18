
package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.repository.WordRepository
import kotlinx.coroutines.launch

class WordViewModel(
    private val repository: WordRepository
) : ViewModel() {

    fun getWordsByDeck(deckId: Int) =
        repository.getWordsByDeck(deckId)

    fun searchWords(deckId: Int, keyword: String) =
        repository.searchWords(deckId, keyword)

    fun insertWord(word: WordEntity) {
        if (word.englishWord.isBlank() ||
            word.vietnameseMeaning.isBlank()
        ) return

        viewModelScope.launch {
            repository.insertWord(word)
        }
    }

    fun updateWord(word: WordEntity) {
        if (word.englishWord.isBlank() ||
            word.vietnameseMeaning.isBlank()
        ) return

        viewModelScope.launch {
            repository.updateWord(word)
        }
    }

    fun deleteWord(word: WordEntity) {
        viewModelScope.launch {
            repository.deleteWord(word)
        }
    }
}

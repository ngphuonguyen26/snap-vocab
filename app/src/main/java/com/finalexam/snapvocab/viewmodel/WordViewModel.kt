package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.data.repository.WordRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

/** ViewModel cho màn "Từ trong bộ thẻ" */
@OptIn(ExperimentalCoroutinesApi::class)
class WordViewModel(
    private val wordRepository: WordRepository,
    private val deckRepository: DeckRepository
) : ViewModel() {

    private val deckId = MutableStateFlow(-1)
    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(LearnFilter.ALL)

    val deck: Flow<DeckWithStats?> = deckId.flatMapLatest { deckRepository.getDeckWithStats(it) }

    private val searchedWords: Flow<List<WordEntity>> =
        combine(deckId, query) { id, q -> id to q }
            .flatMapLatest { (id, q) ->
                if (q.isBlank()) wordRepository.getWordsByDeck(id)
                else wordRepository.searchWords(id, q)
            }

    val words: Flow<List<WordEntity>> = combine(searchedWords, filter) { list, f ->
        when (f) {
            LearnFilter.ALL -> list
            LearnFilter.TO_REVIEW -> list.filter { !it.isLearned }
            LearnFilter.LEARNED -> list.filter { it.isLearned }
        }
    }

    fun setDeck(id: Int) { deckId.value = id }

    fun setQuery(value: String) { query.value = value.trim() }

    fun setFilter(value: LearnFilter) { filter.value = value }

    fun deleteWord(word: WordEntity) {
        viewModelScope.launch { wordRepository.deleteWord(word) }
    }

    fun toggleLearned(word: WordEntity) {
        viewModelScope.launch { wordRepository.setLearned(word.id, !word.isLearned) }
    }

    fun deleteDeck(deck: DeckEntity) {
        viewModelScope.launch { deckRepository.deleteDeck(deck) }
    }
}

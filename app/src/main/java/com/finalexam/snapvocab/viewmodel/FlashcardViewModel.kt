package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.local.entity.WordEntity
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.ui.common.Nav
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class FlashcardState(
    val loading: Boolean = true,
    val cards: List<WordEntity> = emptyList(),
    val index: Int = 0,
    val revealed: Boolean = false,
    val learnedThisSession: Int = 0,
    val finished: Boolean = false
) {
    val current: WordEntity? get() = cards.getOrNull(index)
}

class FlashcardViewModel(
    private val wordRepository: WordRepository
) : ViewModel() {

    private val _state = MutableStateFlow(FlashcardState())
    val state: StateFlow<FlashcardState> = _state.asStateFlow()

    private var deckId = -1

    fun load(deckId: Int, onlyToReview: Boolean = false) {
        this.deckId = deckId
        viewModelScope.launch {
            val all = if (deckId == Nav.ALL_DECKS) wordRepository.getAllWordsOnce()
            else wordRepository.getWordsByDeckOnce(deckId)
            val cards = if (onlyToReview) all.filter { !it.isLearned } else all
            _state.value = FlashcardState(loading = false, cards = cards.shuffled())
        }
    }

    fun flip() {
        _state.value = _state.value.copy(revealed = !_state.value.revealed)
    }

    fun previous() {
        val s = _state.value
        if (s.index > 0) _state.value = s.copy(index = s.index - 1, revealed = false)
    }

    fun next() = moveNext(learned = null)

    /** Đánh dấu thuộc / chưa thuộc rồi sang thẻ tiếp theo */
    fun answer(learned: Boolean) = moveNext(learned)

    private fun moveNext(learned: Boolean?) {
        val s = _state.value
        val card = s.current ?: return
        var learnedCount = s.learnedThisSession
        var cards = s.cards

        if (learned != null) {
            viewModelScope.launch { wordRepository.setLearned(card.id, learned) }
            cards = cards.toMutableList().also { it[s.index] = card.copy(isLearned = learned) }
            if (learned) learnedCount++
        }

        _state.value = if (s.index + 1 >= cards.size) {
            s.copy(cards = cards, learnedThisSession = learnedCount, finished = true, revealed = false)
        } else {
            s.copy(cards = cards, index = s.index + 1, learnedThisSession = learnedCount, revealed = false)
        }
    }

    fun restart(onlyToReview: Boolean) = load(deckId, onlyToReview)
}

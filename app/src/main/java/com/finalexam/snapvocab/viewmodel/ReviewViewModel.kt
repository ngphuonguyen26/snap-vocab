package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import com.finalexam.snapvocab.data.repository.DeckRepository

/** Màn Ôn tập: cần danh sách bộ thẻ kèm số từ / số từ cần ôn */
class ReviewViewModel(deckRepository: DeckRepository) : ViewModel() {
    val decks = deckRepository.getDecksWithStats()
}

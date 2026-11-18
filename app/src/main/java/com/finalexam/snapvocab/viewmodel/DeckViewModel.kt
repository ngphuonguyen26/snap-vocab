
package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.repository.DeckRepository
import kotlinx.coroutines.launch

class DeckViewModel(
    private val repository: DeckRepository
) : ViewModel() {

    val allDecks = repository.getAllDecks()

    fun insertDeck(name: String, description: String = "") {
        if (name.isBlank()) return

        viewModelScope.launch {
            repository.insertDeck(
                DeckEntity(
                    name = name.trim(),
                    description = description.trim()
                )
            )
        }
    }

    fun updateDeck(deck: DeckEntity) {
        if (deck.name.isBlank()) return

        viewModelScope.launch {
            repository.updateDeck(deck)
        }
    }

    fun deleteDeck(deck: DeckEntity) {
        viewModelScope.launch {
            repository.deleteDeck(deck)
        }
    }
}

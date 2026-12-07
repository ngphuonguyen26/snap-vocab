package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.local.entity.DeckEntity
import com.finalexam.snapvocab.data.local.model.DeckWithStats
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.utils.SaveResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

enum class LearnFilter { ALL, TO_REVIEW, LEARNED }

class DeckViewModel(
    private val repository: DeckRepository
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(LearnFilter.ALL)

    /** Toàn bộ bộ thẻ (để đếm số lượng trên các chip lọc) */
    val allDecks: Flow<List<DeckWithStats>> = repository.getDecksWithStats()

    /** Bộ thẻ sau khi áp dụng ô tìm kiếm + chip lọc */
    val decks: Flow<List<DeckWithStats>> =
        combine(allDecks, query, filter) { list, q, f ->
            list.filter { item ->
                val matchQuery = q.isBlank() ||
                        item.deck.name.contains(q, ignoreCase = true) ||
                        item.deck.description.contains(q, ignoreCase = true)
                val matchFilter = when (f) {
                    LearnFilter.ALL -> true
                    LearnFilter.TO_REVIEW -> item.toReviewCount > 0
                    LearnFilter.LEARNED -> item.wordCount > 0 && item.toReviewCount == 0
                }
                matchQuery && matchFilter
            }
        }

    fun setQuery(value: String) { query.value = value.trim() }

    fun setFilter(value: LearnFilter) { filter.value = value }

    /** Thêm mới (existing = null) hoặc cập nhật bộ thẻ */
    suspend fun saveDeck(
        existing: DeckEntity?,
        name: String,
        description: String,
        icon: String
    ): SaveResult {
        val cleanName = name.trim()
        if (cleanName.isBlank()) return SaveResult.MissingName
        if (repository.isNameTaken(cleanName, existing?.id ?: 0)) return SaveResult.Duplicate

        return if (existing == null) {
            val id = repository.insertDeck(
                DeckEntity(name = cleanName, description = description.trim(), icon = icon)
            )
            SaveResult.Success(id)
        } else {
            repository.updateDeck(
                existing.copy(name = cleanName, description = description.trim(), icon = icon)
            )
            SaveResult.Success(existing.id.toLong())
        }
    }

    fun deleteDeck(deck: DeckEntity) {
        viewModelScope.launch { repository.deleteDeck(deck) }
    }
}

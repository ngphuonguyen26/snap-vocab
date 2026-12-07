package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.data.repository.ProfileRepository
import com.finalexam.snapvocab.data.repository.ProgressRepository
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.data.sync.SyncWorker
import com.finalexam.snapvocab.ui.common.Nav
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/** Một dòng trong lịch sử ôn tập */
data class QuizHistoryItem(
    val title: String,
    val modeTitle: String,
    val score: Int,
    val total: Int,
    val completedAt: Long
) {
    val percent: Int get() = if (total == 0) 0 else score * 100 / total
}

/** Màn Hồ sơ: gộp Profile + Progress của Uyên, thêm trạng thái đồng bộ */
class ProfileViewModel(
    private val profileRepository: ProfileRepository,
    progressRepository: ProgressRepository,
    wordRepository: WordRepository,
    deckRepository: DeckRepository,
    /** Số thay đổi còn trong pending_ops */
    val pendingCount: Flow<Int>
) : ViewModel() {

    val profile = profileRepository.getProfile()
    val totalWords = wordRepository.countAll()
    val learnedWords = wordRepository.countLearned()
    val attempts = progressRepository.getTotalAttempts()
    val averageScore = progressRepository.getAverageScore()

    val history = progressRepository.getRecentResults(5)
        .combine(deckRepository.getAllDecks()) { results, decks ->
            val names = decks.associate { it.id to it.name }
            results.map { r ->
                QuizHistoryItem(
                    title = when (r.deckId) {
                        Nav.ALL_DECKS -> "Tất cả bộ thẻ"
                        SyncWorker.DELETED_DECK -> "Bộ thẻ đã xoá"
                        else -> names[r.deckId] ?: "Bộ thẻ đã xoá"
                    },
                    modeTitle = runCatching { QuizMode.valueOf(r.mode).title }.getOrDefault(r.mode),
                    score = r.score,
                    total = r.totalQuestions,
                    completedAt = r.completedAt
                )
            }
        }

    fun saveName(name: String, email: String) {
        viewModelScope.launch { profileRepository.saveProfile(name, email) }
    }
}

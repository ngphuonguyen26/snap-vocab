
package com.finalexam.snapvocab.viewmodel

import androidx.lifecycle.ViewModel
import com.finalexam.snapvocab.data.repository.ProgressRepository

class ProgressViewModel(
    private val repository: ProgressRepository
) : ViewModel() {

    fun getTotalDecks() = repository.getTotalDecks()

    fun getTotalWords() = repository.getTotalWords()

    fun getTotalAttempts() = repository.getTotalAttempts()

    fun getAverageScore() = repository.getAverageScore()

    fun getQuizHistory() = repository.getQuizHistory()
}

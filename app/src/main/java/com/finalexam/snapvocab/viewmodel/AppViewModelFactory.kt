package com.finalexam.snapvocab.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.finalexam.snapvocab.data.ServiceLocator

/** Một factory chung cho mọi ViewModel trong app */
class AppViewModelFactory(context: Context) : ViewModelProvider.Factory {

    private val app = context.applicationContext as Application

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val deckRepo = ServiceLocator.deckRepository(app)
        val wordRepo = ServiceLocator.wordRepository(app)

        val viewModel: ViewModel = when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) ->
                HomeViewModel(wordRepo, deckRepo, ServiceLocator.profileRepository(app))
            modelClass.isAssignableFrom(DeckViewModel::class.java) ->
                DeckViewModel(deckRepo)
            modelClass.isAssignableFrom(WordViewModel::class.java) ->
                WordViewModel(wordRepo, deckRepo)
            modelClass.isAssignableFrom(WordEditorViewModel::class.java) ->
                WordEditorViewModel(
                    wordRepo, deckRepo,
                    ServiceLocator.dictionaryApi, ServiceLocator.translateApi, ServiceLocator.geminiVisionApi
                )
            modelClass.isAssignableFrom(FlashcardViewModel::class.java) ->
                FlashcardViewModel(wordRepo)
            modelClass.isAssignableFrom(ReviewViewModel::class.java) ->
                ReviewViewModel(deckRepo)
            modelClass.isAssignableFrom(QuizViewModel::class.java) ->
                QuizViewModel(wordRepo, ServiceLocator.progressRepository(app))
            modelClass.isAssignableFrom(ScanViewModel::class.java) ->
                ScanViewModel(
                    app, wordRepo, deckRepo,
                    ServiceLocator.dictionaryApi, ServiceLocator.translateApi, ServiceLocator.geminiVisionApi
                )
            modelClass.isAssignableFrom(ProfileViewModel::class.java) ->
                ProfileViewModel(
                    ServiceLocator.profileRepository(app), ServiceLocator.progressRepository(app),
                    wordRepo, deckRepo, ServiceLocator.pendingCount(app)
                )
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
        return viewModel as T
    }
}

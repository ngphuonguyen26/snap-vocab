package com.finalexam.snapvocab.ui.common

import android.content.Context
import android.content.Intent
import com.finalexam.snapvocab.ui.camera.ScanActivity
import com.finalexam.snapvocab.ui.deck.DeckActivity
import com.finalexam.snapvocab.ui.flashcard.FlashcardActivity
import com.finalexam.snapvocab.ui.home.HomeActivity
import com.finalexam.snapvocab.ui.review.QuizActivity
import com.finalexam.snapvocab.ui.review.ReviewActivity
import com.finalexam.snapvocab.viewmodel.QuizMode
import com.finalexam.snapvocab.ui.wordbook.AddEditWordActivity
import com.finalexam.snapvocab.ui.wordbook.WordActivity

/** Gom các Intent điều hướng giữa màn hình vào một chỗ */
object Nav {
    const val EXTRA_DECK_ID = "deckId"
    const val EXTRA_DECK_NAME = "deckName"
    const val EXTRA_WORD_ID = "wordId"
    const val EXTRA_QUIZ_MODE = "quizMode"

    /** deckId đặc biệt: ôn tập tất cả từ ở mọi bộ thẻ */
    const val ALL_DECKS = 0

    fun home(context: Context) = Intent(context, HomeActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)

    fun decks(context: Context) = Intent(context, DeckActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)

    fun scan(context: Context) = Intent(context, ScanActivity::class.java)

    /** Tab Ôn tập (chọn bộ thẻ + cách ôn) */
    fun review(context: Context) = Intent(context, ReviewActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)

    fun quiz(context: Context, deckId: Int, mode: QuizMode) =
        Intent(context, QuizActivity::class.java)
            .putExtra(EXTRA_DECK_ID, deckId)
            .putExtra(EXTRA_QUIZ_MODE, mode.name)

    fun words(context: Context, deckId: Int, deckName: String) =
        Intent(context, WordActivity::class.java)
            .putExtra(EXTRA_DECK_ID, deckId)
            .putExtra(EXTRA_DECK_NAME, deckName)

    fun addWord(context: Context, deckId: Int) =
        Intent(context, AddEditWordActivity::class.java).putExtra(EXTRA_DECK_ID, deckId)

    fun editWord(context: Context, wordId: Int) =
        Intent(context, AddEditWordActivity::class.java).putExtra(EXTRA_WORD_ID, wordId)

    fun flashcard(context: Context, deckId: Int, deckName: String) =
        Intent(context, FlashcardActivity::class.java)
            .putExtra(EXTRA_DECK_ID, deckId)
            .putExtra(EXTRA_DECK_NAME, deckName)
}

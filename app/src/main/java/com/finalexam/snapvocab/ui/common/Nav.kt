package com.finalexam.snapvocab.ui.common

import android.content.Context
import android.content.Intent
import com.finalexam.snapvocab.ui.auth.LoginActivity
import com.finalexam.snapvocab.ui.auth.RegisterActivity
import com.finalexam.snapvocab.ui.camera.ScanActivity
import com.finalexam.snapvocab.ui.flashcard.FlashcardActivity
import com.finalexam.snapvocab.ui.home.HomeActivity
import com.finalexam.snapvocab.ui.profile.ProfileActivity
import com.finalexam.snapvocab.ui.review.QuizActivity
import com.finalexam.snapvocab.viewmodel.QuizMode
import com.finalexam.snapvocab.ui.wordbook.AddEditWordActivity
import com.finalexam.snapvocab.ui.wordbook.WordActivity

/** Gom các Intent điều hướng giữa màn hình vào một chỗ */
object Nav {
    const val EXTRA_DECK_ID = "deckId"
    const val EXTRA_DECK_NAME = "deckName"
    const val EXTRA_WORD_ID = "wordId"
    const val EXTRA_QUIZ_MODE = "quizMode"
    const val EXTRA_QUESTION_COUNT = "questionCount"
    const val EXTRA_SECONDS_PER_QUESTION = "secondsPerQuestion"
    const val EXTRA_TAB = "tab"

    /** deckId đặc biệt: ôn tập tất cả từ ở mọi bộ thẻ */
    const val ALL_DECKS = 0

    /** Màn chính có thanh điều hướng dưới; tab = tab muốn mở */
    fun home(context: Context, tab: Tab = Tab.HOME) = Intent(context, HomeActivity::class.java)
        .putExtra(EXTRA_TAB, tab.name)
        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

    /** Sau khi đăng nhập/đăng ký: mở Trang chủ và xoá các màn đăng nhập khỏi lịch sử */
    fun homeAfterLogin(context: Context) = Intent(context, HomeActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    /** Màn giới thiệu "Bắt đầu khám phá" (xoá các màn đang mở), dùng sau khi đăng xuất */
    fun splash(context: Context) = Intent(context, com.finalexam.snapvocab.MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    /** Màn đăng nhập (xoá các màn đang mở, dùng khi chưa đăng nhập hoặc đăng xuất) */
    fun login(context: Context) = Intent(context, LoginActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

    fun register(context: Context) = Intent(context, RegisterActivity::class.java)

    fun profile(context: Context) = Intent(context, ProfileActivity::class.java)

    fun scan(context: Context) = Intent(context, ScanActivity::class.java)

    /** secondsPerQuestion = 0: không giới hạn thời gian */
    fun quiz(context: Context, deckId: Int, mode: QuizMode, count: Int = 10, secondsPerQuestion: Int = 0) =
        Intent(context, QuizActivity::class.java)
            .putExtra(EXTRA_DECK_ID, deckId)
            .putExtra(EXTRA_QUIZ_MODE, mode.name)
            .putExtra(EXTRA_QUESTION_COUNT, count)
            .putExtra(EXTRA_SECONDS_PER_QUESTION, secondsPerQuestion)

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

package com.finalexam.snapvocab.data.quiz

import android.content.Context

/** Lựa chọn của người dùng cho bài quiz: số câu, giới hạn thời gian mỗi câu (5 - 30 giây) */
object QuizSettings {

    const val MIN_SECONDS = 5
    const val MAX_SECONDS = 30
    const val MAX_QUESTIONS = 50

    private const val PREFS = "quiz_settings"
    private const val KEY_COUNT = "count"
    private const val KEY_TIMED = "timed"
    private const val KEY_SECONDS = "seconds"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun count(context: Context) = prefs(context).getInt(KEY_COUNT, 10)
    fun setCount(context: Context, value: Int) = prefs(context).edit().putInt(KEY_COUNT, value).apply()

    fun isTimed(context: Context) = prefs(context).getBoolean(KEY_TIMED, false)
    fun setTimed(context: Context, value: Boolean) = prefs(context).edit().putBoolean(KEY_TIMED, value).apply()

    fun seconds(context: Context) = prefs(context).getInt(KEY_SECONDS, 15).coerceIn(MIN_SECONDS, MAX_SECONDS)
    fun setSeconds(context: Context, value: Int) =
        prefs(context).edit().putInt(KEY_SECONDS, value.coerceIn(MIN_SECONDS, MAX_SECONDS)).apply()
}

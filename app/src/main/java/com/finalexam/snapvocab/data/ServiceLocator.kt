package com.finalexam.snapvocab.data

import android.content.Context
import com.finalexam.snapvocab.BuildConfig
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.remote.DictionaryApi
import com.finalexam.snapvocab.data.remote.GeminiVisionApi
import com.finalexam.snapvocab.data.remote.TranslateApi
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.data.repository.WordRepository

/** Nơi tạo repository dùng chung cho toàn app (thay cho thư viện DI) */
object ServiceLocator {

    fun deckRepository(context: Context) =
        DeckRepository(DatabaseProvider.getDatabase(context).deckDao())

    fun wordRepository(context: Context) =
        WordRepository(DatabaseProvider.getDatabase(context).wordDao())

    val dictionaryApi: DictionaryApi by lazy { DictionaryApi() }

    val translateApi: TranslateApi by lazy { TranslateApi() }

    /** API key đọc từ local.properties qua BuildConfig */
    val geminiVisionApi: GeminiVisionApi by lazy { GeminiVisionApi(BuildConfig.GEMINI_API_KEY) }
}

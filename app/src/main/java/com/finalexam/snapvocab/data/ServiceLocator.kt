package com.finalexam.snapvocab.data

import android.content.Context
import com.finalexam.snapvocab.BuildConfig
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.data.remote.DictionaryApi
import com.finalexam.snapvocab.data.remote.GeminiVisionApi
import com.finalexam.snapvocab.data.remote.TranslateApi
import com.finalexam.snapvocab.data.repository.DeckRepository
import com.finalexam.snapvocab.data.repository.ProfileRepository
import com.finalexam.snapvocab.data.repository.ProgressRepository
import com.finalexam.snapvocab.data.repository.WordRepository
import com.finalexam.snapvocab.data.session.AccountData
import com.finalexam.snapvocab.data.session.ChangeTracker
import com.finalexam.snapvocab.data.sync.SyncScheduler
import com.finalexam.snapvocab.ui.auth.UserSession

/** Nơi tạo repository dùng chung cho toàn app (thay cho thư viện DI) */
object ServiceLocator {

    private fun db(context: Context) = DatabaseProvider.getDatabase(context)

    /** Người dùng hiện tại được đọc lại mỗi lần truy vấn, nên đổi tài khoản không cần tạo lại repository */
    private fun tracker(context: Context): ChangeTracker {
        val app = context.applicationContext
        return ChangeTracker(db(app), { UserSession.ownerId }) { SyncScheduler.requestSync(app) }
    }

    fun deckRepository(context: Context) = DeckRepository(tracker(context))

    fun wordRepository(context: Context) = WordRepository(tracker(context))

    fun progressRepository(context: Context) = ProgressRepository(tracker(context))

    fun profileRepository(context: Context) = ProfileRepository(db(context).profileDao()) { UserSession.ownerId }

    fun accountData(context: Context) = AccountData(db(context))

    /** Số thay đổi chưa đồng bộ của người dùng hiện tại */
    fun pendingCount(context: Context) = db(context).pendingOpDao().countFlow(UserSession.ownerId)

    val dictionaryApi: DictionaryApi by lazy { DictionaryApi() }

    val translateApi: TranslateApi by lazy { TranslateApi() }

    /** API key đọc từ local.properties qua BuildConfig */
    val geminiVisionApi: GeminiVisionApi by lazy { GeminiVisionApi(BuildConfig.GEMINI_API_KEY) }
}

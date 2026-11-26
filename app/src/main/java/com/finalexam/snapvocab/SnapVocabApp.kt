package com.finalexam.snapvocab

import android.app.Application
import com.finalexam.snapvocab.data.sync.SyncScheduler
import com.finalexam.snapvocab.ui.auth.UserSession
import com.finalexam.snapvocab.ui.common.ThemeManager

class SnapVocabApp : Application() {

    override fun onCreate() {
        super.onCreate()
        UserSession.init(this)
        // Áp dụng chế độ Sáng / Tối đã lưu trước khi mở màn hình đầu tiên
        ThemeManager.applySavedTheme(this)
        // Đã đăng nhập: đồng bộ khi mở app + định kỳ 15 phút (không có mạng thì WorkManager tự chờ)
        if (UserSession.isLoggedIn) {
            SyncScheduler.schedulePeriodic(this)
            SyncScheduler.requestSync(this)
        }
    }
}

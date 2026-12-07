package com.finalexam.snapvocab

import android.app.Application
import com.finalexam.snapvocab.data.sync.SyncScheduler
import com.finalexam.snapvocab.ui.auth.UserSession
import com.finalexam.snapvocab.data.remote.OfflineTranslator
import com.finalexam.snapvocab.ui.common.AppToast
import com.finalexam.snapvocab.ui.common.SoundFx
import com.finalexam.snapvocab.ui.common.WordCheckCoordinator
import com.finalexam.snapvocab.utils.NetworkMonitor
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import com.finalexam.snapvocab.ui.common.ThemeManager
import com.finalexam.snapvocab.data.reminder.ReminderNotifier
import com.finalexam.snapvocab.data.reminder.ReminderScheduler

class SnapVocabApp : Application() {

    override fun onCreate() {
        super.onCreate()
        UserSession.init(this)
        AppToast.install(this)
        SoundFx.init(this)
        NetworkMonitor.init(this)
        WordCheckCoordinator.init(this)
        // Có Wi-Fi: tải sẵn gói dịch Anh-Việt để Tự điền vẫn dịch được khi offline
        if (NetworkMonitor.isUnmetered) MainScope().launch { OfflineTranslator.prepare() }
        // Áp dụng chế độ Sáng / Tối đã lưu trước khi mở màn hình đầu tiên
        ThemeManager.applySavedTheme(this)
        // Kênh thông báo nhắc học + hẹn lại lịch nhắc nếu đang bật
        ReminderNotifier.createChannel(this)
        ReminderScheduler.ensureScheduled(this)
        // Đã đăng nhập: đồng bộ khi mở app + định kỳ 15 phút (không có mạng thì WorkManager tự chờ)
        if (UserSession.isLoggedIn) {
            SyncScheduler.schedulePeriodic(this)
            SyncScheduler.requestSync(this)
        }
    }
}

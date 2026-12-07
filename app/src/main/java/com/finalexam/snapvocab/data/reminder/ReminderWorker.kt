package com.finalexam.snapvocab.data.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkerParameters

/** Chạy đúng giờ nhắc: gửi thông báo (nếu hôm nay chưa ôn) rồi hẹn lần nhắc ngày mai */
class ReminderWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        if (!ReminderSettings.isEnabled(context)) return Result.success()
        runCatching { ReminderNotifier.showDaily(context) }
        // Nối lịch ngày mai vào sau lần chạy này (REPLACE sẽ huỷ chính worker đang chạy)
        ReminderScheduler.scheduleNext(context, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }
}

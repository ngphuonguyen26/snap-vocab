package com.finalexam.snapvocab.data.reminder

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Hẹn giờ nhắc học bằng WorkManager: mỗi lần chỉ hẹn MỘT lần nhắc tiếp theo, đúng giờ đã chọn.
 * Worker chạy xong sẽ tự hẹn tiếp ngày hôm sau, nên giờ nhắc không bị lệch dần như PeriodicWork.
 * WorkManager tự hẹn lại sau khi khởi động lại máy.
 */
object ReminderScheduler {

    private const val WORK_NAME = "study_reminder"

    /** Hẹn lần nhắc tiếp theo (thay lịch cũ, dùng khi bật nhắc hoặc đổi giờ) */
    fun scheduleNext(context: Context, policy: ExistingWorkPolicy = ExistingWorkPolicy.REPLACE) {
        val app = context.applicationContext
        val delay = millisUntil(ReminderSettings.hour(app), ReminderSettings.minute(app))
        val request = OneTimeWorkRequestBuilder<ReminderWorker>()
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .addTag(WORK_NAME)
            .build()
        WorkManager.getInstance(app).enqueueUniqueWork(WORK_NAME, policy, request)
    }

    /** Mở app: đang bật mà chưa có lịch thì hẹn lại (đã có thì giữ nguyên) */
    fun ensureScheduled(context: Context) {
        if (ReminderSettings.isEnabled(context)) scheduleNext(context, ExistingWorkPolicy.KEEP)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context.applicationContext).cancelUniqueWork(WORK_NAME)
    }

    /** Số mili giây từ bây giờ tới lần hour:minute gần nhất (qua giờ rồi thì sang ngày mai) */
    fun millisUntil(hour: Int, minute: Int, now: Calendar = Calendar.getInstance()): Long {
        val target = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis - now.timeInMillis
    }
}

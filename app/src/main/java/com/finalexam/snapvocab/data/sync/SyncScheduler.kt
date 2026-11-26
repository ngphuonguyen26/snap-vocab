package com.finalexam.snapvocab.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit

/** Xếp lịch SyncWorker: chỉ chạy khi có mạng và đã đăng nhập Firebase */
object SyncScheduler {

    private const val ONE_TIME = "snapvocab_sync"
    private const val PERIODIC = "snapvocab_sync_periodic"

    private val network = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** Sau mỗi thao tác ghi, khi mở app, sau khi đăng nhập. Không có mạng thì WorkManager tự chờ */
    fun requestSync(context: Context) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        val request = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(network)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(ONE_TIME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Đồng bộ định kỳ 15 phút (mức tối thiểu WorkManager cho phép) */
    fun schedulePeriodic(context: Context) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(network)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancelAll(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(ONE_TIME)
        wm.cancelUniqueWork(PERIODIC)
    }
}

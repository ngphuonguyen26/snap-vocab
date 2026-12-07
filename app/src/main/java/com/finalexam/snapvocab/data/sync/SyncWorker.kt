package com.finalexam.snapvocab.data.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth

/**
 * Đồng bộ Room <-> Firestore chạy nền (WorkManager) cho tài khoản đang đăng nhập.
 * Phần đẩy lên / kéo về nằm trong SyncEngine; lỗi mạng thì WorkManager tự thử lại.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        return try {
            SyncEngine(applicationContext).sync(uid)
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Đồng bộ lỗi, sẽ thử lại sau", e)
            if (runAttemptCount >= MAX_ATTEMPTS) Result.failure() else Result.retry()
        }
    }

    companion object {
        private const val TAG = "SyncWorker"
        private const val MAX_ATTEMPTS = 8
        /** Kết quả ôn tập của bộ thẻ không còn tồn tại */
        const val DELETED_DECK = -1
    }
}

package com.finalexam.snapvocab.data.reminder

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.finalexam.snapvocab.R
import com.finalexam.snapvocab.data.local.DatabaseProvider
import com.finalexam.snapvocab.ui.auth.UserSession
import com.finalexam.snapvocab.ui.common.Nav
import com.finalexam.snapvocab.ui.common.Tab
import com.finalexam.snapvocab.ui.home.HomeActivity
import java.util.Calendar

/** Tạo kênh và gửi thông báo nhắc học (bấm vào thì mở thẳng tab Ôn tập) */
object ReminderNotifier {

    const val CHANNEL_ID = "study_reminder"
    private const val NOTIFICATION_ID = 2001

    /** Android 8 trở lên cần kênh thông báo; người dùng có thể tắt riêng kênh này trong Cài đặt */
    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val channel = NotificationChannel(CHANNEL_ID, "Nhắc học hằng ngày", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Nhắc bạn ôn từ vựng mỗi ngày vào giờ đã chọn"
        }
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
    }

    /** Android 13 trở lên phải được cấp quyền POST_NOTIFICATIONS; máy cũ thì chỉ cần không bị tắt */
    fun hasPermission(context: Context) =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun canNotify(context: Context) =
        hasPermission(context) && NotificationManagerCompat.from(context).areNotificationsEnabled()

    /**
     * Nội dung theo dữ liệu của người dùng hiện tại. Hôm nay đã làm quiz thì không làm phiền
     * (trừ khi force = true, dùng cho nút "Gửi thử").
     */
    suspend fun showDaily(context: Context, force: Boolean = false) {
        if (!UserSession.hasSession) return
        val db = DatabaseProvider.getDatabase(context)
        val owner = UserSession.ownerId
        val studiedToday = db.quizResultDao().countSince(owner, startOfToday()) > 0
        if (studiedToday && !force) return

        val words = db.wordDao().countOnce(owner)
        val (title, text) = if (words == 0) {
            "Học từ mới hôm nay nhé!" to
                "Chụp một đồ vật quanh bạn, SnapVocab sẽ cho bạn từ tiếng Anh của nó."
        } else {
            "Đến giờ ôn từ rồi!" to
                "Bạn đang có $words từ trong sổ. Làm một bài quiz 5 phút để nhớ lâu hơn nhé."
        }
        show(context, title, text)
    }

    @SuppressLint("MissingPermission")
    private fun show(context: Context, title: String, text: String) {
        if (!canNotify(context)) return
        val intent = Intent(context, HomeActivity::class.java)
            .putExtra(Nav.EXTRA_TAB, Tab.REVIEW.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        val pending = PendingIntent.getActivity(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val density = context.resources.displayMetrics.density
        val size = (64 * density).toInt()
        val mascot = ContextCompat.getDrawable(context, R.drawable.mascot_owl)?.toBitmap(size, size)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_reminder)
            .setLargeIcon(mascot)
            .setColor(ContextCompat.getColor(context, R.color.sv_primary))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // Quyền bị thu hồi giữa chừng: bỏ qua
        }
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

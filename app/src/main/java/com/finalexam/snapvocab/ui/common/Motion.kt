package com.finalexam.snapvocab.ui.common

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.core.animation.doOnEnd
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

/**
 * Các hiệu ứng chuyển động dùng chung, viết ngắn để màn hình gọi một dòng là xong.
 * Thời lượng ngắn (dưới nửa giây) để app sinh động mà không làm chậm thao tác.
 * Máy tắt hiệu ứng (Tuỳ chọn nhà phát triển / Trợ năng) thì Android tự bỏ qua animation.
 */
object Motion {

    private fun View.dp(value: Float) = value * resources.displayMetrics.density

    /** Phóng to từ nhỏ, bật nhẹ quá đà rồi về đúng cỡ (pop-up, huy hiệu, dấu tích) */
    fun popIn(view: View, delay: Long = 0) {
        view.animate().cancel()
        view.scaleX = 0.6f
        view.scaleY = 0.6f
        view.alpha = 0f
        view.animate().scaleX(1f).scaleY(1f).alpha(1f)
            .setStartDelay(delay).setDuration(320)
            .setInterpolator(OvershootInterpolator(2f))
            .start()
    }

    /** Nảy nhẹ một nhịp (đáp án đúng) */
    fun pulse(view: View) {
        view.animate().cancel()
        view.animate().scaleX(1.05f).scaleY(1.05f).setStartDelay(0).setDuration(120)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(200)
                    .setInterpolator(OvershootInterpolator()).start()
            }
            .start()
    }

    /** Lắc ngang (đáp án sai, nhập thiếu) */
    fun shake(view: View) {
        val d = view.dp(1f)
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -10 * d, 10 * d, -7 * d, 7 * d, -3 * d, 0f)
            .setDuration(380)
            .start()
    }

    /** Rung cả màn hình (ngang lẫn dọc) như bị va đập: dùng khi trả lời sai hoặc hết giờ */
    fun screenShake(view: View) {
        val d = view.dp(1f)
        val x = PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0f, -16 * d, 14 * d, -11 * d, 8 * d, -5 * d, 2 * d, 0f)
        val y = PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, 7 * d, -6 * d, 5 * d, -3 * d, 2 * d, 0f, 0f)
        ObjectAnimator.ofPropertyValuesHolder(view, x, y).apply {
            duration = 420
            start()
        }
    }

    /** Rung máy thật một nhịp ngắn (mạnh hơn rung phản hồi khi chạm) */
    fun buzz(context: Context, millis: Long = 110) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return
        if (!vibrator.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(millis, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(millis)
            }
        }
    }

    /** Linh vật nhảy lên một cái */
    fun hop(view: View, delay: Long = 0) {
        val d = view.dp(1f)
        ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f, -14 * d, 0f, -5 * d, 0f).apply {
            duration = 620
            startDelay = delay
            interpolator = DecelerateInterpolator()
            start()
        }
    }

    /** Trượt lên từ dưới và hiện dần (thanh phản hồi, khung kết quả) */
    fun slideUp(view: View, distanceDp: Float = 24f, duration: Long = 260) {
        view.animate().cancel()
        view.translationY = view.dp(distanceDp)
        view.alpha = 0f
        view.animate().translationY(0f).alpha(1f).setStartDelay(0).setDuration(duration)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /** Câu hỏi mới trượt vào từ bên phải */
    fun slideInFromRight(view: View) {
        view.animate().cancel()
        view.translationX = view.dp(40f)
        view.alpha = 0f
        view.animate().translationX(0f).alpha(1f).setStartDelay(0).setDuration(260)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /** Nháy trắng như màn trập máy ảnh */
    fun flash(view: View) {
        view.animate().cancel()
        view.alpha = 0.85f
        view.visibility = View.VISIBLE
        view.animate().alpha(0f).setStartDelay(0).setDuration(260)
            .withEndAction { view.visibility = View.GONE }
            .start()
    }

    /** Nhấp nhô lên xuống liên tục (linh vật khi đang chờ). Nhớ cancel() khi xong */
    fun bob(view: View): Animator {
        val d = view.dp(1f)
        return ObjectAnimator.ofFloat(view, View.TRANSLATION_Y, 0f, -6 * d, 0f).apply {
            duration = 900
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    /** Khung quét "thở": to nhỏ rất nhẹ. Nhớ cancel() khi xong */
    fun breathe(view: View): Animator =
        ObjectAnimator.ofPropertyValuesHolder(
            view,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.04f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.04f)
        ).apply {
            duration = 1100
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

    /** Quay tròn liên tục (vòng xoáy trên đầu Cú buồn). Nhớ cancel() khi xong */
    fun spin(view: View): Animator =
        ObjectAnimator.ofFloat(view, View.ROTATION, 0f, 360f).apply {
            duration = 1400
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            start()
        }

    /** Vạch quét chạy từ trên xuống dưới khung rồi quay lại. Nhớ cancel() khi xong */
    fun sweep(line: View, travel: Float): Animator =
        ObjectAnimator.ofFloat(line, View.TRANSLATION_Y, 0f, travel).apply {
            duration = 1300
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }

    /** Số chạy từ 0 lên giá trị cuối (điểm phần trăm) */
    fun countUp(text: TextView, to: Int, suffix: String = "", duration: Long = 700) {
        ValueAnimator.ofInt(0, to).apply {
            this.duration = duration
            interpolator = DecelerateInterpolator()
            addUpdateListener { text.text = "${it.animatedValue}$suffix" }
            start()
        }
    }

    /** Rung nhẹ: đúng thì "xác nhận", sai thì "từ chối" */
    fun haptic(view: View, success: Boolean) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (success) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
        } else {
            if (success) HapticFeedbackConstants.KEYBOARD_TAP else HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(type)
    }

    /** Chạy hiệu ứng "rơi vào" của danh sách một lần, khi danh sách có dữ liệu lần đầu */
    fun animateListOnce(list: RecyclerView, hasItems: Boolean) {
        if (!hasItems || list.getTag(TAG_LIST_ANIMATED) == true) return
        list.setTag(TAG_LIST_ANIMATED, true)
        list.scheduleLayoutAnimation()
    }

    /** Chuyển dần các view sang tone xám (hết giờ) hoặc trả lại màu. duration = 0: đổi ngay */
    fun setGrey(views: List<View>, grey: Boolean, duration: Long = 450) {
        val from = if (grey) 1f else 0f
        val to = if (grey) 0f else 1f
        ValueAnimator.ofFloat(from, to).apply {
            this.duration = duration
            addUpdateListener { anim ->
                val matrix = ColorMatrix().apply { setSaturation(anim.animatedValue as Float) }
                val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
                views.forEach { it.setLayerType(View.LAYER_TYPE_HARDWARE, paint) }
            }
            doOnEnd { if (!grey) views.forEach { it.setLayerType(View.LAYER_TYPE_NONE, null) } }
            start()
        }
        views.forEach { it.animate().alpha(if (grey) 0.75f else 1f).setStartDelay(0).setDuration(duration).start() }
    }

    /** Dừng một animation lặp nếu đang chạy */
    fun stop(animator: Animator?) {
        animator?.cancel()
    }

    private val TAG_LIST_ANIMATED = com.finalexam.snapvocab.R.id.tag_list_animated
}

package com.finalexam.snapvocab.ui.common

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd

/**
 * "Sọc buồn" kiểu hoạt hình: các đường dọc màu tím than rủ xuống từ trên đầu nhân vật,
 * hiện dần rồi nhấp nháy chậm. Dùng ở màn kết quả khi làm bài chưa tốt.
 */
class GloomView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    /** Vị trí ngang và độ dài (tính theo tỉ lệ khung) của từng sọc */
    private val xs = floatArrayOf(0.08f, 0.19f, 0.30f, 0.41f, 0.5f, 0.59f, 0.70f, 0.81f, 0.92f)
    private val lengths = floatArrayOf(0.45f, 0.7f, 0.55f, 0.85f, 0.65f, 0.85f, 0.55f, 0.7f, 0.45f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3.2f * density
    }
    private val shadePaint = Paint()
    private var progress = 0f
    private var pulse = 1f
    private var grow: Animator? = null
    private var breathe: Animator? = null

    init {
        isClickable = false
        isFocusable = false
    }

    fun show() {
        hide()
        visibility = VISIBLE
        grow = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 700
            startDelay = 250
            interpolator = DecelerateInterpolator()
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
            doOnEnd {
                breathe = ValueAnimator.ofFloat(1f, 0.55f).apply {
                    duration = 1300
                    repeatCount = ValueAnimator.INFINITE
                    repeatMode = ValueAnimator.REVERSE
                    interpolator = AccelerateDecelerateInterpolator()
                    addUpdateListener { pulse = it.animatedValue as Float; invalidate() }
                    start()
                }
            }
            start()
        }
    }

    fun hide() {
        grow?.cancel()
        breathe?.cancel()
        grow = null
        breathe = null
        progress = 0f
        pulse = 1f
        visibility = GONE
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (progress == 0f) return
        val alpha = (pulse * progress * 255).toInt().coerceIn(0, 255)
        // Bóng tối mờ phủ phía trên
        shadePaint.shader = LinearGradient(0f, 0f, 0f, height * 0.6f, 0x554B3F99, 0x004B3F99, Shader.TileMode.CLAMP)
        shadePaint.alpha = alpha
        canvas.drawRect(0f, 0f, width.toFloat(), height * 0.6f, shadePaint)
        // Các sọc rủ xuống, nhạt dần ở đuôi
        for (i in xs.indices) {
            val x = width * xs[i]
            val end = height * lengths[i] * progress
            paint.shader = LinearGradient(x, 0f, x, end, 0xFF5B52B8.toInt(), 0x005B52B8, Shader.TileMode.CLAMP)
            paint.alpha = alpha
            canvas.drawLine(x, 2 * density, x, end, paint)
        }
    }

    override fun onDetachedFromWindow() {
        hide()
        super.onDetachedFromWindow()
    }
}

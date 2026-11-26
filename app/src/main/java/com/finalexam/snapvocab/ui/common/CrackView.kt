package com.finalexam.snapvocab.ui.common

import android.animation.AnimatorSet
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.util.AttributeSet
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hiệu ứng nứt kính khi trả lời sai hoặc hết giờ: vết nứt lan nhanh ra từ điểm va chạm,
 * giữ khoảng 1 giây rồi mờ dần để không che nội dung. Vẽ bằng Canvas, không cần ảnh.
 */
class CrackView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val cracks = mutableListOf<List<PointF>>()
    private var impact = PointF()
    private var progress = 0f
    private var fade = 1f
    private var animator: AnimatorSet? = null
    private val path = Path()

    /** Nét tối bên dưới cho có chiều sâu (thấy rõ cả trên nền sáng) */
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 3.2f * density
        color = 0x66000000
    }

    /** Nét sáng như cạnh kính vỡ */
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 1.5f * density
        color = 0xF2FFFFFF.toInt()
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }

    init {
        isClickable = false
        isFocusable = false
    }

    /** Nứt tại điểm (x, y) tính theo toạ độ của view này */
    fun crack(x: Float, y: Float) {
        if (width == 0 || height == 0) {
            post { crack(x, y) }
            return
        }
        animator?.cancel() // huỷ vết cũ trước khi vẽ vết mới
        build(x, y)
        progress = 0f
        fade = 1f
        val grow = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260
            interpolator = DecelerateInterpolator()
            addUpdateListener { progress = it.animatedValue as Float; invalidate() }
        }
        val fadeOut = ValueAnimator.ofFloat(1f, 0f).apply {
            startDelay = 900
            duration = 450
            addUpdateListener { fade = it.animatedValue as Float; invalidate() }
        }
        animator = AnimatorSet().apply {
            playSequentially(grow, fadeOut)
            doOnEnd {
                cracks.clear()
                invalidate()
            }
            start()
        }
    }

    private fun build(x: Float, y: Float) {
        cracks.clear()
        impact = PointF(x, y)
        val maxLen = hypot(width.toFloat(), height.toFloat()) * 0.55f
        val rays = Random.nextInt(7, 10)
        repeat(rays) { i ->
            val angle = (2 * PI * i / rays).toFloat() + Random.nextFloat() * 0.5f - 0.25f
            cracks += line(x, y, angle, maxLen * (0.4f + Random.nextFloat() * 0.6f), allowBranch = true)
        }
        // Hai vòng nứt nhỏ quanh chỗ va chạm
        for (radius in listOf(16f, 36f)) {
            val ring = mutableListOf<PointF>()
            val points = 11
            for (k in 0..points) {
                val a = (2 * PI * k / points).toFloat()
                val r = radius * density * (0.8f + Random.nextFloat() * 0.4f)
                ring += PointF(x + cos(a) * r, y + sin(a) * r)
            }
            cracks += ring
        }
    }

    /** Một đường nứt gấp khúc, thỉnh thoảng rẽ nhánh */
    private fun line(x: Float, y: Float, startAngle: Float, length: Float, allowBranch: Boolean): List<PointF> {
        val points = mutableListOf(PointF(x, y))
        var angle = startAngle
        var cx = x
        var cy = y
        var walked = 0f
        while (walked < length) {
            val segment = (14 + Random.nextFloat() * 26) * density
            angle += (Random.nextFloat() - 0.5f) * 0.5f
            cx += cos(angle) * segment
            cy += sin(angle) * segment
            walked += segment
            points += PointF(cx, cy)
            if (allowBranch && points.size > 2 && Random.nextFloat() < 0.2f) {
                val side = if (Random.nextBoolean()) 1 else -1
                cracks += line(cx, cy, angle + side * (0.5f + Random.nextFloat() * 0.5f), length * 0.25f, allowBranch = false)
            }
        }
        return points
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (cracks.isEmpty()) return
        shadowPaint.alpha = (0x66 * fade).toInt()
        linePaint.alpha = (0xF2 * fade).toInt()
        cracks.forEach { points ->
            path.reset()
            val segments = points.size - 1
            val drawn = segments * progress
            val full = drawn.toInt()
            path.moveTo(points[0].x, points[0].y)
            for (k in 1..full.coerceAtMost(segments)) path.lineTo(points[k].x, points[k].y)
            if (full < segments) {
                val t = drawn - full
                val a = points[full]
                val b = points[full + 1]
                path.lineTo(a.x + (b.x - a.x) * t, a.y + (b.y - a.y) * t)
            }
            canvas.save()
            canvas.translate(density, density)
            canvas.drawPath(path, shadowPaint)
            canvas.restore()
            canvas.drawPath(path, linePaint)
        }
        // Chấm sáng ở chỗ va chạm, tắt dần khi vết nứt lan xong
        dotPaint.alpha = (255 * (1 - progress) * fade).toInt()
        canvas.drawCircle(impact.x, impact.y, 7 * density, dotPaint)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}

package com.finalexam.snapvocab.ui.common

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Build
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/**
 * Hiệu ứng ăn mừng vẽ bằng Canvas, không cần thư viện:
 * - burst(): pháo giấy bắn lên rồi rơi xuống
 * - fireworks(): pháo hoa nổ thành nhiều chùm (kết quả quiz tốt)
 */
class ConfettiView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private class Piece(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        var rotation: Float, val spin: Float,
        val w: Float, val h: Float,
        val color: Int
    )

    private class Spark(
        var x: Float, var y: Float,
        var vx: Float, var vy: Float,
        val color: Int,
        var life: Float, val maxLife: Float
    )

    /** Gọi mỗi khi một chùm pháo hoa nổ (để phát tiếng nổ) */
    var onBurst: (() -> Unit)? = null

    private val pieces = mutableListOf<Piece>()
    private val sparks = mutableListOf<Spark>()
    /** Chớp sáng lúc mỗi chùm nổ: x, y, tuổi (giây) */
    private val flashes = mutableListOf<FloatArray>()
    private val sparkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val fireworkColors = intArrayOf(
        0xFFF4B740.toInt(), 0xFF5FD4C3.toInt(), 0xFFF2785A.toInt(),
        0xFF6CB8EE.toInt(), 0xFFF28BB5.toInt()
    )
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var animator: ValueAnimator? = null
    private var lastFrame = 0L
    private var fade = 1f

    private val colors = intArrayOf(
        0xFF087F73.toInt(), 0xFFF4B740.toInt(), 0xFF5CC08E.toInt(),
        0xFFF2A65A.toInt(), 0xFF6CB8EE.toInt()
    )

    init {
        isClickable = false
        isFocusable = false
    }

    fun burst(count: Int = 60) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) return
        if (width == 0 || height == 0) {
            post { burst(count) }
            return
        }
        val d = resources.displayMetrics.density
        pieces.clear()
        repeat(count) {
            pieces += Piece(
                x = width * (0.5f + Random.nextFloat() * 0.3f - 0.15f),
                y = height * 0.22f,
                vx = (Random.nextFloat() * 2 - 1) * 320 * d,
                vy = -(0.35f + Random.nextFloat() * 0.65f) * 720 * d,
                rotation = Random.nextFloat() * 360,
                spin = (Random.nextFloat() * 2 - 1) * 420,
                w = (6 + Random.nextFloat() * 5) * d,
                h = (3 + Random.nextFloat() * 3) * d,
                color = colors[Random.nextInt(colors.size)]
            )
        }
        animator?.cancel()
        lastFrame = System.nanoTime()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2200
            addUpdateListener {
                step(d)
                fade = if (it.animatedFraction < 0.7f) 1f else (1f - it.animatedFraction) / 0.3f
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    pieces.clear()
                    invalidate()
                }
            })
            start()
        }
    }

    /** Pháo hoa: các chùm nổ lần lượt ở nửa trên màn hình trong khoảng 2,5 giây */
    fun fireworks(bursts: Int = 6) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ValueAnimator.areAnimatorsEnabled()) return
        if (width == 0 || height == 0) {
            post { fireworks(bursts) }
            return
        }
        val d = resources.displayMetrics.density
        animator?.cancel()
        pieces.clear()
        sparks.clear()
        flashes.clear()
        val schedule = List(bursts) { it * 360L + Random.nextLong(0, 140) }
        var spawned = 0
        lastFrame = System.nanoTime()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = schedule.last() + 1500
            addUpdateListener {
                while (spawned < schedule.size && it.currentPlayTime >= schedule[spawned]) {
                    burstAt(width * (0.18f + Random.nextFloat() * 0.64f), height * (0.1f + Random.nextFloat() * 0.3f), d)
                    spawned++
                }
                stepSparks(d)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    sparks.clear()
                    flashes.clear()
                    invalidate()
                }
            })
            start()
        }
    }

    private fun burstAt(x: Float, y: Float, d: Float) {
        val color = fireworkColors[Random.nextInt(fireworkColors.size)]
        val count = 48
        repeat(count) { k ->
            val angle = (2 * Math.PI * k / count).toFloat() + Random.nextFloat() * 0.12f
            val speed = (150 + Random.nextFloat() * 170) * d
            sparks += Spark(
                x, y,
                kotlin.math.cos(angle) * speed, kotlin.math.sin(angle) * speed,
                if (k % 6 == 0) 0xFFFFFFFF.toInt() else color,
                0f, 0.9f + Random.nextFloat() * 0.5f
            )
        }
        flashes += floatArrayOf(x, y, 0f)
        onBurst?.invoke()
    }

    private fun stepSparks(d: Float) {
        val now = System.nanoTime()
        val dt = ((now - lastFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrame = now
        val gravity = 260 * d
        sparks.forEach { s ->
            s.vx *= 0.97f
            s.vy = s.vy * 0.97f + gravity * dt
            s.x += s.vx * dt
            s.y += s.vy * dt
            s.life += dt
        }
        sparks.removeAll { it.life >= it.maxLife }
        flashes.forEach { it[2] += dt }
        flashes.removeAll { it[2] > 0.25f }
    }

    private fun step(d: Float) {
        val now = System.nanoTime()
        val dt = ((now - lastFrame) / 1_000_000_000f).coerceIn(0f, 0.05f)
        lastFrame = now
        val gravity = 1400 * d
        pieces.forEach { p ->
            p.vx *= 0.99f
            p.vy += gravity * dt
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.rotation += p.spin * dt
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        drawFireworks(canvas)
        if (pieces.isEmpty()) return
        pieces.forEach { p ->
            paint.color = p.color
            paint.alpha = (255 * fade).toInt()
            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(p.rotation)
            canvas.drawRect(-p.w / 2, -p.h / 2, p.w / 2, p.h / 2, paint)
            canvas.restore()
        }
    }

    private fun drawFireworks(canvas: Canvas) {
        if (sparks.isEmpty() && flashes.isEmpty()) return
        val d = resources.displayMetrics.density
        flashes.forEach { f ->
            sparkPaint.color = 0xFFFFFFFF.toInt()
            sparkPaint.alpha = ((1 - f[2] / 0.25f) * 150).toInt().coerceIn(0, 255)
            canvas.drawCircle(f[0], f[1], (6 + f[2] * 70) * d, sparkPaint)
        }
        sparkPaint.strokeWidth = 2.4f * d
        sparks.forEach { s ->
            sparkPaint.color = s.color
            sparkPaint.alpha = ((1 - s.life / s.maxLife) * 255).toInt().coerceIn(0, 255)
            // Vệt sáng ngắn theo hướng bay
            canvas.drawLine(s.x - s.vx * 0.045f, s.y - s.vy * 0.045f, s.x, s.y, sparkPaint)
        }
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}

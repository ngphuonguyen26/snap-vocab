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
 * Pháo giấy nhỏ bắn lên rồi rơi xuống, dùng khi làm quiz được từ 80% trở lên.
 * Vẽ thẳng bằng Canvas (khoảng 60 mảnh, 2 giây) nên không cần thêm thư viện.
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

    private val pieces = mutableListOf<Piece>()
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

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}

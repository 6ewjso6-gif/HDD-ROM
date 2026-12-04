package com.android.systemui.statusbar.hdd

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * HDD 加载动画 —— 用**游戏原版齿轮**
 *
 * 素材：
 *   hdd_wheel.png        323×319  齿轮
 *   hdd_wheel_wave.png   701×701  齿轮波纹
 *
 * 这是绝区零游戏里真实的加载动画素材。
 * 齿轮旋转 + 波纹扩散 = ZZZ 的加载效果。
 */
class HddWheelLoading(context: Context) : View(context) {

    private var wheel: Bitmap? = null
    private var wave: Bitmap? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var phase = 0f
    private var animating = false

    init { load() }

    private fun load() {
        wheel = loadBmp("hdd_wheel")
        wave  = loadBmp("hdd_wheel_wave")
    }
    private fun loadBmp(name: String): Bitmap? = try {
        val id = resources.getIdentifier(name, "drawable", context.packageName)
        if (id != 0) BitmapFactory.decodeResource(resources, id) else null
    } catch (e: Exception) { null }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val cx = w / 2f; val cy = h / 2f
        val size = minOf(w, h) * 0.8f

        // 波纹（缓慢扩散 + 淡出）
        wave?.let {
            val waveScale = 0.7f + 0.5f * phase
            val ws = size * waveScale
            paint.alpha = ((1f - phase) * 120).toInt()
            canvas.drawBitmap(it, null, RectF(cx - ws/2, cy - ws/2, cx + ws/2, cy + ws/2), paint)
            paint.alpha = 255
        }

        // 齿轮（旋转）
        wheel?.let {
            canvas.save()
            canvas.rotate(phase * 360f, cx, cy)
            canvas.drawBitmap(it, null, RectF(cx - size/2, cy - size/2, cx + size/2, cy + size/2), paint)
            canvas.restore()
        }
    }

    fun startAnimating() {
        if (animating) return
        animating = true
        postOnAnimation(runnable)
    }
    fun stopAnimating() { animating = false; removeCallbacks(runnable) }

    private val runnable = object : Runnable {
        override fun run() {
            if (!animating) return
            phase = (phase + 0.008f) % 1f
            invalidate()
            postOnAnimation(this)
        }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); startAnimating() }
    override fun onDetachedFromWindow() { stopAnimating(); super.onDetachedFromWindow() }
}

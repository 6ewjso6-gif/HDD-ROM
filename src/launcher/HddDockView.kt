package com.android.launcher3.hdd

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View

/**
 * HDD 风格 Dock 底板
 *
 * 设计：
 *   · 通栏横幅（左右延伸到屏幕边缘）
 *   · 四角内凹（倒梯形感）
 *   · 顶部能量线（激活时）
 *   · 玻璃质感（半透明黑）
 */
class HddDockView(context: Context) : View(context) {

    companion object {
        const val BG = "#1A0A0F14"      // 黑玻璃 10%
        const val BG_OPAQUE = "#E60A0F14" // 黑玻璃 90%
        const val LINE = "#1A1A1A"
        const val CYAN = "#008BFF"
    }

    /** 是否悬浮（不贴边）*/
    var floating: Boolean = false
        set(v) { field = v; invalidate() }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val d = resources.displayMetrics.density

        val inset = if (floating) 16f * d else 0f

        // ==== Dock 形状：通栏 + 四角内凹 ====
        val notch = 24f * d
        path.reset()
        path.moveTo(inset, 0f)
        path.lineTo(w - inset, 0f)
        path.lineTo(w - inset, h - notch)
        path.quadTo(w - inset, h, w - inset - notch, h)
        path.lineTo(inset + notch, h)
        path.quadTo(inset, h, inset, h - notch)
        path.close()

        // 背景（毛玻璃感 → 半透明黑）
        bgPaint.color = Color.parseColor(if (floating) BG else BG_OPAQUE)
        canvas.drawPath(path, bgPaint)

        // 描边
        linePaint.strokeWidth = 1.5f * d
        linePaint.color = Color.parseColor(LINE)
        canvas.drawPath(path, linePaint)

        // ==== 顶部能量线 ====
        linePaint.color = Color.parseColor(CYAN)
        linePaint.alpha = 100
        linePaint.strokeWidth = 1f * d
        canvas.drawLine(inset + notch, 1f, w - inset - notch, 1f, linePaint)
    }
}

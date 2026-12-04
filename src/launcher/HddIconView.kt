package com.android.launcher3.hdd

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View
import com.hdd.style.HddZzzStyle

/**
 * HDD 风格桌面图标
 *
 * 设计（HDD 设计文档「刚柔并济」）：
 *   · 硬边：外轮廓斜切（右上 8%），不做全圆角
 *   · 柔contact：内层圆角 16dp
 *   · 四角战术小三角（HDD 标记）
 *   · 激活态：底部能量线
 *
 * 图标包暂用原生（用户要求），这里只做【底板】，
 * 原生图标叠在上面。
 */
class HddIconView(context: Context) : View(context) {

    companion object {
        const val BG = "#000000"
        const val LINE = "#1A1A1A"
        const val CYAN = "#008BFF"
    }

    /** 图标 Drawable（原生图标，从包名加载）*/
    var iconDrawable: Drawable? = null
        set(v) { field = v; invalidate() }

    /** 是否被选中/激活 */
    var active: Boolean = false
        set(v) { field = v; invalidate() }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()
    private val rect = RectF()
    private var phase = 0f

    init {
        bgPaint.color = Color.parseColor(BG)
        linePaint.color = Color.parseColor(LINE)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val d = resources.displayMetrics.density

        val cut = w * 0.08f        // 右上斜切 8%
        val radius = 16f * d       // 内层圆角

        // ==== 底板形状：圆角 + 右上斜切 ====
        path.reset()
        path.moveTo(radius, 0f)
        path.lineTo(w - cut, 0f)
        path.lineTo(w, cut)
        path.lineTo(w, h - radius)
        path.arcTo(RectF(w - 2 * radius, h - 2 * radius, w, h), 0f, 90f, false)
        path.lineTo(radius, h)
        path.arcTo(RectF(0f, h - 2 * radius, 2 * radius, h), 90f, 90f, false)
        path.lineTo(0f, radius)
        path.arcTo(RectF(0f, 0f, 2 * radius, 2 * radius), 180f, 90f, false)
        path.close()

        // 背景
        bgPaint.color = Color.parseColor(BG)
        canvas.drawPath(path, bgPaint)

        // zzzui 棋盘格叠层
        val chessPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = HddZzzStyle.chessboardShader()
        }
        canvas.drawPath(path, chessPaint)

        // zzzui 三层边框
        HddZzzStyle.drawButtonBorder(canvas, RectF(0f, 0f, w, h),
            if (active) HddZzzStyle.ZZZ_BLUE else HddZzzStyle.LINE, radius, d)

        // ==== 原生图标（居中，占 62%）====
        iconDrawable?.let { icon ->
            val size = (w * 0.62f).toInt()
            val left = ((w - size) / 2).toInt()
            val top = ((h - size) / 2).toInt()
            icon.setBounds(left, top, left + size, top + size)
            icon.draw(canvas)
        }

        // ==== 四角战术标记 ====
        if (active) {
            linePaint.color = Color.parseColor(CYAN)
            linePaint.alpha = 220
            val t = 6f * d
            val m = 5f * d
            canvas.drawLine(m, m, m + t, m, linePaint)
            canvas.drawLine(m, m, m, m + t, linePaint)
            canvas.drawLine(w - m - t, h - m, w - m, h - m, linePaint)
            canvas.drawLine(w - m, h - m - t, w - m, h - m, linePaint)
        }

        // ==== 激活时底部能量线 ====
        if (active) {
            linePaint.color = Color.parseColor(CYAN)
            linePaint.alpha = (140 + 80 * kotlin.math.sin(phase * 2f * Math.PI.toFloat())).toInt()
            linePaint.strokeWidth = 2f * d
            canvas.drawLine(w * 0.2f, h - 3f * d, w * 0.8f, h - 3f * d, linePaint)
        }
    }

    private val runnable = object : Runnable {
        override fun run() {
            phase = (phase + 0.01f) % 1f
            if (active) invalidate()
            postOnAnimation(this)
        }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); postOnAnimation(runnable) }
    override fun onDetachedFromWindow() { removeCallbacks(runnable); super.onDetachedFromWindow() }
}

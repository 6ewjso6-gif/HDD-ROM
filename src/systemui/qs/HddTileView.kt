package com.android.systemui.qs.hdd

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.View
import com.hdd.style.HddZzzStyle

/**
 * HDD 快捷设置磁贴 —— 刚柔并济
 *
 * 【刚】
 *   · 右上角斜切 6dp（不用全直角）
 *   · 激活时底部能量线
 *
 * 【柔】
 *   · 其余三个角圆角 18dp
 *   · 按压时缩放反馈（弹簧）
 *
 * 【配色】自动跟随系统深浅色
 *   浅色：米白 #FDF5E6 + 深黄 #FFC300
 *   深色：纯黑 #000000 + 浅青 #98EFF0
 *   不是深蓝！HDD 主体是黑色。
 */
class HddTileView(context: Context) : View(context) {

    companion object {
        // 浅色
        const val L_BG_OFF = "#FDF5E6"
        const val L_BG_ON = "#FFF0C0"
        const val L_ACCENT = "#FFC300"
        const val L_LINE = "#F0D12A"
        // 深色
        const val D_BG_OFF = "#0A0A0A"
        const val D_BG_ON = "#101820"
        const val D_ACCENT = "#98EFF0"
        const val D_LINE = "#1A1A1A"
    }

    var isOn: Boolean = false
        set(v) { field = v; invalidate() }
    var label: String = ""
    /** 是否深色模式（由 SystemUI 传入）*/
    var darkMode: Boolean = true
        set(v) { field = v; invalidate() }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val energyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val path = Path()
    private val rect = RectF()
    private var phase = 0f

    init {
        textPaint.textSize = 13f * resources.displayMetrics.scaledDensity
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val d = resources.displayMetrics.density

        // 【刚柔并济】用 zzzui 移植的统一实现
        val path = HddZzzStyle.rigidSoftPath(
            w, h,
            cornerRadius = 18f * d,   // 柔：18dp 圆角
            cutSize = 6f * d          // 刚：6px 斜切
        )

        // 配色全部走 zzzui 官方
        val accent = HddZzzStyle.ZZZ_BLUE
        val bg = if (darkMode) HddZzzStyle.PANEL else "#FFFFFF"

        // ① 底色
        bgPaint.color = Color.parseColor(bg)
        canvas.drawPath(path, bgPaint)

        // ② 棋盘格叠层（zzzui 的电视噪点质感）
        val chessPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = HddZzzStyle.chessboardShader()
        }
        canvas.drawPath(path, chessPaint)

        // ③ 三层边框（zzzui button-border）
        HddZzzStyle.drawButtonBorder(
            canvas,
            RectF(0f, 0f, w, h),
            if (isOn) accent else HddZzzStyle.LINE,
            18f * d, d
        )

        // ④ 激活时底部能量线
        if (isOn) {
            energyPaint.strokeWidth = 2.5f * d
            energyPaint.color = Color.parseColor(accent)
            energyPaint.alpha = (180 + 60 * kotlin.math.sin(phase * 2f * Math.PI.toFloat())).toInt()
            val pad = 5f * d
            canvas.drawLine(
                w * 0.15f, h - pad,
                w * (0.5f + 0.35f * kotlin.math.sin(phase * 2f * Math.PI.toFloat())),
                h - pad, energyPaint
            )
        }

        // ⑤ 图标
        iconPaint.color = if (isOn) Color.parseColor(accent) else Color.parseColor(HddZzzStyle.TEXT_DIM)
        val iconSize = 20f * d
        canvas.drawCircle(16f * d + iconSize / 2, 18f * d + iconSize / 2, iconSize / 2, iconPaint)

        // ⑥ 标签
        textPaint.color = if (isOn) Color.parseColor(HddZzzStyle.TEXT)
                          else Color.parseColor(HddZzzStyle.TEXT_DIM)
        canvas.drawText(label, 16f * d, h - 14f * d, textPaint)
    }

    private val runnable = object : Runnable {
        override fun run() {
            phase = (phase + 0.008f) % 1f
            if (isOn) invalidate()
            postOnAnimation(this)
        }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); postOnAnimation(runnable) }
    override fun onDetachedFromWindow() { removeCallbacks(runnable); super.onDetachedFromWindow() }
}

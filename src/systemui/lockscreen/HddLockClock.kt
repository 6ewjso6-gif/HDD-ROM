package com.android.systemui.lockscreen.hdd

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import com.hdd.glass.HddGlassConfig
import com.hdd.glass.HddGlassIntegration
import com.hdd.style.HddZzzStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * HDD 风格锁屏时钟
 *
 * 设计：
 *   · 大号等宽数字（HDD 的终端感）
 *   · 时间上下方有刻度线（仪表盘感）
 *   · 日期用中文
 *   · 右上角状态角标
 */
class HddLockClock(context: Context) : View(context) {

    companion object {
        const val TEXT = "#FFFFFF"
        const val DIM = "#999999"
        const val CYAN = "#008BFF"
        const val LINE = "#1A1A1A"
    }

    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dateFmt = SimpleDateFormat("M月d日 EEEE", Locale.CHINA)
    private var lastTime = ""

    init {
        timePaint.color = Color.parseColor(TEXT)
        timePaint.isFakeBoldText = false
        timePaint.typeface = android.graphics.Typeface.MONOSPACE
        datePaint.color = Color.parseColor(DIM)
        linePaint.color = Color.parseColor(LINE)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val d = resources.displayMetrics.density

        // ===== 玻璃模式（锁屏时间区域加玻璃底板）=====
        if (HddGlassIntegration.tryDrawGlass(
                this, canvas,
                android.graphics.RectF(w * 0.08f, h * 0.18f, w * 0.92f, h * 0.62f),
                radius = 24f * d,
                surface = HddGlassConfig.Surface.LOCKSCREEN
            )) {
            // 玻璃底画好，继续画时钟
        }
        // ===== 原生模式 =====

        val now = Date()
        val timeStr = timeFmt.format(now)
        val dateStr = dateFmt.format(now)

        // ==== 大号时间 ====
        timePaint.textSize = h * 0.42f
        timePaint.textAlign = Paint.Align.CENTER
        // 垂直居中偏上
        val timeY = h * 0.42f
        canvas.drawText(timeStr, w / 2f, timeY, timePaint)

        // ==== 时间上方刻度线（仪表盘感）====
        linePaint.strokeWidth = 1.5f * d
        val tickY = timeY - h * 0.30f
        val tickW = w * 0.28f
        for (i in -3..3) {
            val x = w / 2f + i * (tickW / 6f)
            val len = if (i == 0) 10f * d else 5f * d
            canvas.drawLine(x, tickY, x, tickY + len, linePaint)
        }

        // ==== 时间下方分隔线 ====
        linePaint.color = Color.parseColor(CYAN)
        linePaint.alpha = 120
        canvas.drawLine(w * 0.35f, timeY + h * 0.10f, w * 0.65f, timeY + h * 0.10f, linePaint)

        // ==== 日期 ====
        datePaint.textSize = h * 0.09f
        datePaint.textAlign = Paint.Align.CENTER
        canvas.drawText(dateStr, w / 2f, timeY + h * 0.24f, datePaint)

        // ==== 右上角状态角标 ====
        linePaint.color = Color.parseColor(CYAN)
        linePaint.alpha = 200
        val cornerSize = 8f * d
        val margin = 12f * d
        // 右上角 L 形
        canvas.drawLine(w - margin - cornerSize, margin, w - margin, margin, linePaint)
        canvas.drawLine(w - margin, margin, w - margin, margin + cornerSize, linePaint)
        // 左下角 L 形
        canvas.drawLine(margin, h - margin - cornerSize, margin, h - margin, linePaint)
        canvas.drawLine(margin, h - margin, margin + cornerSize, h - margin, linePaint)
    }

    /** 每分钟刷新一次 */
    fun refresh() {
        val t = timeFmt.format(Date())
        if (t != lastTime) { lastTime = t; invalidate() }
        postDelayed({ refresh() }, 15_000L)
    }
}

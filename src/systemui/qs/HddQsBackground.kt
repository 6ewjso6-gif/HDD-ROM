package com.android.systemui.qs.hdd

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import com.hdd.glass.HddGlassConfig
import com.hdd.glass.HddGlassIntegration
import com.hdd.style.HddZzzStyle

/**
 * HDD 控制中心背景 —— 只改颜色，不改布局
 *
 * 依据施工单 §3：「只改 QSTileView 背景 drawable + colors.xml 双套，布局时钟逻辑不动」
 *
 * 刚柔并济：
 *   刚：顶部通栏横幅（斜切收尾）
 *   柔：背景整体圆角过渡（顶部 24dp）
 *
 * 双主题自动跟随：
 *   浅色：米白 #FDF5E6
 *   深色：纯黑 #000000（不是深蓝）
 */
class HddQsBackground(context: Context) : View(context) {

    var brightness: Float = 0.5f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }
    var darkMode: Boolean = true
        set(v) { field = v; invalidate() }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        textPaint.isFakeBoldText = true
        textPaint.letterSpacing = 0.12f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val d = resources.displayMetrics.density

        // ===== 玻璃模式 =====
        if (HddGlassIntegration.tryDrawGlass(
                this, canvas,
                android.graphics.RectF(0f, 0f, w, h),
                radius = 24f * d,
                surface = HddGlassConfig.Surface.QS
            )) {
            drawContentOnly(canvas, w, h, d)
            return
        }
        // ===== 原生模式 =====

        // 配色
        val bg = if (darkMode) "#000000" else "#FDF5E6"
        val panel = if (darkMode) "#0A0A0A" else "#FFF8E7"
        val accent = if (darkMode) "#98EFF0" else "#FFC300"
        val line = if (darkMode) "#1A1A1A" else "#F0D12A"
        val textDim = if (darkMode) "#999999" else "#8A8A8A"

        // 全屏背景（纯黑 / 米白）
        canvas.drawColor(Color.parseColor(bg))

        // zzzui 棋盘格叠层（电视噪点质感）
        val chessPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            shader = HddZzzStyle.chessboardShader()
        }
        canvas.drawRect(0f, 0f, w, h, chessPaint)

        // ==== 【刚】顶部通栏横幅（斜切收尾，不是直角）====
        val bannerH = 72f * d
        val cutW = 28f * d
        val bannerPath = android.graphics.Path()
        bannerPath.moveTo(0f, 0f)
        bannerPath.lineTo(w, 0f)
        bannerPath.lineTo(w - cutW, bannerH)   // 斜切
        bannerPath.lineTo(0f, bannerH)
        bannerPath.close()

        fillPaint.color = Color.parseColor(panel)
        canvas.drawPath(bannerPath, fillPaint)
        linePaint.strokeWidth = 1f * d
        linePaint.color = Color.parseColor(line)
        linePaint.alpha = 77
        canvas.drawPath(bannerPath, linePaint)

        // 标题（字距拉开，终端感）
        textPaint.textSize = 18f * resources.displayMetrics.scaledDensity
        textPaint.color = Color.parseColor(accent)
        canvas.drawText("H.D.D.", 20f * d, 32f * d, textPaint)
        textPaint.textSize = 10f * resources.displayMetrics.scaledDensity
        textPaint.color = Color.parseColor(textDim)
        canvas.drawText("CONTROL TERMINAL", 20f * d, 50f * d, textPaint)

        // ==== 亮度条：只改颜色，轨道布局保持原生位置 ====
        // 原生在底部，我们只换配色
        val barY = h - 64f * d
        val barH = 28f * d
        val barLeft = 20f * d
        val barRight = w - 20f * d

        // 轨道（圆角 12dp → 柔）
        fillPaint.color = Color.parseColor(panel)
        canvas.drawRoundRect(barLeft, barY, barRight, barY + barH, 12f * d, 12f * d, fillPaint)

        // 进度（渐变：line → accent）
        val fillRight = barLeft + (barRight - barLeft) * brightness
        val grad = android.graphics.LinearGradient(
            barLeft, barY, barRight, barY,
            Color.parseColor(line), Color.parseColor(accent),
            android.graphics.Shader.TileMode.CLAMP
        )
        fillPaint.shader = grad
        canvas.drawRoundRect(barLeft, barY, fillRight, barY + barH, 12f * d, 12f * d, fillPaint)
        fillPaint.shader = null

        // 描边
        linePaint.color = Color.parseColor(line)
        linePaint.alpha = 100
        canvas.drawRoundRect(barLeft, barY, barRight, barY + barH, 12f * d, 12f * d, linePaint)

        // 标签
        textPaint.textSize = 9f * resources.displayMetrics.scaledDensity
        textPaint.color = Color.parseColor(textDim)
        textPaint.isFakeBoldText = false
        canvas.drawText("BRIGHTNESS  ${(brightness * 100).toInt()}%", barLeft, barY - 8f * d, textPaint)
    }

    /** 只画内容（玻璃模式下用，不画背景）*/
    private fun drawContentOnly(canvas: Canvas, w: Float, h: Float, d: Float) {
        val panel = if (darkMode) "#0A0A0A" else "#FFF8E7"
        val accent = if (darkMode) "#C9F8FF" else "#E6A800"
        val textDim = if (darkMode) "#5C7A8C" else "#8A8A8A"

        // 顶部横幅
        val bannerH = 72f * d
        val cutW = 28f * d
        val bannerPath = android.graphics.Path()
        bannerPath.moveTo(0f, 0f)
        bannerPath.lineTo(w, 0f)
        bannerPath.lineTo(w - cutW, bannerH)
        bannerPath.lineTo(0f, bannerH)
        bannerPath.close()

        fillPaint.color = Color.parseColor(panel)
        fillPaint.alpha = 200
        canvas.drawPath(bannerPath, fillPaint)
        fillPaint.alpha = 255

        textPaint.textSize = 18f * resources.displayMetrics.scaledDensity
        textPaint.color = Color.parseColor(accent)
        textPaint.isFakeBoldText = true
        canvas.drawText("H.D.D.", 20f * d, 32f * d, textPaint)
        textPaint.textSize = 10f * resources.displayMetrics.scaledDensity
        textPaint.color = Color.parseColor(textDim)
        textPaint.isFakeBoldText = false
        canvas.drawText("CONTROL TERMINAL", 20f * d, 50f * d, textPaint)

        // 底部亮度条
        val barY = h - 64f * d
        val barH = 28f * d
        val barLeft = 20f * d
        val barRight = w - 20f * d

        fillPaint.color = Color.parseColor(panel)
        fillPaint.alpha = 200
        canvas.drawRoundRect(barLeft, barY, barRight, barY + barH, 12f * d, 12f * d, fillPaint)

        val fillRight = barLeft + (barRight - barLeft) * brightness
        fillPaint.color = Color.parseColor(accent)
        fillPaint.alpha = 220
        canvas.drawRoundRect(barLeft, barY, fillRight, barY + barH, 12f * d, 12f * d, fillPaint)
        fillPaint.alpha = 255

        textPaint.textSize = 9f * resources.displayMetrics.scaledDensity
        textPaint.color = Color.parseColor(textDim)
        canvas.drawText("亮度 ${(brightness * 100).toInt()}%", barLeft, barY - 8f * d, textPaint)
    }
}

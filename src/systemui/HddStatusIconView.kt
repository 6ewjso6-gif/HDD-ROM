package com.android.systemui.statusbar.hdd

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.provider.Settings
import android.view.View
import kotlin.math.min
import kotlin.math.sin

/**
 * HDD 状态栏图标（三形态：眼徽 / 圆环 / 胶囊）
 *
 * 借鉴 Mitsuha Framework 的三合一状态栏设计：
 *   · 把电池、WiFi、信号整合成一个图标
 *   · 三种形态可选
 *   · 环内可挂件（功耗/温度）
 *   · 四态智能配色（正常/充电/省电/性能）
 */
class HddStatusIconView(context: Context) : View(context) {

    companion object {
        const val FORM_EYE = 0      // 眼徽（HDD 原创）
        const val FORM_RING = 1     // 圆环（Mitsuha 经典）
        const val FORM_CAPSULE = 2  // 胶囊（Mitsuha 紧凑）

        // 四态配色
        private const val COLOR_NORMAL = "#E0E0E0"
        private const val COLOR_CHARGING = "#008BFF"
        private const val COLOR_SAVER = "#00D26A"      // 省电绿
        private const val COLOR_PERFORMANCE = "#FF9500" // 性能橙
    }

    // ===== 状态注入 =====
    var batteryLevel: Int = 50
    var charging: Boolean = false
    var powerSaver: Boolean = false
    var performanceMode: Boolean = false
    var simLevel: Int = 4
    var wifiLevel: Int = 4
    var tintColor: Int = Color.WHITE
        set(v) { field = v; invalidate() }

    /** 形态：0眼徽 1圆环 2胶囊 */
    var form: Int = FORM_EYE
        set(v) { field = v; invalidate() }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

    private val path = Path()
    private val rect = RectF()
    private var phase = 0f

    override fun onMeasure(w: Int, h: Int) {
        val hh = MeasureSpec.getSize(h)
        val ww = when (form) {
            FORM_CAPSULE -> (hh * 2.4f).toInt()   // 胶囊更宽
            else -> (hh * 1.75f).toInt()
        }
        setMeasuredDimension(resolveSize(ww, w), resolveSize(hh, h))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (width <= 0 || height <= 0) return
        when (form) {
            FORM_RING -> drawRing(canvas)
            FORM_CAPSULE -> drawCapsule(canvas)
            else -> drawEye(canvas)
        }
    }

    // ============ 形态 1：眼徽 ============
    private fun drawEye(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f * 0.92f
        val c = stateColor()

        // 眼形（两段圆弧）
        rect.set(cx - r * 1.5f, cy - r, cx + r * 1.5f, cy + r)
        path.reset()
        path.moveTo(cx, cy - r)
        path.arcTo(rect, -90f, -180f, false)
        path.arcTo(rect, 90f, 180f, false)
        path.close()
        strokePaint.strokeWidth = maxOf(1f, height * 0.055f)
        strokePaint.color = c
        canvas.drawPath(path, strokePaint)

        // 眼白呼吸
        val scleraR = r * 0.78f * (1f + 0.035f * sin(phase * 2f * Math.PI.toFloat() * 0.5f))
        fillPaint.color = withAlpha(c, 0.18f)
        canvas.drawOval(cx - r * 1.25f * 0.62f, cy - scleraR,
                        cx + r * 1.25f * 0.62f, cy + scleraR, fillPaint)

        // 瞳孔
        fillPaint.color = withAlpha(c, 0.85f)
        canvas.drawCircle(cx, cy, r * 0.42f, fillPaint)
        fillPaint.color = withAlpha(Color.WHITE, 0.7f)
        canvas.drawCircle(cx - r * 0.12f, cy - r * 0.12f, r * 0.13f, fillPaint)

        // 充电时外圈能量
        if (charging) drawEnergyArc(canvas, rect)
    }

    // ============ 形态 2：圆环 ============
    private fun drawRing(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f * 0.80f
        val c = stateColor()
        val sw = maxOf(2f, height * 0.10f)

        // 底环（低透明度）
        strokePaint.strokeWidth = sw
        strokePaint.color = withAlpha(c, 0.22f)
        canvas.drawCircle(cx, cy, r, strokePaint)

        // 进度弧（逆时针耗电方向）
        progressPaint.strokeWidth = sw
        progressPaint.color = c
        rect.set(cx - r, cy - r, cx + r, cy + r)
        canvas.drawArc(rect, -90f, -360f * (batteryLevel / 100f), false, progressPaint)

        // 电量数字（环内）
        textPaint.color = c
        textPaint.textSize = height * 0.34f
        textPaint.isFakeBoldText = true
        textPaint.textAlign = Paint.Align.CENTER
        val ty = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(batteryLevel.toString(), cx, ty, textPaint)

        // 充电时能量
        if (charging) drawEnergyArc(canvas, rect)
    }

    // ============ 形态 3：胶囊 ============
    private fun drawCapsule(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cy = h / 2f
        val c = stateColor()
        val sw = maxOf(1.5f, h * 0.075f)

        // 胶囊轮廓
        rect.set(sw, sw, w - sw, h - sw)
        strokePaint.strokeWidth = sw
        strokePaint.color = withAlpha(c, 0.35f)
        canvas.drawRoundRect(rect, h / 2f, h / 2f, strokePaint)

        // 内部填充进度（从左到右）
        val fillW = (w - sw * 2) * (batteryLevel / 100f)
        fillPaint.color = withAlpha(c, 0.55f)
        rect.set(sw, sw, sw + fillW, h - sw)
        canvas.drawRoundRect(rect, h / 2f, h / 2f, fillPaint)

        // 电量数字（居中）
        textPaint.color = Color.parseColor("#FFFFFF")
        textPaint.textSize = h * 0.42f
        textPaint.isFakeBoldText = true
        textPaint.textAlign = Paint.Align.CENTER
        val ty = cy - (textPaint.descent() + textPaint.ascent()) / 2f
        canvas.drawText(batteryLevel.toString(), w / 2f, ty, textPaint)

        // 充电时能量
        if (charging) drawEnergyArc(canvas, rect)
    }

    // ============ 四态智能配色 ============
    private fun stateColor(): Int = when {
        charging -> Color.parseColor(COLOR_CHARGING)
        powerSaver -> Color.parseColor(COLOR_SAVER)
        performanceMode -> Color.parseColor(COLOR_PERFORMANCE)
        else -> tintColor
    }

    /** 充电时沿边缘流动的能量线 */
    private fun drawEnergyArc(canvas: Canvas, r: RectF) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.5f * resources.displayMetrics.density
            strokeCap = Paint.Cap.ROUND
            color = Color.parseColor("#008BFF")
            alpha = (200 * (0.6f + 0.4f * sin(phase * 2f * Math.PI.toFloat()))).toInt()
        }
        canvas.drawArc(r, -90f + phase * 360f, 70f, false, p)
    }

    private fun withAlpha(color: Int, a: Float): Int =
        Color.argb((Color.alpha(color) * a).toInt(),
                   Color.red(color), Color.green(color), Color.blue(color))

    // ===== 动画 =====
    private var animating = false
    private val runnable = object : Runnable {
        override fun run() {
            if (!animating) return
            phase = (phase + 0.008f) % 1f
            invalidate()
            postOnAnimation(this)
        }
    }
    override fun onAttachedToWindow() {
        super.onAttachedToWindow(); animating = true; postOnAnimation(runnable)
    }
    override fun onDetachedFromWindow() {
        animating = false; removeCallbacks(runnable); super.onDetachedFromWindow()
    }

    /** 从 Settings 读形态 */
    fun loadFormFromSettings() {
        form = try {
            Settings.System.getInt(context.contentResolver, "hdd_status_icon_form", FORM_EYE)
        } catch (e: Exception) { FORM_EYE }
    }
}

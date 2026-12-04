package com.hdd.setupwizard

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.DisplayMetrics
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow

/**
 * 眼徽飞行动画 —— 向导「进入系统」→ 状态栏图标
 *
 * 【这是「一镜到底」闭环的最后一环】
 *
 * 完整流程：
 *   开机动画（眼徽屏幕中央，呼吸 5 周期）
 *       ↓ 缩小上移
 *   设置向导（眼徽落到上方）
 *       ↓ **点「进入系统」，眼徽飞向状态栏** ← 本类
 *   状态栏眼徽（稳定显示）
 *
 * 参考 onetake 的 carry 原则：
 *   「At every section boundary, name the thing that survives it and moves.
 *     If nothing survives, it is a slide change, whatever the rhythm.」
 *   （每个边界要说出「存活并继续运动」的东西，否则就是切页）
 *
 * 这里的「surviving thing」= **眼徽本身**。
 * 它从开机动画一路活着走到状态栏，从未消失。
 *
 * 【关键设计：位置和尺寸用不同节奏】
 *   位置 ease-out-cubic  → 眼徽**先冲出去**（前段走完大部分路程）
 *   尺寸 ease-in-quad    → 眼徽**后段才缩**（快到了才变小）
 *
 * 为什么？如果位置和尺寸同步，眼徽会在中途就已经很小，
 * 剩下大段路程只有一个小点，视觉上等于消失。
 * 分开节奏后，眼徽大部分时间保持可辨识的大小在飞，最后才收进状态栏。
 */
class HddEyeFlight(context: Context) : View(context) {

    companion object {
        // ===== 起点：向导眼徽（HddWizardWelcome 参数）=====
        //   heroSize = minOf(w,h) * 0.48f
        //   hy = h * 0.30f
        const val START_SIZE_RATIO = 0.48f
        const val START_CY_RATIO = 0.30f

        // ===== 终点：状态栏眼徽 =====
        //   24dp 图标，左侧 16dp 边距，垂直居中于状态栏（30dp）
        const val END_EYE_DP = 24f
        const val END_MARGIN_DP = 16f
        const val STATUS_BAR_DP = 30f

        // ===== 时长 =====
        const val DURATION_MS = 620L
    }

    private var eyeBitmap: Bitmap? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var progress = 0f

    /** 起飞回调（可以在这里播放音效）*/
    var onFlightStart: (() -> Unit)? = null
    /** 落地回调（可以在这里隐藏本 View，显示真状态栏）*/
    var onLanded: (() -> Unit)? = null

    private var animator: ValueAnimator? = null

    // 计算出的像素值（onSizeChanged 时算）
    private var startSize = 0f;  private var startCy = 0f
    private var endSize = 0f;    private var endCx = 0f;  private var endCy = 0f

    init { loadEye() }

    private fun loadEye() {
        eyeBitmap = try {
            val id = resources.getIdentifier("hdd_wizard_hero", "drawable", context.packageName)
            BitmapFactory.decodeResource(resources, id)
        } catch (e: Exception) { null }
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val d = resources.displayMetrics.density

        // 起点
        startSize = minOf(w, h) * START_SIZE_RATIO
        startCy = h * START_CY_RATIO

        // 终点（dp → px）
        endSize = END_EYE_DP * d
        endCx = END_MARGIN_DP * d + endSize / 2
        endCy = STATUS_BAR_DP * d / 2
    }

    fun fly() {
        onFlightStart?.invoke()
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION_MS
            interpolator = android.view.animation.LinearInterpolator()  // 自己做双段缓动
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) {
                    onLanded?.invoke()
                }
            })
            start()
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val bmp = eyeBitmap ?: return

        val p = progress

        // ===== 位置：ease-out-cubic（先冲出去）=====
        val pos = 1f - (1f - p).pow(3)

        // ===== 尺寸：ease-in-quad（后段才缩）=====
        val sz = p * p * 0.85f + p * 0.15f

        val size = exp(ln(startSize) * (1f - sz) + ln(endSize) * sz)

        // ===== 弧线路径（贝塞尔，控制点往左上抬）=====
        val ctrlX = startSize.let { w / 2f - 260f * (w / 1080f) }
        val ctrlY = startCy - 380f * (h / 2160f)
        val sx0 = w / 2f
        val x = (1f - pos).pow(2) * sx0 + 2f * (1f - pos) * pos * ctrlX + pos * pos * endCx
        val y = (1f - pos).pow(2) * startCy + 2f * (1f - pos) * pos * ctrlY + pos * pos * endCy

        // ===== 裁眼徽区 =====
        val sx = (bmp.width * 0.323f).toInt()
        val sy = (bmp.height * 0.185f).toInt()
        val sw = (bmp.width * 0.354f).toInt()
        val sh = (bmp.height * 0.63f).toInt()

        // ===== 径向渐隐（大尺寸用，小尺寸不用避免糊）=====
        if (size > 40f) {
            paint.shader = RadialGradient(
                x, y, size / 2f,
                intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
            paint.xfermode = android.graphics.PorterDuffXfermode(
                android.graphics.PorterDuff.Mode.DST_IN
            )
        }

        val half = size / 2f
        canvas.drawBitmap(
            bmp,
            android.graphics.Rect(sx, sy, sx + sw, sy + sh),
            RectF(x - half, y - half, x + half, y + half),
            paint
        )

        paint.shader = null
        paint.xfermode = null
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}

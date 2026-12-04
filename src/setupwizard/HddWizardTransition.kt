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
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.exp
import kotlin.math.ln

/**
 * 开机动画 → 设置向导 的无缝转场
 *
 * 用户提出的问题：
 *   「开机动画里眼徽在中央，向导里眼徽在上方，中间不连上。做个动画让它移上去不就行了？」
 *
 * 设计：
 *   开机动画最后一帧：眼徽 1080px 宽，中心 (540, 1080)
 *   向导首帧：        眼徽  518px 宽，中心 (540, 648)
 *
 *   转场 24 帧 / 0.8 秒 / 30fps：
 *     · 尺寸 1080 → 518（**对数插值**，视觉缩小速度均匀）
 *     · 位置 Y 1080 → 648（上移 432px = 20% 屏高）
 *     · 缓动 ease-out-cubic（先快后慢，符合 Decelerate 原则）
 *     · 眼徽持续呼吸（转场期间动画不停）
 *
 * 这样开机动画和向导就是**一个连续的运动**，而不是两段。
 */
class HddWizardTransition(context: Context) : View(context) {

    companion object {
        // 起点（开机动画结束态）
        const val START_SIZE = 1080f
        const val START_CY = 1080f
        // 终点（向导首帧）
        const val END_SIZE = 518f
        const val END_CY = 648f
        // 时长
        const val DURATION_MS = 800L
    }

    private var eyeBitmap: Bitmap? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var progress = 0f     // 0→1
    private var breathPhase = 0f  // 呼吸相位 0→1

    /** 转场结束回调 */
    var onTransitionEnd: (() -> Unit)? = null

    private var animator: ValueAnimator? = null

    init {
        loadEye()
    }

    private fun loadEye() {
        // 用向导的 hero 素材（fairy_pre 裁眼徽区）
        eyeBitmap = try {
            val id = resources.getIdentifier("hdd_wizard_hero", "drawable", context.packageName)
            BitmapFactory.decodeResource(resources, id)
        } catch (e: Exception) { null }
    }

    /** 开始转场 */
    fun start() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = DURATION_MS
            // 先快后慢（Decelerate）
            interpolator = DecelerateInterpolator(2.5f)
            addUpdateListener {
                progress = it.animatedValue as Float
                breathPhase = (breathPhase + 0.04f) % 1f
                invalidate()
            }
            doOnEnd { onTransitionEnd?.invoke() }
            start()
        }
    }

    private fun ValueAnimator.doOnEnd(action: () -> Unit) {
        addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: android.animation.Animator) = action()
        })
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        canvas.drawColor(Color.BLACK)

        val bmp = eyeBitmap ?: return

        // ===== 尺寸插值（对数插值：视觉缩小速度均匀）=====
        val p = progress
        val size = exp(ln(START_SIZE) * (1f - p) + ln(END_SIZE) * p)

        // ===== 位置插值 =====
        val cy = START_CY * (1f - p) + END_CY * p

        // ===== 呼吸幅度随转场收窄（大眼徽时明显，小眼徽时轻微）=====
        val breathAmp = 0.03f * (1f - p * 0.6f)
        val breath = 1f + breathAmp * kotlin.math.sin(breathPhase * 2f * Math.PI.toFloat())
        val finalSize = size * breath

        // ===== 裁眼徽区并绘制 =====
        val sx = (bmp.width * 0.323f).toInt()
        val sy = (bmp.height * 0.185f).toInt()
        val sw = (bmp.width * 0.354f).toInt()
        val sh = (bmp.height * 0.63f).toInt()

        // 径向渐隐（边缘融入黑底）
        paint.shader = RadialGradient(
            w / 2f, cy, finalSize / 2f,
            intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        paint.xfermode = android.graphics.PorterDuffXfermode(
            android.graphics.PorterDuff.Mode.DST_IN
        )

        val half = finalSize / 2f
        canvas.drawBitmap(
            bmp,
            android.graphics.Rect(sx, sy, sx + sw, sy + sh),
            RectF(w / 2f - half, cy - half, w / 2f + half, cy + half),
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

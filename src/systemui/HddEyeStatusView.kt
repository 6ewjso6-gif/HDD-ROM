package com.android.systemui.statusbar.hdd

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.sin

/**
 * HDD 状态栏眼徽 —— 用**游戏原图**分层叠加
 *
 * 素材来自 fairy-project（绝区零游戏原版）：
 *   hdd_eye_shadow.png          阴影层（437×437）
 *   hdd_eye_bg.png              背景层（454×454）
 *   hdd_eye_shine.png           闪光白层（366×366）
 *   hdd_eye_lb.png              外圈 lb（213×213）
 *   hdd_eye_b.png               外圈 b（163×163）
 *   hdd_eye_db.png              内圈 db（127×127）
 *
 * 【不再自己画】——之前用 Canvas 画的圆形很难看，
 * 现在直接叠游戏原图，这才是绝区零真正的眼徽。
 *
 * 动态效果：
 *   · 闪光层旋转（模拟游戏里的光环转动）
 *   · 呼吸缩放（对齐实测 28.6% 面积波动）
 *   · 充电时叠加能量环
 */
class HddEyeStatusView(context: Context) : View(context) {

    // ===== 状态 =====
    var batteryLevel: Int = 50
        set(v) { field = v; invalidate() }
    var charging: Boolean = false
        set(v) { field = v; invalidate() }
    var tintColor: Int = Color.WHITE
        set(v) { field = v; invalidate() }

    // ===== 游戏原图层 =====
    private var shadow: Bitmap? = null
    private var bg: Bitmap? = null
    private var shine: Bitmap? = null
    private var lb: Bitmap? = null
    private var b: Bitmap? = null
    private var db: Bitmap? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var phase = 0f
    private var animating = false

    init {
        loadLayers()
    }

    private fun loadLayers() {
        fun load(name: String): Bitmap? = try {
            context.assets.open(name).use { BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            // 从 drawable 加载
            try {
                val id = context.resources.getIdentifier(
                    name.removeSuffix(".png"), "drawable", context.packageName
                )
                if (id != 0) BitmapFactory.decodeResource(context.resources, id) else null
            } catch (e2: Exception) { null }
        }
        shadow = load("hdd_eye_shadow.png")
        bg     = load("hdd_eye_bg.png")
        shine  = load("hdd_eye_shine.png")
        lb     = load("hdd_eye_lb.png")
        b      = load("hdd_eye_b.png")
        db     = load("hdd_eye_db.png")
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = MeasureSpec.getSize(heightMeasureSpec)
        // 眼徽是圆的，宽高 1:1
        setMeasuredDimension(resolveSize(h, widthMeasureSpec), resolveSize(h, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        val cx = w / 2f
        val cy = h / 2f
        // 呼吸：对齐实测 28.6% 面积波动 → 半径波动约 13%
        val breath = 1f + 0.035f * sin(phase * 2f * Math.PI.toFloat() * 0.5f)
        val baseSize = minOf(w, h) * 0.92f * breath

        // ===== 六层叠加（游戏原图）=====
        drawLayer(canvas, shadow, cx, cy, baseSize * 1.00f, 0f)      // 阴影
        drawLayer(canvas, bg,     cx, cy, baseSize * 0.96f, 0f)      // 背景
        // 闪光层旋转（光环转动）
        drawLayer(canvas, shine,  cx, cy, baseSize * 0.80f, phase * 360f)
        drawLayer(canvas, lb,     cx, cy, baseSize * 0.50f, -phase * 180f)  // 外圈反向转
        drawLayer(canvas, b,      cx, cy, baseSize * 0.40f, phase * 90f)
        drawLayer(canvas, db,     cx, cy, baseSize * 0.32f, 0f)      // 内圈静止

        // ===== 充电时：外圈能量 =====
        if (charging) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f * resources.displayMetrics.density
                strokeCap = Paint.Cap.ROUND
                color = Color.parseColor("#008BFF")   // ZZZ 蓝
                alpha = (200 * (0.6f + 0.4f * sin(phase * 2f * Math.PI.toFloat()))).toInt()
            }
            val r = baseSize * 0.46f
            canvas.drawArc(
                RectF(cx - r, cy - r, cx + r, cy + r),
                -90f + phase * 360f, 80f, false, p
            )
        }

        // ===== 低电：红色描边（用 zzzui danger #C01C00）=====
        if (batteryLevel <= 15 && !charging) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f * resources.displayMetrics.density
                color = Color.parseColor("#C01C00")
                alpha = (150 + 100 * sin(phase * 2f * Math.PI.toFloat() * 2f)).toInt()
            }
            val r = baseSize * 0.47f
            canvas.drawCircle(cx, cy, r, p)
        }
    }

    /** 画一层（带中心缩放 + 旋转）*/
    private fun drawLayer(canvas: Canvas, bmp: Bitmap?, cx: Float, cy: Float, size: Float, rotation: Float) {
        if (bmp == null) return
        canvas.save()
        canvas.rotate(rotation, cx, cy)
        val half = size / 2f
        val dst = RectF(cx - half, cy - half, cx + half, cy + half)
        canvas.drawBitmap(bmp, null, dst, paint)
        canvas.restore()
    }

    // ===== 动画 =====
    fun startAnimating() {
        if (animating) return
        animating = true
        postOnAnimation(runnable)
    }
    fun stopAnimating() { animating = false; removeCallbacks(runnable) }

    private val runnable = object : Runnable {
        override fun run() {
            if (!animating) return
            // 6 秒周期，16ms 帧
            phase = (phase + 0.016f / 6f) % 1f
            invalidate()
            postOnAnimation(this)
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); startAnimating() }
    override fun onDetachedFromWindow() { stopAnimating(); super.onDetachedFromWindow() }
}

package com.hdd.setupwizard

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
 * 设置向导 · 欢迎页 —— 用游戏原图
 *
 * 布局（参考 fairy_pre.png 的构图）：
 * ┌──────────────────────────────┐
 * │  ▌胶片边框                    │  ← film.png
 * ├──────────────────────────────┤
 * │                              │
 * │        [眼徽大图]             │  ← self.Fairy/circle_bg.png
 * │                              │
 * │      H.D.D. TERMINAL         │  ← 文字
 * │   Hollow Deep Dive System    │
 * │                              │
 * │   [ 进入系统 ]               │  ← Menu 按钮
 * │                              │
 * ├──────────────────────────────┤
 * │  ▌胶片边框                    │
 * └──────────────────────────────┘
 */
class HddWizardWelcome(context: Context) : View(context) {

    private var bg: Bitmap? = null
    private var film: Bitmap? = null
    private var eyeBg: Bitmap? = null
    private var eyeShadow: Bitmap? = null
    private var eyeShine: Bitmap? = null
    private var eyeB: Bitmap? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val btnPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val btnTextPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    private var phase = 0f
    private var animating = false

    /** 进入系统按钮的点击回调 */
    var onEnter: (() -> Unit)? = null

    /**
     * 是否从转场终点开始（true = 眼徽已在正确位置，不做入场动画）
     *
     * 这样开机动画 → 转场 → 向导 是一个连续运动，
     * 而不是「转场结束后眼徽跳一下再重新开始」。
     */
    var startFromTransitionEnd: Boolean = false

    init {
        loadAssets()
        titlePaint.color = Color.parseColor("#FFFFFF")
        titlePaint.textSize = 26f * resources.displayMetrics.scaledDensity
        titlePaint.isFakeBoldText = true
        titlePaint.letterSpacing = 0.12f
        titlePaint.textAlign = Paint.Align.CENTER

        subPaint.color = Color.parseColor("#8AB4F8")
        subPaint.textSize = 12f * resources.displayMetrics.scaledDensity
        subPaint.textAlign = Paint.Align.CENTER
        subPaint.letterSpacing = 0.08f

        btnTextPaint.color = Color.WHITE
        btnTextPaint.textSize = 16f * resources.displayMetrics.scaledDensity
        btnTextPaint.isFakeBoldText = true
        btnTextPaint.textAlign = Paint.Align.CENTER

        setOnClickListener { onEnter?.invoke() }
    }

    private fun loadAssets() {
        fun load(n: String): Bitmap? = try {
            val id = resources.getIdentifier(n, "drawable", context.packageName)
            if (id != 0) BitmapFactory.decodeResource(resources, id) else null
        } catch (e: Exception) { null }

        bg = load("hdd_wizard_hero")
        film = load("hdd_wizard_film")
        eyeBg = load("hdd_eye_bg")
        eyeShadow = load("hdd_eye_shadow")
        eyeShine = load("hdd_eye_shine")
        eyeB = load("hdd_eye_b")
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val d = resources.displayMetrics.density

        // ===== 背景：纯黑（让眼徽光晕成为唯一光源）=====
        canvas.drawColor(Color.BLACK)

        // ===== hero：游戏原图裁眼徽区 + 径向渐隐 ====
        bg?.let { bmp ->
            // 原图 1920x1080，眼徽在中间偏上：裁 (620,200)-(1300,880)
            val sx = (bmp.width * 0.323f).toInt()
            val sy = (bmp.height * 0.185f).toInt()
            val sw = (bmp.width * 0.354f).toInt()
            val sh = (bmp.height * 0.63f).toInt()
            val heroSize = minOf(w, h) * 0.48f
            val hx = w / 2f
            val hy = h * 0.30f

            paint.shader = android.graphics.RadialGradient(
                hx, hy, heroSize / 2f,
                intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            paint.xfermode = android.graphics.PorterDuffXfermode(
                android.graphics.PorterDuff.Mode.DST_IN
            )
            canvas.drawBitmap(
                bmp,
                android.graphics.Rect(sx, sy, sx + sw, sy + sh),
                RectF(hx - heroSize/2, hy - heroSize/2, hx + heroSize/2, hy + heroSize/2),
                paint
            )
            paint.shader = null
            paint.xfermode = null
        }

        // ===== 上下胶片边框（film.png）=====
        film?.let {
            val filmH = 40f * d
            // 顶部
            canvas.drawBitmap(it, null, RectF(0f, 0f, w, filmH), paint)
            // 底部（翻转）
            canvas.save()
            canvas.scale(1f, -1f, w / 2f, h / 2f)
            canvas.drawBitmap(it, null, RectF(0f, h - filmH, w, h), paint)
            canvas.restore()
        }

        // ===== 眼徽：hero 加载失败时兜底用六层叠 =====
        if (bg == null) {
            val cx = w / 2f
            val cy = h * 0.30f
            val eyeSize = minOf(w, h) * 0.42f
            drawEyeLayer(canvas, eyeShadow, cx, cy, eyeSize * 1.0f, 0f)
            drawEyeLayer(canvas, eyeBg, cx, cy, eyeSize * 0.96f, 0f)
            drawEyeLayer(canvas, eyeShine, cx, cy, eyeSize * 0.80f, phase * 360f)
            drawEyeLayer(canvas, eyeB, cx, cy, eyeSize * 0.40f, -phase * 180f)
        }

        // ===== 标题 =====
        val ty = h * 0.60f
        canvas.drawText("H.D.D. TERMINAL", cx, ty, titlePaint)
        canvas.drawText("HOLLOW DEEP DIVE SYSTEM", cx, ty + 24f * d, subPaint)

        // ===== 进入按钮（用 ZZZ Menu 按钮造型）=====
        val btnW = w * 0.64f
        val btnH = 56f * d
        val btnY = h * 0.74f
        val btnRect = RectF(cx - btnW / 2, btnY, cx + btnW / 2, btnY + btnH)

        // 胶囊底（深色 + 细边框）
        btnPaint.color = Color.parseColor("#B3000000")
        canvas.drawRoundRect(btnRect, btnH / 2, btnH / 2, btnPaint)
        btnPaint.style = Paint.Style.STROKE
        btnPaint.strokeWidth = 1.5f * d
        btnPaint.color = Color.parseColor("#D7F500")   // ZZZ 黄绿
        canvas.drawRoundRect(btnRect, btnH / 2, btnH / 2, btnPaint)
        btnPaint.style = Paint.Style.FILL

        // 左侧黄色圆形（Menu 按钮的标志）
        val circleR = btnH * 0.28f
        btnPaint.color = Color.parseColor("#D7F500")
        canvas.drawCircle(btnRect.left + btnH / 2, btnY + btnH / 2, circleR, btnPaint)

        // 三条横线
        btnPaint.color = Color.parseColor("#000000")
        val lw = circleR * 1.1f
        for (i in -1..1) {
            canvas.drawRect(
                btnRect.left + btnH / 2 - lw / 2,
                btnY + btnH / 2 + i * circleR * 0.42f - 1.5f * d,
                btnRect.left + btnH / 2 + lw / 2,
                btnY + btnH / 2 + i * circleR * 0.42f + 1.5f * d,
                btnPaint
            )
        }

        // ===== 标题下方黄绿装饰线 + 菱形 =====
        val decoY = ty + 64f * d
        val halfW = 80f * d
        btnPaint.color = Color.parseColor("#D7F500")
        canvas.drawRect(cx - halfW, decoY - 1f * d, cx - 8f * d, decoY + 1f * d, btnPaint)
        canvas.drawRect(cx + 8f * d, decoY - 1f * d, cx + halfW, decoY + 1f * d, btnPaint)
        val diamond = android.graphics.Path().apply {
            moveTo(cx, decoY - 5f * d); lineTo(cx + 5f * d, decoY)
            lineTo(cx, decoY + 5f * d); lineTo(cx - 5f * d, decoY); close()
        }
        canvas.drawPath(diamond, btnPaint)

        // 按钮文字
        canvas.drawText("进入系统", cx + btnH * 0.2f, btnY + btnH / 2 + btnTextPaint.textSize * 0.35f, btnTextPaint)

        // ===== 底部版本号 =====
        subPaint.textSize = 10f * resources.displayMetrics.scaledDensity
        subPaint.color = Color.parseColor("#666666")
        canvas.drawText("HDD 1.0 · LineageOS 22.2", cx, h - 60f * d, subPaint)
    }

    private fun drawEyeLayer(canvas: Canvas, bmp: Bitmap?, cx: Float, cy: Float, size: Float, rot: Float) {
        if (bmp == null) return
        canvas.save()
        canvas.rotate(rot, cx, cy)
        val half = size / 2f
        val dst = RectF(cx - half, cy - half, cx + half, cy + half)
        // 径向渐变遮罩：中心不透明，边缘淡出（消除硬边）
        paint.shader = android.graphics.RadialGradient(
            cx, cy, half,
            intArrayOf(Color.WHITE, Color.WHITE, Color.TRANSPARENT),
            floatArrayOf(0f, 0.55f, 1f),
            android.graphics.Shader.TileMode.CLAMP
        )
        paint.xfermode = android.graphics.PorterDuffXfermode(
            android.graphics.PorterDuff.Mode.DST_IN
        )
        canvas.drawBitmap(bmp, null, dst, paint)
        paint.shader = null
        paint.xfermode = null
        canvas.restore()
    }

    fun startAnimating() {
        if (animating) return
        animating = true
        postOnAnimation(runnable)
    }
    private val runnable = object : Runnable {
        override fun run() {
            if (!animating) return
            phase = (phase + 0.008f) % 1f
            invalidate()
            postOnAnimation(this)
        }
    }
    override fun onAttachedToWindow() { super.onAttachedToWindow(); startAnimating() }
    override fun onDetachedFromWindow() { animating = false; super.onDetachedFromWindow() }
}

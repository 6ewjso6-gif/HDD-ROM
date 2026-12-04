package com.hdd.glass

import android.app.AlertDialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/**
 * HDD 玻璃调参面板 v2
 *
 * 【v2 相比 v1 的三个改动（用户要求）】
 *   ① 参数名通俗化——用户说「有点看不懂」
 *      原「模糊半径」→「背景虚化」
 *      原「噪点」    →「颗粒感」
 *      原「饱和度」  →「色彩鲜艳度」
 *      原「暗化程度」→「玻璃黑度」
 *      原「折射强度」→「边缘变形」
 *      原「色散强度」→「彩色边纹」
 *
 *   ② 顶部加实时预览区（用户要求「栏目上面单独有个小的地方可以显示」）
 *      面板顶部固定一个预览块，拖滑条立即看到效果
 *
 *   ③ 保留总开关逻辑（HddGlassConfig）
 */
class HddGlassTuningDialog(private val ctx: Context) {

    companion object {
        // ===== Settings key（沿用 v1，不改）=====
        const val KEY_BLUR_RADIUS = "hdd_glass_blur_radius"
        const val KEY_NOISE = "hdd_glass_noise"
        const val KEY_BRIGHTNESS = "hdd_glass_brightness"
        const val KEY_CONTRAST = "hdd_glass_contrast"
        const val KEY_SATURATION = "hdd_glass_saturation"
        const val KEY_DIM_ALPHA = "hdd_glass_dim_alpha"
        const val KEY_REFRACTION = "hdd_glass_refraction"
        const val KEY_DISPERSION = "hdd_glass_dispersion"

        const val DEF_BLUR = 12f
        const val DEF_NOISE = 0.015f
        const val DEF_BRIGHTNESS = 0f
        const val DEF_CONTRAST = 0f
        const val DEF_SATURATION = 0.05f
        const val DEF_DIM_ALPHA = 0.75f
        const val DEF_REFRACTION = 0.12f
        const val DEF_DISPERSION = 0.04f

        fun getFloat(ctx: Context, key: String, def: Float): Float =
            Settings.System.getFloat(ctx.contentResolver, key, def)

        fun setFloat(ctx: Context, key: String, value: Float) =
            Settings.System.putFloat(ctx.contentResolver, key, value)
    }

    /** 当前所有参数（供预览和外部读取）*/
    data class Params(
        val blur: Float, val noise: Float,
        val brightness: Float, val contrast: Float,
        val saturation: Float, val dimAlpha: Float,
        val refraction: Float, val dispersion: Float
    )

    fun readParams(): Params = Params(
        getFloat(ctx, KEY_BLUR_RADIUS, DEF_BLUR),
        getFloat(ctx, KEY_NOISE, DEF_NOISE),
        getFloat(ctx, KEY_BRIGHTNESS, DEF_BRIGHTNESS),
        getFloat(ctx, KEY_CONTRAST, DEF_CONTRAST),
        getFloat(ctx, KEY_SATURATION, DEF_SATURATION),
        getFloat(ctx, KEY_DIM_ALPHA, DEF_DIM_ALPHA),
        getFloat(ctx, KEY_REFRACTION, DEF_REFRACTION),
        getFloat(ctx, KEY_DISPERSION, DEF_DISPERSION)
    )

    private lateinit var preview: HddGlassPreview

    fun show(onChanged: ((Params) -> Unit)? = null) {
        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }

        // ============================================================
        // ① 顶部：实时预览区（固定，不滚动）
        // ============================================================
        val previewWrap = FrameLayout(ctx).apply {
            setPadding(dp(12), dp(12), dp(12), dp(8))
        }
        preview = HddGlassPreview(ctx).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(110)
            )
            params = readParams()
        }
        previewWrap.addView(preview)

        // 预览区标题
        val previewLabel = TextView(ctx).apply {
            text = "👁 效果预览"
            textSize = 11f
            setTextColor(Color.parseColor("#008BFF"))
            setPadding(dp(4), 0, 0, 0)
        }
        val labelWrap = FrameLayout(ctx).apply {
            setPadding(dp(12), dp(8), dp(12), 0)
            addView(previewLabel)
        }
        previewWrap.addView(labelWrap)
        root.addView(previewWrap)

        // 分隔线
        root.addView(View(ctx).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
            setBackgroundColor(Color.parseColor("#1A1A1A"))
        })

        // ============================================================
        // ② 滚动区：滑条
        // ============================================================
        val scroll = ScrollView(ctx)
        val sliders = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(16))
        }
        scroll.addView(sliders)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        // ===== 八个滑条（通俗名 + 一句话说明）=====
        addSlider(sliders, "背景虚化", "越大背景越糊",
            KEY_BLUR_RADIUS, 0f, 40f, DEF_BLUR,
            map = { it }, unmap = { it }, fmt = { "${it.toInt()}" })

        addSlider(sliders, "颗粒感", "让玻璃表面有点磨砂质感",
            KEY_NOISE, 0f, 0.06f, DEF_NOISE,
            map = { it }, unmap = { it }, fmt = { "%.1f%%".format(it * 1000 / 6 * 100 / 100) })

        addSlider(sliders, "亮度", "整体调亮或调暗",
            KEY_BRIGHTNESS, -0.5f, 0.5f, DEF_BRIGHTNESS,
            map = { it }, unmap = { it }, fmt = { if (it >= 0) "+${(it*100).toInt()}%" else "${(it*100).toInt()}%" })

        addSlider(sliders, "对比度", "越大黑白越分明",
            KEY_CONTRAST, -0.5f, 0.5f, DEF_CONTRAST,
            map = { it }, unmap = { it }, fmt = { if (it >= 0) "+${(it*100).toInt()}%" else "${(it*100).toInt()}%" })

        addSlider(sliders, "色彩鲜艳度", "越大颜色越浓",
            KEY_SATURATION, -0.5f, 0.5f, DEF_SATURATION,
            map = { it }, unmap = { it }, fmt = { if (it >= 0) "+${(it*100).toInt()}%" else "${(it*100).toInt()}%" })

        addSlider(sliders, "玻璃黑度", "玻璃有多黑，越大越看不见后面",
            KEY_DIM_ALPHA, 0f, 0.95f, DEF_DIM_ALPHA,
            map = { it }, unmap = { it }, fmt = { "${(it*100).toInt()}%" })

        addSlider(sliders, "边缘变形", "玻璃边缘把背景扭曲的程度",
            KEY_REFRACTION, 0f, 0.35f, DEF_REFRACTION,
            map = { it }, unmap = { it }, fmt = {
                when {
                    it < 0.05f -> "关"
                    it < 0.15f -> "轻微"
                    it < 0.25f -> "中等"
                    else -> "明显"
                }
            })

        addSlider(sliders, "彩色边纹", "边缘出现彩虹色边（色散）",
            KEY_DISPERSION, 0f, 0.12f, DEF_DISPERSION,
            map = { it }, unmap = { it }, fmt = {
                when {
                    it < 0.02f -> "关"
                    it < 0.05f -> "轻微"
                    else -> "明显"
                }
            })

        // ============================================================
        // ③ 底部按钮
        // ============================================================
        val btns = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(12), dp(8), dp(12), dp(12))
        }
        btns.addView(makeBtn("恢复默认") {
            resetAll()
            preview.params = readParams()
            onChanged?.invoke(readParams())
            Toast.makeText(ctx, "已恢复默认", Toast.LENGTH_SHORT).show()
        })
        btns.addView(makeBtn("完成") {
            onChanged?.invoke(readParams())
        })
        root.addView(btns)

        AlertDialog.Builder(ctx)
            .setView(root)
            .setNegativeButton("关闭", null)
            .show()
    }

    // ============================================================
    // 滑条（带实时预览回调）
    // ============================================================
    private fun addSlider(
        parent: LinearLayout,
        title: String, desc: String,
        key: String, min: Float, max: Float, def: Float,
        map: (Float) -> Float, unmap: (Float) -> Float,
        fmt: (Float) -> String
    ) {
        // 标题行
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(14), 0, dp(2))
        }
        row.addView(TextView(ctx).apply {
            text = title
            textSize = 15f
            setTextColor(Color.parseColor("#E0E0E0"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        val valueTv = TextView(ctx).apply {
            text = fmt(getFloat(ctx, key, def))
            textSize = 13f
            setTextColor(Color.parseColor("#008BFF"))
            typeface = android.graphics.Typeface.MONOSPACE
        }
        row.addView(valueTv)
        parent.addView(row)

        // 说明行（小字）
        parent.addView(TextView(ctx).apply {
            text = desc
            textSize = 11f
            setTextColor(Color.parseColor("#666666"))
            setPadding(0, 0, 0, dp(4))
        })

        // 滑条
        val seek = SeekBar(ctx).apply {
            this.max = 1000
            progress = (((getFloat(ctx, key, def) - min) / (max - min)) * 1000).toInt()
                .coerceIn(0, 1000)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    val v = min + (max - min) * (p / 1000f)
                    setFloat(ctx, key, v)
                    valueTv.text = fmt(v)
                    // ★ 实时刷新预览
                    if (::preview.isInitialized) {
                        preview.params = readParams()
                        preview.invalidate()
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        parent.addView(seek)
    }

    private fun makeBtn(text: String, onClick: () -> Unit): Button {
        return Button(ctx).apply {
            this.text = text
            textSize = 14f
            isAllCaps = false
            setTextColor(Color.parseColor("#008BFF"))
            setBackgroundColor(Color.parseColor("#0A0A0A"))
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                .apply { setMargins(dp(4), 0, dp(4), 0) }
        }
    }

    private fun resetAll() {
        setFloat(ctx, KEY_BLUR_RADIUS, DEF_BLUR)
        setFloat(ctx, KEY_NOISE, DEF_NOISE)
        setFloat(ctx, KEY_BRIGHTNESS, DEF_BRIGHTNESS)
        setFloat(ctx, KEY_CONTRAST, DEF_CONTRAST)
        setFloat(ctx, KEY_SATURATION, DEF_SATURATION)
        setFloat(ctx, KEY_DIM_ALPHA, DEF_DIM_ALPHA)
        setFloat(ctx, KEY_REFRACTION, DEF_REFRACTION)
        setFloat(ctx, KEY_DISPERSION, DEF_DISPERSION)
    }

    private fun dp(v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    // ============================================================
    // 实时预览 View —— 画一个玻璃矩形，参数变化立即重绘
    // ============================================================
    class HddGlassPreview(ctx: Context) : View(ctx) {

        var params: HddGlassTuningDialog.Params? = null
            set(v) { field = v; invalidate() }

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rect = RectF()

        init {
            textPaint.color = Color.parseColor("#666666")
            textPaint.textSize = 10f * resources.displayMetrics.scaledDensity
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val w = width.toFloat()
            val h = height.toFloat()
            if (w <= 0 || h <= 0) return
            val p = params ?: return
            val d = resources.displayMetrics.density

            // ① 模拟背景：渐变 + 一些色块（模拟真实内容）
            val bgGrad = android.graphics.LinearGradient(
                0f, 0f, w, h,
                intArrayOf(Color.parseColor("#1A2A4A"), Color.parseColor("#0A1020"),
                           Color.parseColor("#2A1A3A")),
                floatArrayOf(0f, 0.5f, 1f),
                android.graphics.Shader.TileMode.CLAMP
            )
            bgPaint.shader = bgGrad
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            bgPaint.shader = null

            // 模拟内容：几个色块
            bgPaint.color = Color.parseColor("#008BFF"); bgPaint.alpha = 60
            canvas.drawCircle(w * 0.2f, h * 0.3f, h * 0.18f, bgPaint)
            bgPaint.color = Color.parseColor("#BFFF09"); bgPaint.alpha = 40
            canvas.drawCircle(w * 0.8f, h * 0.7f, h * 0.22f, bgPaint)
            bgPaint.alpha = 255

            // ② 玻璃区域（占中间 80%）
            val pad = 12f * d
            rect.set(pad, pad, w - pad, h - pad)
            val radius = 14f * d

            // 玻璃底：黑度 = dimAlpha
            glassPaint.color = Color.BLACK
            glassPaint.alpha = (p.dimAlpha * 255).toInt()
            canvas.drawRoundRect(rect, radius, radius, glassPaint)

            // 亮度/对比度/饱和度模拟：叠一层半透明
            if (p.brightness != 0f) {
                glassPaint.color = if (p.brightness > 0) Color.WHITE else Color.BLACK
                glassPaint.alpha = (kotlin.math.abs(p.brightness) * 120).toInt()
                canvas.drawRoundRect(rect, radius, radius, glassPaint)
            }

            // 颗粒感：画随机点
            if (p.noise > 0.001f) {
                val dotPaint = Paint().apply {
                    color = Color.WHITE
                    alpha = (p.noise * 255 * 6).toInt().coerceIn(0, 80)
                    strokeWidth = 1f
                }
                val step = 5f * d
                var y = rect.top
                var seed = 12345
                while (y < rect.bottom) {
                    var x = rect.left
                    while (x < rect.right) {
                        seed = seed * 1103515245 + 12345
                        if ((seed shr 16) and 3 == 0) {
                            canvas.drawPoint(x, y, dotPaint)
                        }
                        x += step
                    }
                    y += step
                }
            }

            // 边缘变形：画一层内阴影模拟
            if (p.refraction > 0.01f) {
                glassPaint.color = Color.parseColor("#8FE8FF")
                glassPaint.alpha = (p.refraction * 400).toInt().coerceIn(0, 120)
                glassPaint.style = Paint.Style.STROKE
                glassPaint.strokeWidth = (p.refraction * 60).coerceIn(1f, 12f)
                canvas.drawRoundRect(rect, radius, radius, glassPaint)
                glassPaint.style = Paint.Style.FILL
            }

            // 彩色边纹：三条偏移的彩色描边
            if (p.dispersion > 0.005f) {
                val off = p.dispersion * 60f
                linePaint.strokeWidth = 1.5f * d
                linePaint.color = Color.RED; linePaint.alpha = 90
                canvas.drawRoundRect(RectF(rect.left - off, rect.top, rect.right - off, rect.bottom),
                    radius, radius, linePaint)
                linePaint.color = Color.GREEN; linePaint.alpha = 70
                canvas.drawRoundRect(rect, radius, radius, linePaint)
                linePaint.color = Color.BLUE; linePaint.alpha = 90
                canvas.drawRoundRect(RectF(rect.left + off, rect.top, rect.right + off, rect.bottom),
                    radius, radius, linePaint)
            }

            // ③ 边缘高光（固定，不随参数变）
            linePaint.color = Color.parseColor("#8FE8FF")
            linePaint.alpha = 90
            linePaint.strokeWidth = 1.5f * d
            canvas.drawRoundRect(rect, radius, radius, linePaint)

            // ④ 标签
            canvas.drawText("← 这就是玻璃效果", rect.left + 8f * d, rect.bottom - 8f * d, textPaint)
        }
    }
}

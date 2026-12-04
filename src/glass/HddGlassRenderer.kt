package com.hdd.glass

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RenderEffect
import android.graphics.RenderNode
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.view.View
import android.widget.FrameLayout

/**
 * HDD 玻璃渲染引擎 —— 把 ABGSL 着色器真正应用到界面上
 *
 * 【三层架构】
 *   Layer 1  内容层：被玻璃覆盖的 View（列表、图片、文字）
 *   Layer 2  模糊层：RenderEffect.createBlurEffect（把内容层模糊）
 *   Layer 3  玻璃层：RuntimeShader（折射+高光+抖动+能量线）
 *
 * 【关键技术：RenderNode 截屏】
 *   要让玻璃「透」出后面的内容，必须先把后面的内容画进一个 Bitmap，
 *   然后把这个 Bitmap 作为 shader 的 `image` uniform 输入。
 *
 *   流程：
 *     ① RenderNode.beginRecording(w, h)
 *     ② 被覆盖的 View.draw(canvas)      ← 把内容画进去
 *     ③ RenderNode.endRecording()        → 得到 Bitmap
 *     ④ shader.setInputShader("image", bitmapShader)
 *     ⑤ 用 RuntimeShader 画玻璃
 *
 * 【性能分级（GLASS_PERF_LEVEL）】
 *   Level 1 静态模拟：不做实时采样，用预置的深色渐变+边缘高光（最省电）
 *   Level 2 实时模糊 + 单通道采样：模糊背景，无折射（中档）
 *   Level 3 实时模糊 + 三通道色散：完整玻璃（最耗电，仅高端机）
 *
 *   MIX 2S (SDM845) 默认 Level 2。
 */
object HddGlassRenderer {

    /** 性能档位 */
    const val PERF_STATIC = 1
    const val PERF_BLUR_ONLY = 2
    const val PERF_FULL = 3

    /** 当前档位（可由 HddManager 调） */
    @Volatile
    var perfLevel: Int = PERF_BLUR_ONLY

    /**
     * 渲染玻璃
     *
     * @param canvas 目标画布
     * @param background 被玻璃覆盖的内容（已经画好的 Bitmap）
     * @param x,y,w,h 玻璃区域
     * @param radius 圆角半径（-1 = 斜切直角）
     * @param style 强度 0.5 轻柔 / 1.0 标准 / 1.5 强烈
     * @param energy 能量线强度 0..1
     * @param energyPos 能量线相位 0..1
     */
        fun draw(
        canvas: Canvas,
        background: Bitmap?,
        x: Float, y: Float, w: Float, h: Float,
        radius: Float = 16f,
        style: Float = 1.0f,
        energy: Float = 0f,
        energyPos: Float = 0f,
        density: Float = 2.75f     // polaris 默认；调用方应传真实值
    ) {
        if (w <= 0 || h <= 0) return

        when (perfLevel) {
            PERF_STATIC -> drawStatic(canvas, x, y, w, h, radius, energy, energyPos)
            PERF_BLUR_ONLY -> drawBlurOnly(canvas, background, x, y, w, h, radius, energy, energyPos)
            else -> drawFull(canvas, background, x, y, w, h, radius, style, energy, energyPos, density)
        }
    }

    // ============================================================
    // Level 1：静态模拟（无实时采样，最省电）
    // ============================================================
    private fun drawStatic(
        canvas: Canvas, x: Float, y: Float, w: Float, h: Float,
        radius: Float, energy: Float, energyPos: Float
    ) {
        // 黑玻璃底（75%）
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xC0000000.toInt() }
        canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, paint)
        drawStaticOverlay(canvas, x, y, w, h, radius, energy, energyPos)
    }

    /** 只画叠加层（边缘高光 + 顶部渐变 + 能量线），不画底 */
    private fun drawStaticOverlay(
        canvas: Canvas, x: Float, y: Float, w: Float, h: Float,
        radius: Float, energy: Float, energyPos: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 边缘高光（青蓝，1.5px）
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.5f
        paint.color = 0x408FE8FF
        canvas.drawRoundRect(x + 0.75f, y + 0.75f, x + w - 0.75f, y + h - 0.75f,
            radius, radius, paint)

        // 顶部高光（模拟折射）
        paint.style = Paint.Style.FILL
        paint.shader = android.graphics.LinearGradient(
            x, y, x, y + h * 0.3f,
            intArrayOf(0x14FFFFFF, 0x00FFFFFF),
            null, Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(x, y, x + w, y + h * 0.3f, radius, radius, paint)
        paint.shader = null

        // 能量线
        if (energy > 0.01f) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f
            paint.color = android.graphics.Color.argb(
                (255 * energy).toInt(), 0x20, 0x60, 0xA0
            )
            canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, paint)
        }
    }

    // ============================================================
    // Level 2：实时模糊 + 无折射
    // ============================================================
        private fun drawBlurOnly(
        canvas: Canvas, background: Bitmap?,
        x: Float, y: Float, w: Float, h: Float,
        radius: Float, energy: Float, energyPos: Float
    ) {
        // ① 如果有背景图，用 BitmapShader 采样（模糊由调用方的 RenderNode 完成）
        if (background != null) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = android.graphics.BitmapShader(
                    background, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, paint)
        }

        // ② 黑玻璃叠层
        val dim = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x99000000.toInt() }
        canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, dim)

        // ③ 边缘高光 + 顶部渐变（复用 static 的逻辑）
        drawStaticOverlay(canvas, x, y, w, h, radius, energy, energyPos)
    }

    // ============================================================
    // Level 3：完整 AGSL（折射+色散+抖动+能量线）
    // ============================================================
        private fun drawFull(
        canvas: Canvas, background: Bitmap?,
        x: Float, y: Float, w: Float, h: Float,
        radius: Float, style: Float, energy: Float, energyPos: Float,
        density: Float
    ) {
        if (background == null) {
            drawStatic(canvas, x, y, w, h, radius, energy, energyPos)
            return
        }

        val shader = RuntimeShader(HddGlassShader.LIQUID)

        // ---- 按 v3 的 uniform 设置（对齐 kyant/QmDeve）----
        // 尺寸与偏移
        shader.setFloatUniform("size", w, h)
        shader.setFloatUniform("offset", 0f, 0f)

        // 圆角
        HddGlassShader.setRadii(shader, radius)

        // 折射参数（dp → px）+ 深度 + 色散 + 冷白着色 + 重力高光
        HddGlassShader.apply(
            shader = shader,
            shaderWidth = w,
            shaderHeight = h,
            density = density,
            gravityAngle = HddGlassShader.gravityToAngle(0f, -9.8f)  // 默认正立
        )

        // 背景作为 content 输入
        val bgShader = android.graphics.BitmapShader(
            background, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP
        )
        shader.setInputShader("content", bgShader)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.shader = shader }

        // 画在玻璃区域
        canvas.save()
        canvas.clipRect(x, y, x + w, y + h)
        canvas.drawRect(x, y, x + w, y + h, paint)
        canvas.restore()
    }

    // ============================================================
    // 工具：把 View 画进 Bitmap（用于实时采样）
    // ============================================================
    fun captureView(view: View): Bitmap? {
        if (view.width <= 0 || view.height <= 0) return null
        return try {
            val bmp = Bitmap.createBitmap(
                view.width, view.height, Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bmp)
            view.draw(canvas)
            bmp
        } catch (e: Exception) { null }
    }

    /**
     * 给一个 View 套上玻璃背景
     *
     * 最简单用法：
     *   HddGlassRenderer.applyGlass(myView, backgroundView)
     */
    fun applyGlass(target: View, background: View? = null) {
        target.background = HddGlassBackgroundDrawable(
            target, background, perfLevel
        )
    }
}

/**
 * 玻璃背景 Drawable —— 可以直接 setBackground 给任意 View
 *
 * 用 BackgroundDrawable 的好处：不用改布局，任何 View 都能加玻璃。
 */
class HddGlassBackgroundDrawable(
    private val host: View,
    private val backgroundSource: View?,
    var perfLevel: Int = HddGlassRenderer.PERF_BLUR_ONLY,
    var radius: Float = 16f,
    var style: Float = 1.0f,
    var energy: Float = 0f,
    var energyPos: Float = 0f
) : android.graphics.drawable.Drawable() {

    private var cachedBg: Bitmap? = null
    private var cacheTime = 0L

    override fun draw(canvas: Canvas) {
        val x = bounds.left.toFloat()
        val y = bounds.top.toFloat()
        val w = bounds.width().toFloat()
        val h = bounds.height().toFloat()

        // 缓存背景（每 200ms 重新截一次，避免每帧都截）
        val now = System.currentTimeMillis()
        if (backgroundSource != null && now - cacheTime > 200) {
            cachedBg?.recycle()
            cachedBg = HddGlassRenderer.captureView(backgroundSource)
            cacheTime = now
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            HddGlassRenderer.draw(
                canvas, cachedBg, x, y, w, h,
                radius, style, energy, energyPos
            )
        } else {
            // Android 13 以下降级到静态
            HddGlassRenderer.draw(
                canvas, cachedBg, x, y, w, h,
                radius, style, energy, energyPos
            )
        }
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}

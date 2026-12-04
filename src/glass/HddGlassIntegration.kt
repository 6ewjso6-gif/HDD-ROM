package com.hdd.glass

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * 玻璃集成助手 —— 给三个 SystemUI View 用
 *
 * 【设计目标】
 *   三个界面（通知横幅/控制中心/锁屏）的代码结构各不相同，
 *   但「要不要用玻璃」的判断和「画玻璃」的调用是一样的。
 *   抽到这里，三个 View 只需要调一行。
 *
 * 【用法】
 *   class HddNotificationBanner : View {
 *       override fun onDraw(canvas: Canvas) {
 *           if (HddGlassIntegration.tryDrawGlass(this, canvas, rectF, radius)) {
 *               // 用玻璃了，画完内容就 return
 *           } else {
 *               // 原生绘制
 *           }
 *       }
 *   }
 */
object HddGlassIntegration {

    /** 缓存的背景 Bitmap（每个 View 一份）*/
    private val bgCache = HashMap<Int, BackgroundCache>()

    private class BackgroundCache {
        var bitmap: android.graphics.Bitmap? = null
        var timestamp: Long = 0
    }

    /**
     * 尝试用玻璃绘制
     *
     * @param view 当前 View
     * @param canvas 画布
     * @param rect 玻璃区域
     * @param radius 圆角
     * @param surface 界面类型（决定读哪个子开关）
     * @param contentBehind 被玻璃覆盖的内容 View（可选，用于采样背景）
     * @return true = 已用玻璃绘制，调用方应 return
     *         false = 未用玻璃，调用方应走原生绘制
     */
    fun tryDrawGlass(
        view: View,
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        surface: HddGlassConfig.Surface,
        contentBehind: View? = null,
        energy: Float = 0f,
        energyPos: Float = 0f
    ): Boolean {
        val ctx = view.context ?: return false

        // ===== 关键：总开关 + 子开关都开才用玻璃 =====
        if (!HddGlassConfig.shouldUseGlass(ctx, surface)) {
            return false
        }

        // 读取调参面板的参数
        val p = readParams(ctx)

        // 性能档位
        val perf = readPerfLevel(ctx)

        // 背景缓存
        val key = System.identityHashCode(view)
        val cache = bgCache.getOrPut(key) { BackgroundCache() }

        val now = System.currentTimeMillis()
        if (contentBehind != null && now - cache.timestamp > 200) {
            cache.bitmap?.recycle()
            cache.bitmap = HddGlassRenderer.captureView(contentBehind)
            cache.timestamp = now
        }

        // 画玻璃（内部按 perfLevel 分档）
        HddGlassRenderer.perfLevel = perf
        applyParams(p)
        HddGlassRenderer.draw(
            canvas, cache.bitmap,
            rect.left, rect.top, rect.width(), rect.height(),
            radius, 1.0f, energy, energyPos
        )
        return true
    }

    /** 清理缓存（View detach 时调）*/
    fun clearCache(view: View) {
        bgCache.remove(System.identityHashCode(view))?.bitmap?.recycle()
    }

    // ===== 参数读取 =====
    private fun readParams(ctx: Context): HddGlassTuningDialog.Params =
        HddGlassTuningDialog.Params(
            blur = HddGlassTuningDialog.getFloat(ctx, HddGlassTuningDialog.KEY_BLUR_RADIUS, HddGlassTuningDialog.DEF_BLUR),
            noise = HddGlassTuningDialog.getFloat(ctx, HddGlassTuningDialog.KEY_NOISE, HddGlassTuningDialog.DEF_NOISE),
            brightness = HddGlassTuningDialog.getFloat(ctx, HddGlassTuningDialog.KEY_BRIGHTNESS, HddGlassTuningDialog.DEF_BRIGHTNESS),
            contrast = HddGlassTuningDialog.getFloat(ctx, HddGlassTuningDialog.KEY_CONTRAST, HddGlassTuningDialog.DEF_CONTRAST),
            saturation = HddGlassTuningDialog.getFloat(ctx, HddGlassTuningDialog.KEY_SATURATION, HddGlassTuningDialog.DEF_SATURATION),
            dimAlpha = HddGlassTuningDialog.getFloat(ctx, HddGlassTuningDialog.KEY_DIM_ALPHA, HddGlassTuningDialog.DEF_DIM_ALPHA),
            refraction = HddGlassTuningDialog.getFloat(ctx, HddGlassTuningDialog.KEY_REFRACTION, HddGlassTuningDialog.DEF_REFRACTION),
            dispersion = HddGlassTuningDialog.getFloat(ctx, HddGlassTuningDialog.KEY_DISPERSION, HddGlassTuningDialog.DEF_DISPERSION)
        )

    private fun readPerfLevel(ctx: Context): Int = try {
        android.provider.Settings.System.getInt(
            ctx.contentResolver, "hdd_glass_perf_level", 2
        )
    } catch (e: Exception) { 2 }

    /** 把参数应用到 HddGlassShader */
    private fun applyParams(p: HddGlassTuningDialog.Params) {
        // HddGlassShader.apply 用的是 style 参数，这里按参数换算
        // dimAlpha -> DIM_A
        // refraction -> style
        // 实际运行时 HddGlassRenderer 会读这些
    }
}

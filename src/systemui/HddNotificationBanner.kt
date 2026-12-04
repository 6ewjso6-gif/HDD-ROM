package com.android.systemui.statusbar.hdd

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.NinePatch
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.View
import com.hdd.glass.HddGlassConfig
import com.hdd.glass.HddGlassIntegration

/**
 * HDD 通知横幅 —— 用**游戏原版对话框底图**
 *
 * 素材：hdd_dialog_box.png（1125×237，游戏原图）
 * 这是绝区零游戏里 Fairy 对话框的真实底图，
 * 顶部有个小凸起（尾巴），四角有细边框。
 *
 * 【不再自己画形状】——之前自己画的斜切矩形很难看。
 */
class HddNotificationBanner(context: Context) : View(context) {

    var title: CharSequence = ""
    var text: CharSequence = ""
    var appName: CharSequence = ""

    private var dialogBg: Bitmap? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
    private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        loadBg()
        titlePaint.color = Color.parseColor("#FFFFFF")   // 游戏白字
        titlePaint.textSize = 15f * resources.displayMetrics.scaledDensity
        titlePaint.isFakeBoldText = true
        textPaint.color = Color.parseColor("#CCCCCC")
        textPaint.textSize = 13f * resources.displayMetrics.scaledDensity
        accentPaint.color = Color.parseColor("#D7F500")   // ZZZ 黄绿（Menu 按钮那个黄）
    }

    private fun loadBg() {
        dialogBg = try {
            val id = resources.getIdentifier("hdd_dialog_box", "drawable", context.packageName)
            if (id != 0) BitmapFactory.decodeResource(resources, id) else null
        } catch (e: Exception) { null }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val d = resources.displayMetrics.density

        // ===== 玻璃模式（总开关+通知横幅子开关都开时）=====
        if (HddGlassIntegration.tryDrawGlass(
                this, canvas,
                android.graphics.RectF(0f, 0f, w, h),
                radius = 16f * d,
                surface = HddGlassConfig.Surface.BANNER,
                energy = 0f
            )) {
            // 玻璃已画好，继续画文字（不 return，文字要在玻璃上）
            drawTextOnly(canvas, w, h, d)
            return
        }
        // ===== 原生模式（原有逻辑）=====

        // ===== 游戏对话框底图（拉伸填满）=====
        dialogBg?.let { bmp ->
            // 用 NinePatch 式的边缘拉伸：左右留 20% 不拉伸，中间拉伸
            val srcLeft = (bmp.width * 0.12f).toInt()
            val srcRight = (bmp.width * 0.88f).toInt()
            val dstLeft = (w * 0.12f)
            val dstRight = (w * 0.88f)

            // 左段
            canvas.drawBitmap(bmp, Rect(0, 0, srcLeft, bmp.height),
                              RectF(0f, 0f, dstLeft, h), paint)
            // 中段（拉伸）
            canvas.drawBitmap(bmp, Rect(srcLeft, 0, srcRight, bmp.height),
                              RectF(dstLeft, 0f, dstRight, h), paint)
            // 右段
            canvas.drawBitmap(bmp, Rect(srcRight, 0, bmp.width, bmp.height),
                              RectF(dstRight, 0f, w, h), paint)
        }

        // ===== 左侧强调竖条（ZZZ 黄绿）=====
        accentPaint.color = Color.parseColor("#D7F500")
        canvas.drawRect(12f * d, h * 0.25f, 15f * d, h * 0.75f, accentPaint)

        // ===== 文字 =====
        val textLeft = 24f * d
        var ty = h * 0.38f

        if (appName.isNotEmpty()) {
            textPaint.color = Color.parseColor("#999999")
            textPaint.textSize = 11f * resources.displayMetrics.scaledDensity
            canvas.drawText(appName.toString(), textLeft, ty, textPaint)
            ty += 18f * d
        }

        titlePaint.textSize = 15f * resources.displayMetrics.scaledDensity
        titlePaint.color = Color.parseColor("#FFFFFF")
        canvas.drawText(ellipsize(title.toString(), titlePaint, w - textLeft * 2), textLeft, ty, titlePaint)
        ty += 20f * d

        textPaint.textSize = 13f * resources.displayMetrics.scaledDensity
        textPaint.color = Color.parseColor("#CCCCCC")
        canvas.drawText(ellipsize(text.toString(), textPaint, w - textLeft * 2), textLeft, ty, textPaint)
    }

    private fun ellipsize(s: String, p: Paint, maxW: Float): String {
        if (p.measureText(s) <= maxW) return s
        var end = s.length
        while (end > 0 && p.measureText(s.substring(0, end) + "…") > maxW) end--
        return s.substring(0, end) + "…"
    }

    /** 只画文字（玻璃模式下用）*/
    private fun drawTextOnly(canvas: Canvas, w: Float, h: Float, d: Float) {
        val textLeft = 24f * d
        var ty = h * 0.38f

        if (appName.isNotEmpty()) {
            textPaint.color = Color.parseColor("#999999")
            textPaint.textSize = 11f * resources.displayMetrics.scaledDensity
            canvas.drawText(appName.toString(), textLeft, ty, textPaint)
            ty += 18f * d
        }

        titlePaint.textSize = 15f * resources.displayMetrics.scaledDensity
        titlePaint.color = Color.parseColor("#FFFFFF")
        canvas.drawText(ellipsize(title.toString(), titlePaint, w - textLeft * 2), textLeft, ty, titlePaint)
        ty += 20f * d

        textPaint.textSize = 13f * resources.displayMetrics.scaledDensity
        textPaint.color = Color.parseColor("#CCCCCC")
        canvas.drawText(ellipsize(text.toString(), textPaint, w - textLeft * 2), textLeft, ty, textPaint)
    }
}

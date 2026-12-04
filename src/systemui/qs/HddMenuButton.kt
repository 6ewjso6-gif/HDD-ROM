package com.android.systemui.qs.hdd

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * HDD Menu 按钮 —— 用**游戏原版素材**
 *
 * 素材：hdd_btn_menu.png（236×62，游戏原图）
 * 这是绝区零的经典 Menu 按钮：
 *   · 胶囊形
 *   · 左侧黄色圆形 + 三条横线
 *   · 黑色棋盘格底纹
 *   · 右侧 "Menu" 白字
 *
 * 我们换掉文字，保留整个造型。
 */
class HddMenuButton(context: Context) : View(context) {

    var label: String = "MENU"
    private var btnBmp: Bitmap? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        btnBmp = try {
            val id = resources.getIdentifier("hdd_btn_menu", "drawable", context.packageName)
            if (id != 0) BitmapFactory.decodeResource(resources, id) else null
        } catch (e: Exception) { null }
        textPaint.color = Color.WHITE
        textPaint.isFakeBoldText = true
        textPaint.textAlign = Paint.Align.CENTER
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        // 画游戏原版按钮（拉伸填满）
        btnBmp?.let {
            canvas.drawBitmap(it, null, RectF(0f, 0f, w, h), paint)
        }

        // 覆盖文字（原图有 "Menu"，我们盖掉换成自己的）
        // 文字位置在右侧 2/3 区域
        textPaint.textSize = h * 0.38f
        canvas.drawText(label, w * 0.62f, h * 0.62f, textPaint)
    }
}

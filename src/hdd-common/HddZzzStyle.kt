package com.hdd.style

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient

/**
 * HDD 视觉工具 —— Android 移植 zzzui 的专用 mixin
 *
 * 全部来自 zzzui（绝区零官方 UI 组件库），不自己设计：
 *   chessboardBackground  棋盘格（电视噪点质感）
 *   gridPattern           网格（斜切科技感）
 *   buttonBorder          按钮三层边框（ZZZ 按钮灵魂）
 *   widgetKnob            旋钮（金属反光）
 *
 * 配色全部走 HddColors 里的 zzzui 官方值
 */
object HddZzzStyle {

    // ===== zzzui 官方配色 =====
    const val ZZZ_BLUE     = "#008BFF"
    const val ATTR_ETHER   = "#FE427E"   // 以太粉
    const val ATTR_FIRE    = "#FF5522"
    const val ATTR_ELECTRIC= "#2EB6FF"
    const val ATTR_ICE     = "#98EFF0"
    const val ATTR_PHYSICAL= "#F0D12A"

    const val BG_BLACK     = "#000000"
    const val PANEL        = "#0A0A0A"
    const val PANEL_2      = "#141414"
    const val LINE         = "#1A1A1A"
    const val TEXT         = "#FFFFFF"
    const val TEXT_DIM     = "#999999"

    // ============================================================
    // ① 棋盘格背景 —— zzzui chessboard-background
    //
    // CSS 原文：
    //   background: linear-gradient(45deg, rgba(255,255,255,.06) 25%, transparent 0 75%, ...)
    //   background-size: 6px 6px
    //   background-position: 0 0, 3px 3px
    //
    // Android：预渲染一张 6×6 tile，做成 BitmapShader
    // ============================================================
    fun chessboardShader(): BitmapShader {
        val size = 6
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.parseColor("#0FFFFFFF")  // rgba(255,255,255,0.06) ≈ 15/255
        // 棋盘格：左上三角 + 右下三角
        val path = Path().apply {
            moveTo(0f, 0f); lineTo(size.toFloat(), 0f); lineTo(0f, size.toFloat()); close()
            moveTo(size.toFloat(), 0f); lineTo(size.toFloat(), size.toFloat()); lineTo(0f, size.toFloat()); close()
        }
        c.drawPath(path, p)
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    /** 给 Paint 套棋盘格背景 */
    fun applyChessboard(paint: Paint) {
        paint.shader = chessboardShader()
    }

    // ============================================================
    // ② 网格背景 —— zzzui grid-pattern-background
    //
    // CSS 原文：
    //   linear-gradient(65deg, rgba(0,0,0,.2) 12%, transparent 0 88%, ...)
    //   四条叠加，background-size: 8px 14px
    //
    // Android：预渲染 8×14 tile
    // ============================================================
    fun gridShader(): BitmapShader {
        val w = 8; val h = 14
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.TRANSPARENT)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.parseColor("#33000000")  // rgba(0,0,0,0.2) ≈ 51/255
        p.strokeWidth = 1.2f
        // 65° 斜线
        val rad = Math.toRadians(65.0)
        val dx = (h / Math.tan(rad)).toFloat()
        c.drawLine(0f, 0f, dx, h.toFloat(), p)
        c.drawLine(w / 2f, 0f, w / 2f + dx, h.toFloat(), p)
        return BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
    }

    // ============================================================
    // ③ 按钮三层边框 —— zzzui button-border（ZZZ 按钮的灵魂）
    //
    // CSS 原文：
    //   box-shadow: inset 0 1px 2px rgba(255,255,255,.2),   ← 顶部反光
    //               inset 0 0 0 3px $color,                  ← 3px 彩色边
    //               inset 0 0 0 4px black;                   ← 4px 黑边
    //
    // Android：三层 stroke 叠加
    // ============================================================
    fun drawButtonBorder(canvas: Canvas, rect: RectF, color: String, radius: Float, d: Float) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        // 外层 4px 黑边
        p.strokeWidth = 4f * d
        p.color = Color.BLACK
        canvas.drawRoundRect(inset(rect, 2f * d), radius, radius, p)

        // 中层 3px 彩色边
        p.strokeWidth = 3f * d
        p.color = Color.parseColor(color)
        canvas.drawRoundRect(inset(rect, 3.5f * d), radius, radius, p)

        // 内层 1px 顶部反光（只画上半部分）
        p.strokeWidth = 1f * d
        p.color = Color.parseColor("#33FFFFFF")  // rgba(255,255,255,0.2)
        val topArc = RectF(inset(rect, 4.5f * d))
        canvas.drawArc(topArc, 180f, 180f, false, p)
    }

    private fun inset(r: RectF, v: Float) = RectF(r.left + v, r.top + v, r.right - v, r.bottom - v)

    // ============================================================
    // ④ 旋钮 —— zzzui widget-knob（金属反光）
    //
    // CSS 原文：
    //   background: #585858 conic-gradient(
    //     transparent 0 10deg, rgba(0,0,0,.7) 90deg, ...
    //     rgba(255,255,255,.5) 320deg, transparent);
    //
    // Android：SweepGradient
    // ============================================================
    fun knobPaint(): Paint {
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val cx = 12f; val cy = 12f
        val colors = intArrayOf(
            Color.TRANSPARENT,
            Color.parseColor("#B3000000"),   // rgba(0,0,0,.7)
            Color.TRANSPARENT,
            Color.parseColor("#4D000000"),   // rgba(0,0,0,.3)
            Color.TRANSPARENT,
            Color.parseColor("#80FFFFFF"),   // rgba(255,255,255,.5)
            Color.TRANSPARENT
        )
        val positions = floatArrayOf(0f, 0.25f, 0.55f, 0.64f, 0.72f, 0.89f, 1f)
        p.shader = SweepGradient(cx, cy, colors, positions)
        return p
    }

    /** 画旋钮 */
    fun drawKnob(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val base = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#585858")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, r, base)
        val knob = knobPaint()
        canvas.drawCircle(cx, cy, r, knob)
    }

    // ============================================================
    // ⑤ 刚柔并济的形状路径（用户强调两遍的原则）
    //
    // 刚：斜切 5-7px（只有一角）
    // 柔：其余三边圆角 16-24dp
    // ============================================================
    fun rigidSoftPath(
        w: Float, h: Float,
        cornerRadius: Float,   // 柔：16-24dp
        cutSize: Float         // 刚：5-7px
    ): Path {
        val p = Path()
        // 左上圆角 → 顶边 → 右上斜切
        p.moveTo(cornerRadius, 0f)
        p.lineTo(w - cutSize, 0f)
        p.lineTo(w, cutSize)                    // 斜切线
        p.lineTo(w, h - cornerRadius)           // 右边
        p.arcTo(RectF(w - 2*cornerRadius, h - 2*cornerRadius, w, h), 0f, 90f, false)
        p.lineTo(cornerRadius, h)               // 底边
        p.arcTo(RectF(0f, h - 2*cornerRadius, 2*cornerRadius, h), 90f, 90f, false)
        p.lineTo(0f, cornerRadius)              // 左边
        p.arcTo(RectF(0f, 0f, 2*cornerRadius, 2*cornerRadius), 180f, 90f, false)
        p.close()
        return p
    }
}

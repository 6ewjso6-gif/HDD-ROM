/*
 * HDD 耳机卡片 —— UI 组件
 *
 * 融合来源：
 *   · UI 结构：NativeComplements BluetoothPanelContent.kt (Apache 2.0, 19.5KB)
 *   · 配色：HDD 双主题（浅色 #FDF5E6+#E6A800 / 深色纯黑）
 *
 * 设计：纯代码构建 View（不用 XML），与 OpenAlive 的 Library Activity 风格一致
 */
package com.hdd.earbud

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 耳机卡片 View
 *
 * 布局：
 * ```
 * ┌─────────────────────────────────┐
 * │ [耳机图标] 音贝奇 Feel 1 Pro      │
 * │                                  │
 * │  L 85%    R 82%    仓 60%        │
 * │  ▓▓▓▓░    ▓▓▓▓░    ▓▓▓░░        │
 * │                                  │
 * │  [关闭] [通透] [降噪] [自适应]     │
 * └─────────────────────────────────┘
 * ```
 */
class HddEarbudCardView(context: Context) : LinearLayout(context) {

    private val tvName: TextView
    private val tvL: TextView
    private val tvR: TextView
    private val tvC: TextView
    private val modeButtons = mutableMapOf<HddNoiseMode, TextView>()

    var onModeClick: ((HddNoiseMode) -> Unit)? = null

    init {
        orientation = VERTICAL
        val d = resources.displayMetrics.density
        setPadding((16 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
        background = roundedBg(28f * d, cardBg())

        // ---- 标题行 ----
        val titleRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val icon = ImageView(context).apply {
            setImageResource(android.R.drawable.ic_lock_silent_mode_off)
            alpha = 0.7f
            layoutParams = LayoutParams((24 * d).toInt(), (24 * d).toInt()).apply {
                marginEnd = (10 * d).toInt()
            }
        }
        tvName = TextView(context).apply {
            text = "耳机"
            setTextColor(textColor())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        titleRow.addView(icon)
        titleRow.addView(tvName)
        addView(titleRow)

        // ---- 电量行 ----
        val batteryRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = (12 * d).toInt()
            }
        }
        tvL = addBatteryCell(batteryRow, "L", d)
        tvR = addBatteryCell(batteryRow, "R", d)
        tvC = addBatteryCell(batteryRow, "仓", d)
        addView(batteryRow)

        // ---- 降噪按钮行 ----
        val modeRow = LinearLayout(context).apply {
            orientation = HORIZONTAL
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = (14 * d).toInt()
            }
        }
        for (mode in HddNoiseMode.values()) {
            val btn = TextView(context).apply {
                text = mode.title
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                gravity = Gravity.CENTER
                setPadding((10 * d).toInt(), (7 * d).toInt(), (10 * d).toInt(), (7 * d).toInt())
                setTextColor(textColor())
                background = roundedBg(16f * d, chipBg())
                layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = (6 * d).toInt()
                }
                setOnClickListener { onModeClick?.invoke(mode) }
            }
            modeButtons[mode] = btn
            modeRow.addView(btn)
        }
        addView(modeRow)
    }

    private fun addBatteryCell(parent: LinearLayout, label: String, d: Float): TextView {
        val cell = LinearLayout(context).apply {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f)
        }
        val tv = TextView(context).apply {
            text = "$label --"
            setTextColor(textColor())
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            gravity = Gravity.CENTER
        }
        cell.addView(tv)
        parent.addView(cell)
        return tv
    }

    /** 更新名字 */
    fun bindName(name: String) { tvName.text = name }

    /** 更新状态 */
    fun bindSnapshot(snapshot: HddEarbudSnapshot) {
        tvL.text = "L " + (snapshot.battery.left?.let { "$it%" } ?: "--")
        tvR.text = "R " + (snapshot.battery.right?.let { "$it%" } ?: "--")
        tvC.text = "仓 " + (snapshot.battery.case?.let { "$it%" } ?: "--")

        // 降噪按钮高亮
        for ((mode, btn) in modeButtons) {
            val active = snapshot.noise == mode
            btn.background = roundedBg(
                if (active) 16f * resources.displayMetrics.density else 16f * resources.displayMetrics.density,
                if (active) accentColor() else chipBg()
            )
            btn.setTextColor(if (active) Color.WHITE else textColor())
        }
    }

    // ---- 主题 ----
    private fun isNight(): Boolean =
        (resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun cardBg(): Int = if (isNight()) 0xFF141414.toInt() else 0xFFFFFFFF.toInt()
    private fun chipBg(): Int = if (isNight()) 0xFF262626.toInt() else 0xFFF0F0F0.toInt()
    private fun textColor(): Int = if (isNight()) 0xFFFFFFFF.toInt() else 0xFF1A1A1A.toInt()
    private fun accentColor(): Int = if (isNight()) 0xFFFFD23F.toInt() else 0xFFE6A800.toInt()

    private fun roundedBg(radius: Float, color: Int) = GradientDrawable().apply {
        cornerRadius = radius
        setColor(color)
    }
}

/*
 * HDD 隐私模式 —— UI 面板
 *
 * 布局照 HddGlassTuningDialog v2 的开关树样式：
 *   ┌─────────────────────────────────┐
 *   │ 🔒 隐私模式            [总开关] │
 *   │    一键屏蔽所有传感器            │
 *   ├─────────────────────────────────┤
 *   │  📷 摄像头              [开关]  │
 *   │      App 打开相机只会看到黑屏    │
 *   │  🎤 麦克风              [开关]  │
 *   │      App 拿到的声音是静音的      │
 *   │  📍 位置                [开关]  │
 *   │      App 拿不到你的位置          │
 *   │  ...                            │
 *   ├─────────────────────────────────┤
 *   │  已屏蔽 3/7 个传感器             │
 *   └─────────────────────────────────┘
 */
package com.hdd.privacy

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

class HddPrivacyPanel(private val context: Context) {

    private val d = context.resources.displayMetrics.density
    private val subSwitches = mutableMapOf<HddPrivacyConfig.Sensor, Switch>()
    private var masterSwitch: Switch? = null
    private var footer: TextView? = null

    fun build(): View {
        val scroll = ScrollView(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt())
        }

        // ---- 总开关卡片 ----
        root.addView(buildMasterCard())

        // ---- 单项列表 ----
        for (sensor in HddPrivacyConfig.Sensor.values()) {
            root.addView(buildSensorRow(sensor))
        }

        // ---- 底部统计 ----
        footer = TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(0xFF8A8A8A.toInt())
            gravity = Gravity.CENTER
            setPadding(0, (16 * d).toInt(), 0, 0)
        }
        root.addView(footer)

        scroll.addView(root)
        refreshAll()
        return scroll
    }

    /** 总开关卡片（视觉上与其他项区分）*/
    private fun buildMasterCard(): View {
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((20 * d).toInt(), (18 * d).toInt(), (16 * d).toInt(), (18 * d).toInt())
            background = rounded(28f * d, accentBg())
        }

        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(context).apply {
            text = "🔒 隐私模式"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTextColor(Color.WHITE)
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        texts.addView(TextView(context).apply {
            text = "一键屏蔽所有传感器"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(0xCCFFFFFF.toInt())
            setPadding(0, (4 * d).toInt(), 0, 0)
        })
        card.addView(texts)

        masterSwitch = Switch(context).apply {
            isChecked = HddPrivacyConfig.isMasterOn(context)
            setOnCheckedChangeListener { _, checked ->
                HddPrivacyConfig.setMaster(context, checked)
                if (checked) {
                    // 打开时：全部子项打开（这就是「一键触发全部」）
                    HddPrivacyConfig.setAll(context, true)
                } else {
                    // 关闭时：全部子项关闭
                    HddPrivacyConfig.setAll(context, false)
                }
                refreshAll()
            }
        }
        card.addView(masterSwitch)
        return card
    }

    /** 单个传感器行 */
    private fun buildSensorRow(sensor: HddPrivacyConfig.Sensor): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((20 * d).toInt(), (14 * d).toInt(), (16 * d).toInt(), (14 * d).toInt())
            background = rounded(20f * d, cardBg())
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = (8 * d).toInt() }
        }

        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(context).apply {
            text = sensor.label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTextColor(textColor())
        })
        texts.addView(TextView(context).apply {
            text = sensor.desc
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTextColor(subTextColor())
            setPadding(0, (3 * d).toInt(), 0, 0)
        })
        row.addView(texts)

        val sw = Switch(context).apply {
            isChecked = HddPrivacyConfig.isBlocked(context, sensor)
            setOnCheckedChangeListener { _, checked ->
                HddPrivacyConfig.setBlocked(context, sensor, checked)
                refreshFooter()
            }
        }
        subSwitches[sensor] = sw
        row.addView(sw)
        return row
    }

    /** 刷新全部（总开关切换后调）*/
    private fun refreshAll() {
        val master = HddPrivacyConfig.isMasterOn(context)
        for ((sensor, sw) in subSwitches) {
            sw.isChecked = HddPrivacyConfig.isBlocked(context, sensor)
            // 总开关关时，单项变灰（视觉上表示「不生效」）
            sw.alpha = if (master) 1f else 0.4f
        }
        refreshFooter()
    }

    private fun refreshFooter() {
        val master = HddPrivacyConfig.isMasterOn(context)
        val count = HddPrivacyConfig.activeCount(context)
        footer?.text = if (!master) {
            "隐私模式未开启"
        } else {
            "已屏蔽 $count / ${HddPrivacyConfig.Sensor.values().size} 个传感器"
        }
    }

    // ---- 主题 ----
    private fun isNight(): Boolean =
        (context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES

    private fun cardBg(): Int = if (isNight()) 0xFF141414.toInt() else 0xFFFFFFFF.toInt()
    private fun accentBg(): Int = if (isNight()) 0xFF8B2020.toInt() else 0xFFC62828.toInt()
    private fun textColor(): Int = if (isNight()) 0xFFFFFFFF.toInt() else 0xFF1A1A1A.toInt()
    private fun subTextColor(): Int = if (isNight()) 0xFFAAAAAA.toInt() else 0xFF8A8A8A.toInt()

    private fun rounded(radius: Float, color: Int) = GradientDrawable().apply {
        cornerRadius = radius
        setColor(color)
    }
}

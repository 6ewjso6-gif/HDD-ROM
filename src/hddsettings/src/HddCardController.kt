/*
 * HDD 卡片控制器基类
 *
 * ⚠ 关键：必须用 BasePreferenceController，不是 PreferenceController
 *   参考实现：Settings/display/ContrastSelectorPreferenceController.java
 *
 * AOSP 正确流程：
 *   1. 继承 BasePreferenceController
 *   2. 重写 displayPreference(screen)
 *   3. screen.findPreference(key) 拿到 LayoutPreference
 *   4. layoutPreference.findViewById() 拿控件
 *   5. 填内容 / 绑事件
 */
package com.hdd.settings

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import androidx.preference.PreferenceScreen
import com.android.settings.core.BasePreferenceController
import com.android.settingslib.widget.LayoutPreference

abstract class HddCardController(
    context: Context,
    preferenceKey: String
) : BasePreferenceController(context, preferenceKey) {

    /** 卡片标题 */
    abstract fun getTitle(): String

    /** 往卡片内容容器填充 View */
    abstract fun bindContent(context: Context, container: LinearLayout)

    override fun getAvailabilityStatus(): Int = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        val lp = screen.findPreference<LayoutPreference>(preferenceKey) ?: return

        // 设置标题
        lp.findViewById<TextView>(R.id.card_title)?.text = getTitle()

        // 填充内容
        val container = lp.findViewById<LinearLayout>(R.id.card_content) ?: return
        container.removeAllViews()
        bindContent(mContext, container)
    }

    /** 工具：创建一行（标题 + 摘要 + 可选开关） */
    protected fun makeRow(
        context: Context,
        title: String,
        summary: String?,
        checked: Boolean? = null,
        onToggle: ((Boolean) -> Unit)? = null
    ): View {
        val d = context.resources.displayMetrics.density
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(0, (10 * d).toInt(), 0, (10 * d).toInt())
        }

        val col = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(TextView(context).apply {
            text = title
            textSize = 15f
            setTextColor(textColor(context))
        })
        if (summary != null) {
            col.addView(TextView(context).apply {
                text = summary
                textSize = 12f
                alpha = 0.6f
                setTextColor(textColor(context))
                setPadding(0, (2 * d).toInt(), 0, 0)
            })
        }
        row.addView(col)

        if (checked != null && onToggle != null) {
            row.addView(Switch(context).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, isOn -> onToggle(isOn) }
            })
        }
        return row
    }

    private fun textColor(context: Context): Int {
        val night = context.resources.configuration.uiMode and
                android.content.res.Configuration.UI_MODE_NIGHT_MASK
        return if (night == android.content.res.Configuration.UI_MODE_NIGHT_YES) {
            0xFFFFFFFF.toInt()
        } else {
            0xFF1A1A1A.toInt()
        }
    }
}

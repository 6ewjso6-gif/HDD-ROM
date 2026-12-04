package com.android.settings.hdd

import android.content.Context
import android.os.Bundle
import android.provider.Settings
import androidx.preference.Preference
import androidx.preference.SwitchPreferenceCompat
import androidx.preference.ListPreference
import com.android.systemui.statusbar.hdd.HddBannerConfig

/**
 * 设置 → HDD 定制 → 通知横幅
 *
 * 默认关闭，用原生形态看效果；打开后才应用 Claude 设计的 HDD 横幅。
 */
class HddBannerSettingsFragment : androidx.preference.PreferenceFragmentCompat() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        val ctx = requireContext()
        val screen = preferenceManager.createPreferenceScreen(ctx)

        // ① 总开关（默认关）
        screen.addPreference(SwitchPreferenceCompat(ctx).apply {
            key = HddBannerConfig.KEY_ENABLED
            title = "HDD 通知横幅"
            summary = "关闭时用系统原生横幅"
            isChecked = HddBannerConfig.isEnabled(ctx)
            setOnPreferenceChangeListener { _, newValue ->
                HddBannerConfig.setEnabled(ctx, newValue as Boolean)
                true
            }
        })

        // ② 样式（开关打开才生效）
        screen.addPreference(ListPreference(ctx).apply {
            key = HddBannerConfig.KEY_STYLE
            title = "横幅样式"
            entries = arrayOf("斜切方块（推荐）", "倒梯形", "通栏")
            entryValues = arrayOf("0", "1", "2")
            value = HddBannerConfig.getStyle(ctx).toString()
            setOnPreferenceChangeListener { _, newValue ->
                HddBannerConfig.setStyle(ctx, (newValue as String).toInt())
                true
            }
        })

        // ③ 玻璃效果
        screen.addPreference(SwitchPreferenceCompat(ctx).apply {
            key = HddBannerConfig.KEY_GLASS
            title = "玻璃效果"
            summary = "开启后横幅使用液态玻璃（更耗电）"
            isChecked = HddBannerConfig.isGlassEnabled(ctx)
            setOnPreferenceChangeListener { _, newValue ->
                HddBannerConfig.setGlass(ctx, newValue as Boolean)
                true
            }
        })

        // ④ 说明
        screen.addPreference(Preference(ctx).apply {
            title = "说明"
            summary = "默认关闭以保持原生体验。开启后通知横幅会变成 HDD 风格（斜切/玻璃/能量线）。随时可关回原生。"
            isEnabled = false
        })

        preferenceScreen = screen
    }
}

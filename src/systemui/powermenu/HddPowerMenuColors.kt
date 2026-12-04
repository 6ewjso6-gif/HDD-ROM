package com.android.systemui.powermenu.hdd

import android.content.Context
import android.graphics.Color

/**
 * HDD 电源菜单配色 —— 只改颜色
 *
 * 用户原话：「电源菜单也不用（改）」
 * → 只换配色，布局完全不动
 */
object HddPowerMenuColors {

    data class Palette(
        val bg: Int, val text: Int, val icon: Int,
        val danger: Int, val line: Int
    )

    fun dark(): Palette = Palette(
        bg = Color.parseColor("#0A0A0A"),
        text = Color.parseColor("#E0E0E0"),
        icon = Color.parseColor("#98EFF0"),
        danger = Color.parseColor("#C01C00"),
        line = Color.parseColor("#1A1A1A")
    )

    fun light(): Palette = Palette(
        bg = Color.parseColor("#FFF8E7"),
        text = Color.parseColor("#1A1A1A"),
        icon = Color.parseColor("#FFC300"),
        danger = Color.parseColor("#D32F2F"),
        line = Color.parseColor("#F0E8D8")
    )

    fun forMode(isDark: Boolean): Palette = if (isDark) dark() else light()
}

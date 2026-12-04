package com.android.systemui.volume.hdd

import android.content.Context
import android.graphics.Color

/**
 * HDD 音量面板配色 —— 只改颜色，不改布局
 *
 * 用户原话：「音量面板的话，咱通过安卓原生给他改个色就行了」
 *
 * 所以：不重画布局，只换 colors.xml
 * 刚柔并济体现在：轨道圆角 12dp（柔）+ 滑块硬边（刚）
 */
object HddVolumePanelColors {

    /** 浅色模式（白黄）*/
    data class Palette(
        val bg: Int, val track: Int, val progress: Int,
        val thumb: Int, val icon: Int, val text: Int
    )

    /** 深色：纯黑主体 */
    fun dark(): Palette = Palette(
        bg = Color.parseColor("#000000"),
        track = Color.parseColor("#1A1A1A"),
        progress = Color.parseColor("#98EFF0"),
        thumb = Color.parseColor("#98EFF0"),
        icon = Color.parseColor("#A0A8B8"),
        text = Color.parseColor("#E0E0E0")
    )

    /** 浅色：米白 + 深黄 */
    fun light(): Palette = Palette(
        bg = Color.parseColor("#FDF5E6"),
        track = Color.parseColor("#F0E8D8"),
        progress = Color.parseColor("#FFC300"),
        thumb = Color.parseColor("#FFC300"),
        icon = Color.parseColor("#6B6B6B"),
        text = Color.parseColor("#1A1A1A")
    )

    /** 按系统深浅色选 */
    fun forMode(isDark: Boolean): Palette = if (isDark) dark() else light()
}
